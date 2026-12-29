package com.aiguitarcoach.ui.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aiguitarcoach.R
import com.aiguitarcoach.data.Exercise
import com.aiguitarcoach.ui.components.HairlineCard
import com.aiguitarcoach.ui.components.SuggestionChipPill
import com.aiguitarcoach.ui.theme.GuitarShapes
import com.aiguitarcoach.ui.theme.GuitarTheme
import com.aiguitarcoach.ui.theme.tabularStyle

@Composable
fun PracticeLibraryContent(
    exercises: List<Exercise>,
    records: Map<String, Pair<Int, Int>>,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    onOpenExercise: (Exercise) -> Unit,
    onOpenSettings: () -> Unit
) {
    val categories = listOf("Alle", "Speed Drills", "Single-Note", "Power Chords", "Rhythm", "Open Chords", "Egne")
    val filtered = if (selectedCategory == "Alle") {
        exercises
    } else {
        exercises.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(GuitarTheme.spacing.topBarHeight)
                .padding(horizontal = GuitarTheme.spacing.screenHorizontal),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Øvelser",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.cd_settings),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = GuitarTheme.spacing.screenHorizontal, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { cat ->
                val isSelected = cat == selectedCategory
                if (isSelected) {
                    Surface(
                        onClick = { onSelectCategory(cat) },
                        shape = GuitarShapes.Pill,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = cat,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    SuggestionChipPill(text = cat, onClick = { onSelectCategory(cat) })
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = GuitarTheme.spacing.screenHorizontal,
                end = GuitarTheme.spacing.screenHorizontal,
                top = 8.dp,
                bottom = GuitarTheme.spacing.floatingNavContentPadding
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(filtered, key = { it.id }) { exercise ->
                val rec = records[exercise.id]
                val bestBpm = rec?.first ?: 0
                HairlineCard(onClick = { onOpenExercise(exercise) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = exercise.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val diffLabel = when (exercise.difficulty) {
                                1 -> "Let"
                                2 -> "Mellem"
                                else -> "Svær"
                            }
                            Text(
                                text = "${exercise.category} · $diffLabel · ${exercise.tuning}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            val progressText = if (bestBpm > 0) {
                                "Rekord $bestBpm / ${exercise.targetBpm} BPM"
                            } else {
                                "Start ${exercise.startBpm} · Mål ${exercise.targetBpm} BPM"
                            }
                            Text(
                                text = progressText,
                                style = tabularStyle(MaterialTheme.typography.labelMedium),
                                color = GuitarTheme.colors.accentBlue
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Surface(
                            modifier = Modifier.size(44.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Start",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
