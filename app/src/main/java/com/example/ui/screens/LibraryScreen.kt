package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.SongTutorial
import com.example.data.model.TutorialDifficulty
import com.example.data.model.TutorialSource
import com.example.ui.theme.FeltGray
import com.example.ui.theme.NoteEmerald
import com.example.ui.theme.StageAmber
import com.example.ui.theme.StudioBorderSubtle
import com.example.ui.theme.StudioStageCharcoal
import com.example.ui.theme.StudioWalnutElevated
import com.example.ui.theme.StudioWalnutSurface
import com.example.ui.viewmodel.UiState

fun filterSongTutorials(
    tutorials: List<SongTutorial>,
    searchQuery: String,
    difficultyFilter: TutorialDifficulty?
): List<SongTutorial> {
    val tokens = searchQuery
        .trim()
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() }

    return tutorials.filter { tut ->
        val matchesDifficulty = difficultyFilter == null || tut.difficulty == difficultyFilter.wireValue
        if (!matchesDifficulty) return@filter false
        if (tokens.isEmpty()) return@filter true

        val diffLabel = TutorialDifficulty.fromWire(tut.difficulty).label
        val searchableText = "${tut.title} ${tut.artist} ${tut.difficulty} $diffLabel"
        tokens.all { token -> searchableText.contains(token, ignoreCase = true) }
    }
}

@Composable
fun LibraryScreen(
    tutorialsState: UiState<List<SongTutorial>>,
    userDisplayName: String?,
    onOpenTutorial: (SongTutorial) -> Unit,
    onNavigateToCreator: () -> Unit,
    onDeleteTutorial: (String) -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilterWire by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedFilter = selectedFilterWire?.let { wire ->
        TutorialDifficulty.entries.firstOrNull { it.wireValue == wire }
    }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        val isCompactLandscape = maxWidth > maxHeight && maxHeight < 540.dp

        LazyColumn(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                horizontal = 20.dp,
                vertical = if (isCompactLandscape) 10.dp else 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(if (isCompactLandscape) 12.dp else 16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "STUDIO REPERTOIRE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (!userDisplayName.isNullOrBlank()) {
                                "Welcome, ${userDisplayName.substringBefore(" ")}"
                            } else {
                                "Your Piano Studio"
                            },
                            style = if (isCompactLandscape) {
                                MaterialTheme.typography.headlineMedium
                            } else {
                                MaterialTheme.typography.headlineLarge
                            },
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onSignOutClick,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(StudioWalnutSurface)
                            .border(1.dp, StudioBorderSubtle, CircleShape)
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Sign out",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Custom Song Creator Hero CTA Card (compact horizontal arrangement in landscape)
            item {
                Card(
                    onClick = onNavigateToCreator,
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = StudioWalnutSurface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, StageAmber.copy(alpha = 0.35f), MaterialTheme.shapes.large)
                        .testTag("open_creator_banner")
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_song_creator_art),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alpha = 0.32f,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            StudioWalnutSurface.copy(alpha = 0.95f),
                                            StudioWalnutSurface.copy(alpha = 0.6f)
                                        )
                                    )
                                )
                        )
                        if (isCompactLandscape) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = StageAmber,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "AUTOMATIC TUTORIAL BUILDER",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StageAmber
                                        )
                                    }
                                    Text(
                                        text = "Play Any Favorite Song Online",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Generate labeled sheet music, falling keys, and fingerings instantly.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Button(
                                    onClick = onNavigateToCreator,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("create_song_cta_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Create Tutorial")
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.padding(20.dp),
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
                                        text = "AUTOMATIC TUTORIAL BUILDER",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StageAmber
                                    )
                                }
                                Text(
                                    text = "Play Any Favorite Song Online",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Search a song title or artist to generate labeled sheet music, falling keys, and fingerings instantly.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Button(
                                    onClick = onNavigateToCreator,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("create_song_cta_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Search & Create Tutorial")
                                }
                            }
                        }
                    }
                }
            }

            // Library search bar (title, composer, or difficulty)
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Search by title, composer, or difficulty...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search song library",
                            tint = StageAmber
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("library_search_clear")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = "Clear library search",
                                    tint = FeltGray
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StageAmber,
                        unfocusedBorderColor = StudioBorderSubtle,
                        focusedContainerColor = StudioWalnutSurface,
                        unfocusedContainerColor = StudioWalnutSurface
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("library_search_input")
                )
            }

            // Difficulty filter row
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedFilter == null,
                        onClick = { selectedFilterWire = null },
                        label = { Text("All Songs") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("filter_all")
                    )
                    TutorialDifficulty.entries.forEach { diff ->
                        FilterChip(
                            selected = selectedFilter == diff,
                            onClick = {
                                selectedFilterWire = if (selectedFilter == diff) null else diff.wireValue
                            },
                            label = { Text(diff.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("filter_${diff.name.lowercase()}")
                        )
                    }
                }
            }

            when (tutorialsState) {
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
                                text = tutorialsState.message,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    val filtered = filterSongTutorials(
                        tutorials = tutorialsState.data,
                        searchQuery = searchQuery,
                        difficultyFilter = selectedFilter
                    )
                    if (filtered.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = StudioWalnutSurface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, StudioBorderSubtle, MaterialTheme.shapes.medium)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = StageAmber,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = "No matching songs yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Try adjusting your search or difficulty filter, or create a custom tutorial from any song online.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (searchQuery.isNotBlank() || selectedFilter != null) {
                                        OutlinedButton(
                                            onClick = {
                                                searchQuery = ""
                                                selectedFilterWire = null
                                            },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("library_clear_filters_button")
                                        ) {
                                            Text("Clear Filters")
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.id.ifBlank { it.title } }) { tutorial ->
                            TutorialSongCard(
                                tutorial = tutorial,
                                onPlayClick = { onOpenTutorial(tutorial) },
                                onDeleteClick = {
                                    if (tutorial.id.isNotBlank()) onDeleteTutorial(tutorial.id)
                                }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun TutorialSongCard(
    tutorial: SongTutorial,
    onPlayClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val isCustom = tutorial.sourceType == TutorialSource.CUSTOM_AI.wireValue
    val difficultyLabel = TutorialDifficulty.fromWire(tutorial.difficulty).label

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = StudioWalnutSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioBorderSubtle, MaterialTheme.shapes.medium)
            .clickable(onClick = onPlayClick)
            .testTag("tutorial_card_${tutorial.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(StudioWalnutElevated)
                        .border(1.dp, StudioBorderSubtle, RoundedCornerShape(14.dp))
                ) {
                    if (tutorial.artworkUrl.isNotBlank()) {
                        AsyncImage(
                            model = tutorial.artworkUrl,
                            contentDescription = tutorial.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = if (isCustom) Icons.Rounded.AutoAwesome else Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = StageAmber,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isCustom) "AI ARRANGED" else "STUDIO CLASSIC",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isCustom) StageAmber else FeltGray
                        )
                        Text("•", style = MaterialTheme.typography.labelSmall, color = FeltGray)
                        Text(
                            text = difficultyLabel.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = tutorial.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = tutorial.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isCustom) {
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete tutorial",
                            tint = FeltGray
                        )
                    }
                }
            }

            if (tutorial.arrangementSummary.isNotBlank()) {
                Text(
                    text = tutorial.arrangementSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetaTag(text = tutorial.keySignature)
                    MetaTag(text = "${tutorial.bpm} BPM")
                    MetaTag(text = "${tutorial.totalNotesCount()} notes")
                }

                Button(
                    onClick = onPlayClick,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = StudioStageCharcoal
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("play_tutorial_button_${tutorial.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Play")
                }
            }

            if (tutorial.practiceCount > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = null,
                                tint = NoteEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Best accuracy: ${tutorial.bestAccuracy}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = NoteEmerald
                            )
                        }
                        Text(
                            text = "${tutorial.practiceCount} runs",
                            style = MaterialTheme.typography.labelSmall,
                            color = FeltGray
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (tutorial.bestAccuracy / 100f).coerceIn(0f, 1f) },
                        color = NoteEmerald,
                        trackColor = StudioWalnutElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }
            }
        }
    }
}

@Composable
private fun MetaTag(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(StudioWalnutElevated)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}
