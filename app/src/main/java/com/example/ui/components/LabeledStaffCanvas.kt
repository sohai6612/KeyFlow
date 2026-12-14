package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MidiNoteUtils
import com.example.ui.theme.FeltGray
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NoteCoral
import com.example.ui.theme.NoteEmerald
import com.example.ui.theme.NoteSkyLeftHand
import com.example.ui.theme.StageAmber
import com.example.ui.theme.StageAmberGlow
import com.example.ui.theme.StudioBorderSubtle
import com.example.ui.theme.StudioStageCharcoal
import com.example.ui.theme.StudioWalnutSurface
import com.example.ui.theme.WarmIvory
import com.example.ui.viewmodel.IndexedPracticeNote
import com.example.ui.viewmodel.NoteStatus

/**
 * Renders a beginner-friendly labeled musical staff where every notehead displays
 * its note letter (e.g., E5, D#5) and finger number (1..5), scrolling smoothly
 * around the glowing amber playhead at [currentBeat].
 */
@Composable
fun LabeledStaffCanvas(
    notes: List<IndexedPracticeNote>,
    activeRange: IntRange,
    noteStatuses: Map<Int, NoteStatus>,
    currentBeat: Double,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val visibleNotes = if (activeRange.isEmpty()) {
        emptyList()
    } else {
        notes.subList(activeRange.first, (activeRange.last + 1).coerceAtMost(notes.size))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(StudioWalnutSurface)
            .border(1.dp, StudioBorderSubtle, RoundedCornerShape(18.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            // Treble staff lines sit around diatonic steps +2 (E4), +4 (G4), +6 (B4), +8 (D5), +10 (F5)
            // Bass staff lines sit around -10 (G2), -8 (B2), -6 (D3), -4 (F3), -2 (A3)
            // C4 (Middle C) sits at step 0 right between them!
            val stepSpacing = (h / 24f).coerceIn(5.5f, 11f)
            val middleCY = h * 0.54f

            fun stepToY(diatonicStep: Int): Float =
                middleCY - (diatonicStep * stepSpacing * 0.55f)

            val staffLineSteps = listOf(2, 4, 6, 8, 10, -2, -4, -6, -8, -10)
            staffLineSteps.forEach { step ->
                val y = stepToY(step)
                val isTreble = step > 0
                drawLine(
                    color = StudioBorderSubtle.copy(alpha = if (isTreble) 0.95f else 0.55f),
                    start = Offset(18f, y),
                    end = Offset(w - 18f, y),
                    strokeWidth = 1.4f
                )
            }

            // Faint Middle C guide line
            drawLine(
                color = FeltGray.copy(alpha = 0.25f),
                start = Offset(18f, middleCY),
                end = Offset(w - 18f, middleCY),
                strokeWidth = 1.1f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 10f))
            )

            // Clef labels on left margin
            val clefStyle = TextStyle(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = FeltGray
            )
            drawText(
                textMeasurer = textMeasurer,
                text = "RH",
                topLeft = Offset(10f, stepToY(9) - 10f),
                style = clefStyle
            )
            drawText(
                textMeasurer = textMeasurer,
                text = "LH",
                topLeft = Offset(10f, stepToY(-5) - 10f),
                style = clefStyle
            )

            // Playhead sits at 24% from left so learner sees upcoming notes cleanly
            val playheadX = w * 0.24f
            val pixelsPerBeat = (w * 0.14f).coerceIn(56f, 110f)

            // Draw measure barlines across visible beat window
            val minVisibleBeat = (currentBeat - 2.0).coerceAtLeast(0.0)
            val maxVisibleBeat = currentBeat + ((w - playheadX) / pixelsPerBeat) + 1.0
            val startMeasureBeat = (minVisibleBeat.toInt() / 4) * 4
            var barBeat = startMeasureBeat.toDouble()
            while (barBeat <= maxVisibleBeat) {
                val x = playheadX + ((barBeat - currentBeat) * pixelsPerBeat).toFloat()
                if (x in 34f..(w - 16f)) {
                    drawLine(
                        color = StudioBorderSubtle.copy(alpha = 0.6f),
                        start = Offset(x, stepToY(10)),
                        end = Offset(x, stepToY(-10)),
                        strokeWidth = 1.2f
                    )
                }
                barBeat += 4.0
            }

            // Glowing amber playhead line
            drawLine(
                color = StageAmber.copy(alpha = 0.26f),
                start = Offset(playheadX, 14f),
                end = Offset(playheadX, h - 14f),
                strokeWidth = 10f
            )
            drawLine(
                color = StageAmber,
                start = Offset(playheadX, 14f),
                end = Offset(playheadX, h - 14f),
                strokeWidth = 2.5f
            )

            // Draw visible labeled noteheads
            val noteRadius = (stepSpacing * 1.15f).coerceIn(11f, 16f)
            visibleNotes.forEach { indexed ->
                val note = indexed.note
                val x = playheadX + ((note.startBeat - currentBeat) * pixelsPerBeat).toFloat()
                if (x < 34f || x > w + 24f) return@forEach

                val step = MidiNoteUtils.diatonicStepFromC4(note.midiNote.toInt())
                val y = stepToY(step).coerceIn(noteRadius + 16f, h - noteRadius - 12f)

                val status = noteStatuses[indexed.globalIndex] ?: NoteStatus.UPCOMING
                val fillColor = when (status) {
                    NoteStatus.ACTIVE -> StageAmber
                    NoteStatus.HIT -> NoteEmerald
                    NoteStatus.MISSED -> NoteCoral
                    NoteStatus.UPCOMING -> if (note.hand == "LH") NoteSkyLeftHand else WarmIvory
                }
                val inkColor = StudioStageCharcoal

                // Ledger line for Middle C (step == 0) or above F5 / below G2
                if (step == 0 || step >= 12 || step <= -12) {
                    drawLine(
                        color = fillColor.copy(alpha = 0.7f),
                        start = Offset(x - noteRadius - 6f, y),
                        end = Offset(x + noteRadius + 6f, y),
                        strokeWidth = 2f
                    )
                }

                // Active glow halo
                if (status == NoteStatus.ACTIVE) {
                    drawCircle(
                        color = StageAmberGlow.copy(alpha = 0.28f),
                        radius = noteRadius + 6f,
                        center = Offset(x, y)
                    )
                }

                // Stem
                val stemUp = step < 6
                val stemEndY = if (stemUp) y - noteRadius * 2.1f else y + noteRadius * 2.1f
                val stemX = if (stemUp) x + noteRadius - 2f else x - noteRadius + 2f
                drawLine(
                    color = fillColor.copy(alpha = 0.85f),
                    start = Offset(stemX, y),
                    end = Offset(stemX, stemEndY),
                    strokeWidth = 2.2f
                )

                // Notehead circle
                drawCircle(
                    color = fillColor,
                    radius = noteRadius,
                    center = Offset(x, y)
                )

                // Note label centered inside notehead (e.g., "E5", "F#4")
                val labelLayout = textMeasurer.measure(
                    text = note.noteLabel,
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (note.noteLabel.length >= 3) 8.5.sp else 9.5.sp,
                        color = inkColor
                    )
                )
                drawText(
                    textLayoutResult = labelLayout,
                    topLeft = Offset(
                        x - labelLayout.size.width / 2f,
                        y - labelLayout.size.height / 2f
                    )
                )

                // Finger badge above or below note
                val fingerLayout = textMeasurer.measure(
                    text = "${note.finger}",
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 9.sp,
                        color = if (status == NoteStatus.ACTIVE) StageAmber else FeltGray
                    )
                )
                val fingerY = if (stemUp) y + noteRadius + 2f else y - noteRadius - fingerLayout.size.height - 2f
                drawText(
                    textLayoutResult = fingerLayout,
                    topLeft = Offset(
                        x - fingerLayout.size.width / 2f,
                        fingerY.coerceIn(2f, h - fingerLayout.size.height - 2f)
                    )
                )
            }
        }

        Text(
            text = "LABELED STAFF • NOTE + FINGER",
            style = MaterialTheme.typography.labelSmall,
            color = FeltGray,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}
