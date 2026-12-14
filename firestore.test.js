const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validTutorialPayload(uid, createdAt, updatedAt) {
  return {
    userId: uid,
    title: "Fur Elise (Easy)",
    artist: "Ludwig van Beethoven",
    sourceType: "CURATED",
    difficulty: "BEGINNER",
    bpm: 78,
    keySignature: "A Minor",
    timeSignature: "3/4",
    arrangementSummary: "Gentle right-hand motif with easy bass anchors.",
    artworkUrl: "",
    bestAccuracy: 0,
    practiceCount: 0,
    sections: [
      {
        title: "Opening Motif",
        measureRange: "Measures 1-4",
        coachingTip: "Keep your wrist relaxed on E5-D#5.",
        notes: [
          {
            midiNote: 76,
            noteLabel: "E5",
            startBeat: 0.0,
            durationBeats: 0.5,
            hand: "RH",
            finger: 5,
            measure: 1,
          },
        ],
      },
    ],
    createdAt,
    updatedAt,
  };
}

function validSessionPayload(uid, createdAt, updatedAt) {
  return {
    userId: uid,
    tutorialId: "tut_fur_elise",
    songTitle: "Fur Elise (Easy)",
    practiceMode: "WAIT_FOR_NOTE",
    accuracyPercent: 88,
    bestStreak: 12,
    notesHit: 22,
    notesTotal: 25,
    missedNotesSummary: "D#5 (2x), B4 (1x)",
    aiCoachTips: ["Keep finger 4 curved over D#5 so the alternation feels effortless."],
    createdAt,
    updatedAt,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write tutorials or sessions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tutorials").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tutorials").doc("tut_1").set(
      validTutorialPayload(ALICE_UID, now, now)
    )
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set(
      validSessionPayload(ALICE_UID, now, now)
    )
  );
});

test("Authenticated owner can create, list, update progress, and delete tutorials", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const tutorialsCol = aliceDb.collection("users").doc(ALICE_UID).collection("tutorials");

  await assertSucceeds(tutorialsCol.doc("tut_fur_elise").set(validTutorialPayload(ALICE_UID, created, created)));
  await assertSucceeds(tutorialsCol.get());

  // Partial progress update succeeds
  await assertSucceeds(
    tutorialsCol.doc("tut_fur_elise").update({
      bestAccuracy: 94,
      practiceCount: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable field mutation (createdAt)
  await assertFails(
    tutorialsCol.doc("tut_fur_elise").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / @DocumentId 'id' injection on create
  const withGhostId = { ...validTutorialPayload(ALICE_UID, created, created), id: "tut_ghost" };
  await assertFails(tutorialsCol.doc("tut_ghost").set(withGhostId));

  // Reject future timestamp
  const future = new Date(Date.now() + 60000);
  await assertFails(tutorialsCol.doc("tut_future").set(validTutorialPayload(ALICE_UID, future, future)));

  await assertSucceeds(tutorialsCol.doc("tut_fur_elise").delete());
});

test("Authenticated owner can create, list, and update AI coach tips on sessions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const sessionsCol = aliceDb.collection("users").doc(ALICE_UID).collection("sessions");

  await assertSucceeds(sessionsCol.doc("sess_1").set(validSessionPayload(ALICE_UID, created, created)));
  await assertSucceeds(sessionsCol.get());

  await assertSucceeds(
    sessionsCol.doc("sess_1").update({
      aiCoachTips: ["Practice measures 1-4 at 65 BPM before speeding up."],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject modifying immutable score fields after recording
  await assertFails(
    sessionsCol.doc("sess_1").update({
      accuracyPercent: 100,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user access to another user's tutorials and sessions is denied", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(BOB_UID).collection("tutorials").doc("bob_tut")
      .set(validTutorialPayload(BOB_UID, created, created));
    await db.collection("users").doc(BOB_UID).collection("sessions").doc("bob_sess")
      .set(validSessionPayload(BOB_UID, created, created));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tutorials").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tutorials").doc("bob_tut").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("tutorials").doc("bob_tut")
      .update({ bestAccuracy: 99, updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("sessions").get());
});
