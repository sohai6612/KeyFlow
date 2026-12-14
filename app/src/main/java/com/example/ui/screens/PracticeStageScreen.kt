package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.PracticeMode
import com.example.ui.components.FallingNotesAndKeysCanvas
import com.example.ui.components.LabeledStaffCanvas
import com.example.ui.theme.FeltGray
import com.example.ui.theme.NoteCoral
import com.example.ui.theme.NoteCoralContainer
import com.example.ui.theme.NoteEmerald
import com.example.ui.theme.NoteEmeraldContainer
import com.example.ui.theme.StageAmber
import com.example.ui.theme.StudioBorderSubtle
import com.example.ui.theme.StudioStageCharcoal
import com.example.ui.theme.StudioWalnutElevated
import com.example.ui.theme.StudioWalnutSurface
import com.example.ui.viewmodel.PracticeUiState
import com.example.ui.viewmodel.SessionRecapState

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun PracticeStageScreen(
    uiState: PracticeUiState,
    onBack: () -> Unit,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onTogglePreview: () -> Unit,
    onSelectSection: (Int?) -> Unit,
    onSelectMode: (PracticeMode) -> Unit,
    onSelectTempoMultiplier: (Float) -> Unit,
    onToggleOctaveForgiving: () -> Unit,
    onToggleFullKeyboard: () -> Unit,
    onRestart: () -> Unit,
    onDismissRecap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var micPermissionDenied by rememberSaveable { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        micPermissionDenied = !granted
        if (granted) {
            onStartListening()
        }
    }

    fun requestOrStartListening() {
        if (uiState.isListening) {
            onStopListening()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            micPermissionDenied = false
            onStartListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    BackHandler {
        onStopListening()
        onBack()
    }

    DisposableEffect(activity) {
        onDispose {
            // Preserve live microphone listening across screen rotation / configuration changes
            if (activity?.isChangingConfigurations != true) {
                onStopListening()
            }
        }
    }

    val tutorial = uiState.tutorial
    val activeNote = uiState.allNotes.getOrNull(uiState.currentNoteIndex)?.note
    val activeSection = uiState.selectedSectionIndex?.let { tutorial?.sections?.getOrNull(it) }
        ?: uiState.allNotes.getOrNull(uiState.currentNoteIndex)?.let { indexed ->
            tutorial?.sections?.getOrNull(indexed.sectionIndex)
        }

    val bannerBg by animateColorAsState(
        targetValue = when {
            uiState.feedbackIsCorrection -> NoteCoralContainer
            uiState.liveDetectedPitch?.isMatch == true -> NoteEmeraldContainer
            else -> StudioWalnutSurface
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "bannerBg"
    )
    val bannerBorder by animateColorAsState(
        targetValue = when {
            uiState.feedbackIsCorrection -> NoteCoral.copy(alpha = 0.7f)
            uiState.liveDetectedPitch?.isMatch == true -> NoteEmerald.copy(alpha = 0.7f)
            else -> StudioBorderSubtle
        },
        label = "bannerBorder"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val isLandscape = maxWidth > maxHeight && maxHeight < 540.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isLandscape) 12.dp else 14.dp, vertical = if (isLandscape) 4.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 5.dp else 8.dp)
        ) {
            // 1. Top Studio Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        onStopListening()
                        onBack()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(StudioWalnutSurface)
                        .border(1.dp, StudioBorderSubtle, CircleShape)
                        .testTag("practice_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to library",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(modifier = if (isLandscape) Modifier.width(170.dp) else Modifier.weight(1f)) {
                    Text(
                        text = tutorial?.title ?: "Practice Stage",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${tutorial?.keySignature ?: "C Major"} • ${(tutorial?.bpm ?: 76) * uiState.tempoMultiplier} BPM • Streak ${uiState.currentStreak}"
                            .replace(".0 ", " "),
                        style = MaterialTheme.typography.labelSmall,
                        color = FeltGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // In landscape, show compact inline correction/coaching pill in header to free vertical space
                if (isLandscape) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(bannerBg)
                            .border(1.dp, bannerBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = uiState.feedbackBanner,
                            style = MaterialTheme.typography.labelLarge,
                            color = when {
                                uiState.feedbackIsCorrection -> NoteCoral
                                uiState.liveDetectedPitch?.isMatch == true -> NoteEmerald
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (activeNote != null) {
                            Text(
                                text = "${activeNote.hand}·F${activeNote.finger}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StageAmber,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(StudioWalnutElevated)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Live Mic Tuning Pill
                val detected = uiState.liveDetectedPitch
                val meterFraction = ((uiState.micVolumeDb + 60f) / 60f).coerceIn(0f, 1f)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioWalnutSurface)
                        .border(
                            1.dp,
                            when {
                                detected?.isMatch == true -> NoteEmerald
                                detected != null -> NoteCoral
                                uiState.isListening -> StageAmber.copy(alpha = 0.6f)
                                else -> StudioBorderSubtle
                            },
                            RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Microphone tuning level",
                        tint = if (uiState.isListening) StageAmber else FeltGray,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.width(54.dp)) {
                        Text(
                            text = detected?.let {
                                val sign = if (it.centsOffset >= 0) "+" else ""
                                "${it.noteLabel} $sign${it.centsOffset}c"
                            } ?: if (uiState.isListening) "LISTENING" else "MIC OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                detected?.isMatch == true -> NoteEmerald
                                detected != null -> NoteCoral
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1
                        )
                        LinearProgressIndicator(
                            progress = { if (uiState.isListening) meterFraction else 0f },
                            color = if (detected?.isMatch == true) NoteEmerald else StageAmber,
                            trackColor = StudioWalnutElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }

                // Hear Phrase Button
                OutlinedButton(
                    onClick = onTogglePreview,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("hear_phrase_button")
                ) {
                    Icon(
                        imageVector = if (uiState.isPreviewPlaying) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Hear phrase preview",
                        tint = StageAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (uiState.isPreviewPlaying) "Stop" else "Hear")
                }
            }

            if (!isLandscape) {
                // 2. Section Loop Chips (Portrait row)
                if (tutorial != null && tutorial.sections.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionChips(
                            sections = tutorial.sections.map { it.title },
                            selectedSectionIndex = uiState.selectedSectionIndex,
                            onSelectSection = onSelectSection
                        )
                    }
                }

                // 3. Real-Time Correction & Micro-Coaching Banner (Portrait Card)
                Card(
                    colors = CardDefaults.cardColors(containerColor = bannerBg),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, bannerBorder, MaterialTheme.shapes.medium)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = uiState.feedbackBanner,
                                style = MaterialTheme.typography.titleMedium,
                                color = when {
                                    uiState.feedbackIsCorrection -> NoteCoral
                                    uiState.liveDetectedPitch?.isMatch == true -> NoteEmerald
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (activeNote != null) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${activeNote.hand} • Finger ${activeNote.finger}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StageAmber,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(StudioWalnutElevated)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (activeSection != null && activeSection.coachingTip.isNotBlank()) {
                            Text(
                                text = "Tip: ${activeSection.coachingTip}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Mic Permission or Audio Error Notice
            if (micPermissionDenied || uiState.audioError != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = if (isLandscape) 6.dp else 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = uiState.audioError
                                ?: "Microphone access is needed to listen to your piano notes and correct mistakes.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = if (isLandscape) 1 else 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(
                            onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Allow Mic", color = StageAmber)
                        }
                    }
                }
            }

            // 4. Split Notation Stage: Labeled Sheet Staff stacked above full-width Falling Notes & Keyboard
            // Keeping the piano bar full-width in both vertical and horizontal modes gives the entire 88-key
            // keyboard maximum horizontal resolution.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 5.dp else 8.dp)
            ) {
                LabeledStaffCanvas(
                    notes = uiState.allNotes,
                    activeRange = uiState.activeRangeIndices,
                    noteStatuses = uiState.noteStatuses,
                    currentBeat = uiState.currentBeat,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(if (isLandscape) 0.36f else 0.42f)
                )
                FallingNotesAndKeysCanvas(
                    notes = uiState.allNotes,
                    activeRange = uiState.activeRangeIndices,
                    noteStatuses = uiState.noteStatuses,
                    currentBeat = uiState.currentBeat,
                    currentTargetMidi = activeNote?.midiNote?.toInt(),
                    liveDetectedPitch = uiState.liveDetectedPitch,
                    showFullKeyboard = uiState.showFullKeyboard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(if (isLandscape) 0.64f else 0.58f)
                )
            }

            // 5. Bottom Studio Control Deck
            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PracticeControlChips(
                            uiState = uiState,
                            onSelectMode = onSelectMode,
                            onSelectTempoMultiplier = onSelectTempoMultiplier,
                            onToggleFullKeyboard = onToggleFullKeyboard,
                            onToggleOctaveForgiving = onToggleOctaveForgiving
                        )
                        if (tutorial != null && tutorial.sections.isNotEmpty()) {
                            SectionChips(
                                sections = tutorial.sections.map { it.title },
                                selectedSectionIndex = uiState.selectedSectionIndex,
                                onSelectSection = onSelectSection
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onRestart,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("restart_practice_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Restart song",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Restart")
                    }

                    Button(
                        onClick = { requestOrStartListening() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (uiState.isListening) NoteEmerald else StageAmber,
                            contentColor = StudioStageCharcoal
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("listen_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.isListening) "Pause Mic" else "Listen",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PracticeControlChips(
                            uiState = uiState,
                            onSelectMode = onSelectMode,
                            onSelectTempoMultiplier = onSelectTempoMultiplier,
                            onToggleFullKeyboard = onToggleFullKeyboard,
                            onToggleOctaveForgiving = onToggleOctaveForgiving
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onRestart,
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("restart_practice_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Restart song",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restart")
                        }

                        Button(
                            onClick = { requestOrStartListening() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (uiState.isListening) NoteEmerald else StageAmber,
                                contentColor = StudioStageCharcoal
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("listen_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (uiState.isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (uiState.isListening) "Pause Microphone" else "Listen to My Piano",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    // Session Recap & AI Coach Modal
    val recap = uiState.sessionRecap
    if (recap != null) {
        SessionRecapDialog(
            recap = recap,
            onPracticeAgain = {
                onDismissRecap()
                onRestart()
            },
            onBackToLibrary = {
                onDismissRecap()
                onBack()
            }
        )
    }
}

@Composable
private fun SectionChips(
    sections: List<String>,
    selectedSectionIndex: Int?,
    onSelectSection: (Int?) -> Unit
) {
    FilterChip(
        selected = selectedSectionIndex == null,
        onClick = { onSelectSection(null) },
        label = { Text("Full Song") },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        modifier = Modifier.testTag("section_chip_full")
    )
    sections.forEachIndexed { idx, title ->
        FilterChip(
            selected = selectedSectionIndex == idx,
            onClick = { onSelectSection(idx) },
            label = { Text("Loop: $title") },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
            ),
            modifier = Modifier.testTag("section_chip_$idx")
        )
    }
}

@Composable
private fun PracticeControlChips(
    uiState: PracticeUiState,
    onSelectMode: (PracticeMode) -> Unit,
    onSelectTempoMultiplier: (Float) -> Unit,
    onToggleFullKeyboard: () -> Unit,
    onToggleOctaveForgiving: () -> Unit
) {
    FilterChip(
        selected = uiState.practiceMode == PracticeMode.WAIT_FOR_NOTE,
        onClick = { onSelectMode(PracticeMode.WAIT_FOR_NOTE) },
        label = { Text("Wait for Note") },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        modifier = Modifier.testTag("mode_wait_chip")
    )
    FilterChip(
        selected = uiState.practiceMode == PracticeMode.TEMPO_FLOW,
        onClick = { onSelectMode(PracticeMode.TEMPO_FLOW) },
        label = { Text("Tempo Flow") },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        modifier = Modifier.testTag("mode_flow_chip")
    )

    listOf(0.6f to "0.6x", 0.75f to "0.75x", 1.0f to "1.0x").forEach { (mult, label) ->
        FilterChip(
            selected = uiState.tempoMultiplier == mult,
            onClick = { onSelectTempoMultiplier(mult) },
            label = { Text(label) },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = StudioWalnutElevated,
                selectedLabelColor = StageAmber
            ),
            modifier = Modifier.testTag("tempo_chip_$label")
        )
    }

    FilterChip(
        selected = uiState.showFullKeyboard,
        onClick = onToggleFullKeyboard,
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Piano,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        },
        label = { Text(if (uiState.showFullKeyboard) "88 Keys" else "Focused Keys") },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedLeadingIconColor = StageAmber
        ),
        modifier = Modifier.testTag("keyboard_range_chip")
    )

    FilterChip(
        selected = uiState.octaveForgiving,
        onClick = onToggleOctaveForgiving,
        label = { Text("Any Octave") },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = StudioWalnutElevated,
            selectedLabelColor = NoteEmerald
        ),
        modifier = Modifier.testTag("octave_forgiving_chip")
    )
}

@Composable
private fun SessionRecapDialog(
    recap: SessionRecapState,
    onPracticeAgain: () -> Unit,
    onBackToLibrary: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onPracticeAgain,
        containerColor = StudioWalnutSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = NoteEmerald,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Run Complete!",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(StudioWalnutElevated)
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    RecapStat("ACCURACY", "${recap.accuracyPercent}%")
                    RecapStat("HITS", "${recap.notesHit}/${recap.notesTotal}")
                    RecapStat("STREAK", "${recap.bestStreak}")
                }

                Text(
                    text = "Focus spots: ${recap.missedNotesSummary}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(StudioWalnutElevated)
                        .border(1.dp, StageAmber.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = StageAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "AI PIANO COACH",
                            style = MaterialTheme.typography.labelSmall,
                            color = StageAmber
                        )
                    }

                    when {
                        recap.isLoadingTips -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = StageAmber,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Analyzing your phrasing & missed notes...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        recap.tipsError != null -> {
                            Text(
                                text = recap.tipsError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = NoteCoral
                            )
                        }
                        else -> {
                            recap.coachTips.forEach { tip ->
                                Text(
                                    text = "• $tip",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onPracticeAgain,
                colors = ButtonDefaults.buttonColors(
                    containerColor = StageAmber,
                    contentColor = StudioStageCharcoal
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("recap_practice_again_button")
            ) {
                Text("Play Again")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onBackToLibrary,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("recap_back_library_button")
            ) {
                Text("Studio Library", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
private fun RecapStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = FeltGray
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = StageAmber
        )
    }
}
