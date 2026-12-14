package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextMeasurer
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
import com.example.ui.theme.StudioWalnutElevated
import com.example.ui.theme.StudioWalnutSurface
import com.example.ui.theme.WarmIvory
import com.example.ui.viewmodel.DetectedPitchDisplay
import com.example.ui.viewmodel.IndexedPracticeNote
import com.example.ui.viewmodel.NoteStatus

fun keyboardMidiRange(showFullKeyboard: Boolean): IntRange =
    if (showFullKeyboard) 21..108 else 48..84

/**
 * Renders falling note bars cascading onto an acoustic visual reference keyboard.
 * Supports both the full 88-key piano (A0..C8) and a focused 3-octave view (C3..C6).
 */
@Composable
fun FallingNotesAndKeysCanvas(
    notes: List<IndexedPracticeNote>,
    activeRange: IntRange,
    noteStatuses: Map<Int, NoteStatus>,
    currentBeat: Double,
    currentTargetMidi: Int?,
    liveDetectedPitch: DetectedPitchDisplay?,
    showFullKeyboard: Boolean = true,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val visibleNotes = if (activeRange.isEmpty()) {
        emptyList()
    } else {
        notes.subList(activeRange.first, (activeRange.last + 1).coerceAtMost(notes.size))
    }

    val midiRange = keyboardMidiRange(showFullKeyboard)
    val startMidi = midiRange.first
    val endMidi = midiRange.last

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(StudioStageCharcoal)
            .border(1.dp, StudioBorderSubtle, RoundedCornerShape(18.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val keyboardHeight = (h * 0.34f).coerceIn(66f, 128f)
            val waterfallHeight = (h - keyboardHeight).coerceAtLeast(40f)

            // Map every white key between startMidi..endMidi to equal horizontal slots
            val whiteMidis = (startMidi..endMidi).filter { !MidiNoteUtils.isBlackKey(it) }
            val whiteCount = whiteMidis.size.coerceAtLeast(1)
            val whiteKeyWidth = w / whiteCount
            val blackKeyWidth = (whiteKeyWidth * 0.62f).coerceAtLeast(2.5f)
            val blackKeyHeight = keyboardHeight * 0.62f
            val isDenseKeyboard = whiteCount > 30

            val keyXMap = HashMap<Int, Pair<Float, Float>>(endMidi - startMidi + 2)
            var whiteIdx = 0
            for (midi in startMidi..endMidi) {
                if (!MidiNoteUtils.isBlackKey(midi)) {
                    val x = whiteIdx * whiteKeyWidth
                    keyXMap[midi] = x to whiteKeyWidth
                    whiteIdx++
                } else {
                    val x = whiteIdx * whiteKeyWidth - blackKeyWidth / 2f
                    keyXMap[midi] = x to blackKeyWidth
                }
            }

            fun midiToRect(midi: Int): Pair<Float, Float> {
                val resolved = if (showFullKeyboard) {
                    midi.coerceIn(startMidi, endMidi)
                } else {
                    when {
                        midi < startMidi -> startMidi + ((midi - startMidi) % 12 + 12) % 12
                        midi > endMidi -> endMidi - 12 + ((midi - endMidi) % 12 + 12) % 12
                        else -> midi
                    }
                }
                return keyXMap[resolved] ?: (0f to whiteKeyWidth)
            }

            // Octave guide lines (at every C in visible range; Middle C highlighted)
            val octaveCs = (startMidi..endMidi).filter { it % 12 == 0 }
            octaveCs.forEach { cMidi ->
                val (cx, _) = midiToRect(cMidi)
                val isMiddleC = cMidi == 60
                drawLine(
                    color = if (isMiddleC) {
                        StageAmber.copy(alpha = 0.28f)
                    } else {
                        StudioBorderSubtle.copy(alpha = 0.42f)
                    },
                    start = Offset(cx, 0f),
                    end = Offset(cx, waterfallHeight),
                    strokeWidth = if (isMiddleC) 1.5f else 1f
                )
            }

            // Hit-line glow right above the keyboard
            drawLine(
                color = StageAmber.copy(alpha = 0.65f),
                start = Offset(0f, waterfallHeight),
                end = Offset(w, waterfallHeight),
                strokeWidth = 2.5f
            )

            // Draw falling note bars (looking ahead 4.5 beats)
            val lookAheadBeats = 4.5
            val pixelsPerBeat = waterfallHeight / lookAheadBeats.toFloat()

            visibleNotes.forEach { indexed ->
                val note = indexed.note
                val beatsUntilStart = note.startBeat - currentBeat
                val beatsUntilEnd = (note.startBeat + note.durationBeats) - currentBeat
                if (beatsUntilEnd < -0.3 || beatsUntilStart > lookAheadBeats + 0.5) return@forEach

                val (kx, kw) = midiToRect(note.midiNote.toInt())
                val barBottom = waterfallHeight - (beatsUntilStart * pixelsPerBeat).toFloat()
                val barHeight = (note.durationBeats * pixelsPerBeat).toFloat().coerceAtLeast(18f)
                val barTop = barBottom - barHeight

                if (barBottom < 0f || barTop > waterfallHeight) return@forEach

                val clampedTop = barTop.coerceAtLeast(2f)
                val clampedBottom = barBottom.coerceAtMost(waterfallHeight - 2f)
                val clampedHeight = (clampedBottom - clampedTop).coerceAtLeast(14f)

                val status = noteStatuses[indexed.globalIndex] ?: NoteStatus.UPCOMING
                val barColor = when (status) {
                    NoteStatus.ACTIVE -> StageAmber
                    NoteStatus.HIT -> NoteEmerald
                    NoteStatus.MISSED -> NoteCoral
                    NoteStatus.UPCOMING -> if (note.hand == "LH") NoteSkyLeftHand else WarmIvory.copy(alpha = 0.9f)
                }

                val pad = if (kw < 14f) 0.5f else (kw * 0.10f).coerceAtLeast(1.5f)
                val barWidth = (kw - pad * 2f).coerceAtLeast(3.5f)
                val barLeft = kx + (kw - barWidth) / 2f
                val corner = if (kw < 14f) 3f else 6f
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(barLeft, clampedTop),
                    size = Size(barWidth, clampedHeight),
                    cornerRadius = CornerRadius(corner, corner)
                )

                if (clampedHeight >= 18f && kw >= 18f) {
                    val textLayout = textMeasurer.measure(
                        text = note.noteLabel,
                        style = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.5.sp,
                            color = StudioStageCharcoal
                        )
                    )
                    if (textLayout.size.width <= kw - 1f) {
                        drawText(
                            textLayoutResult = textLayout,
                            topLeft = Offset(
                                kx + (kw - textLayout.size.width) / 2f,
                                clampedBottom - textLayout.size.height - 3f
                            )
                        )
                    }
                }
            }

            // Draw White Keys first
            val keyGap = if (whiteKeyWidth < 16f) 0.65f else 1f
            val keyCorner = if (whiteKeyWidth < 16f) 2f else 4f
            for (midi in startMidi..endMidi) {
                if (MidiNoteUtils.isBlackKey(midi)) continue
                val (kx, kw) = keyXMap[midi] ?: continue
                val isTarget = currentTargetMidi == midi
                val isDetected = liveDetectedPitch?.midiNote == midi

                val keyColor = when {
                    isDetected && liveDetectedPitch?.isMatch == true -> NoteEmerald
                    isDetected && liveDetectedPitch?.isMatch == false -> NoteCoral
                    isTarget -> StageAmberGlow
                    else -> WarmIvory
                }

                drawRoundRect(
                    color = keyColor,
                    topLeft = Offset(kx + keyGap, waterfallHeight + 2f),
                    size = Size((kw - keyGap * 2f).coerceAtLeast(2f), keyboardHeight - 4f),
                    cornerRadius = CornerRadius(keyCorner, keyCorner)
                )

                val shouldLabelC = if (isDenseKeyboard) {
                    val isEvenOctaveC = midi % 24 == 0 // C2, C4, C6, C8 fit cleanly on portrait 88-key strips
                    (midi % 12 == 0) && (whiteKeyWidth >= 14f || isEvenOctaveC)
                } else {
                    midi % 12 == 0
                }
                val drawBottomLabel = shouldLabelC || (!isDenseKeyboard && (isTarget || isDetected))
                if (drawBottomLabel) {
                    val label = MidiNoteUtils.midiToLabel(midi)
                    val measured = textMeasurer.measure(
                        text = label,
                        style = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = if (isTarget || midi == 60) FontWeight.Bold else FontWeight.Medium,
                            fontSize = if (isDenseKeyboard) 7.sp else 8.sp,
                            color = if (midi == 60 && !isTarget && !isDetected) {
                                StudioWalnutElevated
                            } else {
                                StudioStageCharcoal
                            }
                        )
                    )
                    val textX = (kx + (kw - measured.size.width) / 2f)
                        .coerceIn(2f, (w - measured.size.width - 2f).coerceAtLeast(2f))
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(
                            textX,
                            h - measured.size.height - 4f
                        )
                    )
                }
            }

            // Draw Black Keys on top
            for (midi in startMidi..endMidi) {
                if (!MidiNoteUtils.isBlackKey(midi)) continue
                val (kx, kw) = keyXMap[midi] ?: continue
                val isTarget = currentTargetMidi == midi
                val isDetected = liveDetectedPitch?.midiNote == midi

                val keyColor = when {
                    isDetected && liveDetectedPitch?.isMatch == true -> NoteEmerald
                    isDetected && liveDetectedPitch?.isMatch == false -> NoteCoral
                    isTarget -> StageAmber
                    else -> StudioWalnutElevated
                }

                drawRoundRect(
                    color = keyColor,
                    topLeft = Offset(kx, waterfallHeight + 2f),
                    size = Size(kw, blackKeyHeight),
                    cornerRadius = CornerRadius(keyCorner, keyCorner)
                )

                if (!isDenseKeyboard && (isTarget || isDetected)) {
                    val label = MidiNoteUtils.midiToLabel(midi)
                    val measured = textMeasurer.measure(
                        text = label,
                        style = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 7.5.sp,
                            color = StudioStageCharcoal
                        )
                    )
                    if (measured.size.width <= kw + 4f) {
                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(
                                kx + (kw - measured.size.width) / 2f,
                                waterfallHeight + blackKeyHeight - measured.size.height - 4f
                            )
                        )
                    }
                }
            }

            // In 88-key mode, draw crisp floating callouts above the hit-line for target & detected keys
            if (isDenseKeyboard) {
                if (currentTargetMidi != null && currentTargetMidi in startMidi..endMidi) {
                    val (tx, tw) = midiToRect(currentTargetMidi)
                    drawKeyCallout(
                        textMeasurer = textMeasurer,
                        label = MidiNoteUtils.midiToLabel(currentTargetMidi),
                        centerX = tx + tw / 2f,
                        hitLineY = waterfallHeight,
                        canvasWidth = w,
                        pillColor = StageAmber,
                        textColor = StudioStageCharcoal
                    )
                }
                if (liveDetectedPitch != null &&
                    liveDetectedPitch.midiNote in startMidi..endMidi &&
                    liveDetectedPitch.midiNote != currentTargetMidi
                ) {
                    val (dx, dw) = midiToRect(liveDetectedPitch.midiNote)
                    drawKeyCallout(
                        textMeasurer = textMeasurer,
                        label = liveDetectedPitch.noteLabel,
                        centerX = dx + dw / 2f,
                        hitLineY = waterfallHeight,
                        canvasWidth = w,
                        pillColor = if (liveDetectedPitch.isMatch) NoteEmerald else NoteCoral,
                        textColor = StudioStageCharcoal
                    )
                }
            }
        }

        Text(
            text = if (showFullKeyboard) {
                "88-KEY PIANO (A0–C8) • PLAY YOUR PIANO"
            } else {
                "FOCUSED KEYS (C3–C6) • PLAY YOUR PIANO"
            },
            style = MaterialTheme.typography.labelSmall,
            color = FeltGray,
            modifier = Modifier
                .align(Alignment.TopStart)
                .background(StudioWalnutSurface.copy(alpha = 0.72f), RoundedCornerShape(bottomEnd = 10.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawKeyCallout(
    textMeasurer: TextMeasurer,
    label: String,
    centerX: Float,
    hitLineY: Float,
    canvasWidth: Float,
    pillColor: Color,
    textColor: Color
) {
    val measured = textMeasurer.measure(
        text = label,
        style = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            color = textColor
        )
    )
    val pillW = measured.size.width + 10f
    val pillH = measured.size.height + 4f
    val pillX = (centerX - pillW / 2f).coerceIn(4f, (canvasWidth - pillW - 4f).coerceAtLeast(4f))
    val pillY = (hitLineY - pillH - 4f).coerceAtLeast(4f)
    drawRoundRect(
        color = pillColor,
        topLeft = Offset(pillX, pillY),
        size = Size(pillW, pillH),
        cornerRadius = CornerRadius(6f, 6f)
    )
    drawText(
        textLayoutResult = measured,
        topLeft = Offset(pillX + 5f, pillY + 2f)
    )
}
