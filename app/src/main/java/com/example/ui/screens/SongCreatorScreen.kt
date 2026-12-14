package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.OnlineSongCandidate
import com.example.data.model.SongTutorial
import com.example.data.model.TutorialDifficulty
import com.example.ui.theme.FeltGray
import com.example.ui.theme.StageAmber
import com.example.ui.theme.StudioBorderSubtle
import com.example.ui.theme.StudioStageCharcoal
import com.example.ui.theme.StudioWalnutElevated
import com.example.ui.theme.StudioWalnutSurface
import com.example.ui.viewmodel.CatalogSearchState
import com.example.ui.viewmodel.GenerationUiState

private val SAMPLE_SONG_IDEAS = listOf(
    "River Flows in You",
    "Someone Like You",
    "Golden Hour",
    "Imagine John Lennon",
    "Mia and Sebastian's Theme"
)

@Composable
fun SongCreatorScreen(
    searchQuery: String,
    selectedDifficulty: TutorialDifficulty,
    searchState: CatalogSearchState,
    generationState: GenerationUiState,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: (String?) -> Unit,
    onSelectDifficulty: (TutorialDifficulty) -> Unit,
    onGenerateFromCandidate: (OnlineSongCandidate) -> Unit,
    onGenerateDirect: (String) -> Unit,
    onTutorialReady: (SongTutorial) -> Unit,
    onResetGeneration: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(generationState) {
        if (generationState is GenerationUiState.Success) {
            val created = generationState.tutorial
            onResetGeneration()
            onTutorialReady(created)
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(if (isCompactLandscape) 10.dp else 16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "ONLINE SONG TO TUTORIAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = StageAmber
                    )
                    Text(
                        text = "Find Any Song & Learn It",
                        style = if (isCompactLandscape) {
                            MaterialTheme.typography.headlineMedium
                        } else {
                            MaterialTheme.typography.headlineLarge
                        },
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Search online tracks by song name or artist, pick your comfort level, and let IvoryCue build a labeled piano tutorial.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Search input + button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onQueryChange,
                        placeholder = { Text("Search song title or artist...") },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = StageAmber
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = "Clear search",
                                        tint = FeltGray
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSearchSubmit(null) }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = StageAmber,
                            unfocusedBorderColor = StudioBorderSubtle,
                            focusedContainerColor = StudioWalnutSurface,
                            unfocusedContainerColor = StudioWalnutSurface
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("song_search_input")
                    )

                    Button(
                        onClick = { onSearchSubmit(null) },
                        enabled = searchQuery.isNotBlank() && searchState !is CatalogSearchState.Searching,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StageAmber,
                            contentColor = StudioStageCharcoal
                        ),
                        modifier = Modifier
                            .height(56.dp)
                            .testTag("song_search_button")
                    ) {
                        Text("Search")
                    }
                }
            }

            // Arrangement difficulty selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ARRANGEMENT LEVEL",
                        style = MaterialTheme.typography.labelSmall,
                        color = FeltGray
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TutorialDifficulty.entries.forEach { diff ->
                            FilterChip(
                                selected = selectedDifficulty == diff,
                                onClick = { onSelectDifficulty(diff) },
                                label = { Text(diff.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("creator_diff_${diff.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Active AI Generation progress or error banner
            when (generationState) {
                is GenerationUiState.Generating -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = StudioWalnutSurface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, StageAmber, MaterialTheme.shapes.medium)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(
                                        color = StageAmber,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Creating Tutorial: ${generationState.songTitle}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = generationState.stageText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = StageAmber
                                        )
                                    }
                                }
                                LinearProgressIndicator(
                                    color = StageAmber,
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
                is GenerationUiState.Error -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = generationState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                OutlinedButton(
                                    onClick = onResetGeneration,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }
                }
                else -> Unit
            }

            // Search state content
            when (searchState) {
                is CatalogSearchState.Idle -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = StudioWalnutSurface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, StudioBorderSubtle, MaterialTheme.shapes.large)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_song_creator_art),
                                    contentDescription = "Piano notes artwork",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(if (isCompactLandscape) 92.dp else 150.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                Text(
                                    text = "Popular Songs Learners Create",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SAMPLE_SONG_IDEAS.forEach { idea ->
                                        AssistChip(
                                            onClick = { onSearchSubmit(idea) },
                                            label = { Text(idea) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.MusicNote,
                                                    contentDescription = null,
                                                    tint = StageAmber,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            colors = AssistChipDefaults.assistChipColors(
                                                containerColor = StudioWalnutElevated
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                is CatalogSearchState.Searching -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = StageAmber, modifier = Modifier.size(24.dp))
                                Text(
                                    text = "Searching online song catalog...",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                is CatalogSearchState.Error -> {
                    item {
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
                                Text(
                                    text = searchState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                if (searchQuery.isNotBlank()) {
                                    Button(
                                        onClick = { onGenerateDirect(searchQuery) },
                                        enabled = generationState !is GenerationUiState.Generating,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StageAmber,
                                            contentColor = StudioStageCharcoal
                                        ),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Generate directly for \"$searchQuery\"")
                                    }
                                }
                            }
                        }
                    }
                }
                is CatalogSearchState.Results -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = StudioWalnutElevated),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, StageAmber.copy(alpha = 0.35f), MaterialTheme.shapes.medium)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Custom arrangement",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StageAmber
                                    )
                                    Text(
                                        text = "Generate directly for \"${searchState.query}\"",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = { onGenerateDirect(searchState.query) },
                                    enabled = generationState !is GenerationUiState.Generating,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = StageAmber,
                                        contentColor = StudioStageCharcoal
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("generate_direct_button")
                                ) {
                                    Text("Create")
                                }
                            }
                        }
                    }

                    if (searchState.items.isEmpty()) {
                        item {
                            Text(
                                text = "No catalog matches found, but you can tap Create above to arrange \"${searchState.query}\".",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(searchState.items, key = { it.trackId }) { candidate ->
                            OnlineSongCandidateCard(
                                candidate = candidate,
                                isBusy = generationState is GenerationUiState.Generating,
                                onGenerateClick = { onGenerateFromCandidate(candidate) }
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
private fun OnlineSongCandidateCard(
    candidate: OnlineSongCandidate,
    isBusy: Boolean,
    onGenerateClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = StudioWalnutSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioBorderSubtle, MaterialTheme.shapes.medium)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioWalnutElevated)
            ) {
                if (candidate.artworkUrl.isNotBlank()) {
                    AsyncImage(
                        model = candidate.artworkUrl,
                        contentDescription = candidate.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = StageAmber
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = candidate.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = candidate.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = candidate.genre,
                    style = MaterialTheme.typography.labelSmall,
                    color = FeltGray
                )
            }

            Button(
                onClick = onGenerateClick,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("make_tutorial_${candidate.trackId}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Tutorial")
            }
        }
    }
}
