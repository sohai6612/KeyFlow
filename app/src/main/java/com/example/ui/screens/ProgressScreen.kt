package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.data.model.PracticeMode
import com.example.data.model.PracticeSession
import com.example.ui.theme.FeltGray
import com.example.ui.theme.NoteEmerald
import com.example.ui.theme.StageAmber
import com.example.ui.theme.StudioBorderSubtle
import com.example.ui.theme.StudioWalnutElevated
import com.example.ui.theme.StudioWalnutSurface
import com.example.ui.viewmodel.UiState

@Composable
fun ProgressScreen(
    sessionsState: UiState<List<PracticeSession>>,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "PRACTICE JOURNAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = StageAmber
                    )
                    Text(
                        text = "Progress & Coach Notes",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            when (sessionsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = StageAmber)
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = sessionsState.message,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    val sessions = sessionsState.data
                    if (sessions.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = StudioWalnutSurface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, StudioBorderSubtle, MaterialTheme.shapes.large)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = StageAmber,
                                        modifier = Modifier.size(38.dp)
                                    )
                                    Text(
                                        text = "No finished sessions yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Complete a song run with your piano microphone active to unlock accuracy trends and personalized AI Coach tips.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        item {
                            val avgAccuracy = sessions.map { it.accuracyPercent }.average().toInt()
                            val bestStreak = sessions.maxOf { it.bestStreak }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                StatSummaryCard(
                                    label = "RUNS",
                                    value = "${sessions.size}",
                                    modifier = Modifier.weight(1f)
                                )
                                StatSummaryCard(
                                    label = "AVG ACCURACY",
                                    value = "$avgAccuracy%",
                                    modifier = Modifier.weight(1f)
                                )
                                StatSummaryCard(
                                    label = "BEST STREAK",
                                    value = "$bestStreak",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        items(sessions, key = { it.id.ifBlank { it.songTitle + it.accuracyPercent } }) { session ->
                            SessionCoachCard(session = session)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun StatSummaryCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = StudioWalnutSurface),
        modifier = modifier.border(1.dp, StudioBorderSubtle, MaterialTheme.shapes.medium)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = FeltGray
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = StageAmber
            )
        }
    }
}

@Composable
private fun SessionCoachCard(session: PracticeSession) {
    val modeLabel = PracticeMode.fromWire(session.practiceMode).label
    Card(
        colors = CardDefaults.cardColors(containerColor = StudioWalnutSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioBorderSubtle, MaterialTheme.shapes.medium)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.songTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$modeLabel • ${session.notesHit}/${session.notesTotal} notes • Streak ${session.bestStreak}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioWalnutElevated)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = NoteEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${session.accuracyPercent}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = NoteEmerald
                    )
                }
            }

            if (session.missedNotesSummary.isNotBlank()) {
                Text(
                    text = "Focus spots: ${session.missedNotesSummary}",
                    style = MaterialTheme.typography.labelMedium,
                    color = FeltGray
                )
            }

            if (session.aiCoachTips.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioWalnutElevated)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = StageAmber,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "COACH TIPS",
                            style = MaterialTheme.typography.labelSmall,
                            color = StageAmber
                        )
                    }
                    session.aiCoachTips.forEach { tip ->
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
}
