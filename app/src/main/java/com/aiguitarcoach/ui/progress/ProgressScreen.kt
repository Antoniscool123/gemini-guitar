package com.aiguitarcoach.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aiguitarcoach.R
import com.aiguitarcoach.ui.components.HairlineCard
import com.aiguitarcoach.ui.components.PillSectionLabel
import com.aiguitarcoach.ui.components.ProgressChartCanvas
import com.aiguitarcoach.ui.components.SuggestionChipPill
import com.aiguitarcoach.ui.theme.GuitarShapes
import com.aiguitarcoach.ui.theme.GuitarTheme
import com.aiguitarcoach.ui.theme.tabularStyle

@Composable
fun ProgressScreen(
    viewModel: ProgressViewModel,
    onOpenSettings: () -> Unit,
    onOpenExercise: (exerciseId: String, loopWeakest: Boolean) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    var showImportSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refresh()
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
                text = stringResource(R.string.progress_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = {
                viewModel.clearImportStatus()
                showImportSheet = true
            }) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.cd_import),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.cd_settings),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile("Min. denne uge", "${state.stats.weeklyMinutes}", Modifier.weight(1f))
                    StatTile("Streak", "${state.stats.streakDays} d", Modifier.weight(1f))
                    StatTile("Øvepas", "${state.stats.totalSessions}", Modifier.weight(1f))
                }
            }

            item {
                Column {
                    PillSectionLabel("BPM-UDVIKLING")
                    if (state.exercises.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.exercises.forEach { ex ->
                                if (ex.id == state.selectedExerciseId) {
                                    Surface(
                                        onClick = { viewModel.selectExercise(ex.id) },
                                        shape = GuitarShapes.Pill,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = ex.title,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    SuggestionChipPill(
                                        text = ex.title,
                                        onClick = { viewModel.selectExercise(ex.id) }
                                    )
                                }
                            }
                        }
                    }

                    HairlineCard {
                        if (state.bpmHistory.size < 2) {
                            Text(
                                text = stringResource(R.string.progress_empty_chart),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            ProgressChartCanvas(points = state.bpmHistory)
                        }
                    }
                }
            }

            if (state.weakSpots.isNotEmpty()) {
                item { PillSectionLabel("SVAGE SKIFT") }
                items(state.weakSpots) { spot ->
                    HairlineCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = spot.transition,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${spot.exerciseTitle} · ramt som svag ${spot.count}×",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { onOpenExercise(spot.exerciseId, true) }) {
                                Icon(Icons.Rounded.Repeat, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Loop")
                            }
                        }
                    }
                }
            }

            if (state.recentSessions.isNotEmpty()) {
                item { PillSectionLabel("SENESTE PAS") }
                items(state.recentSessions, key = { it.id }) { session ->
                    HairlineCard(onClick = { onOpenExercise(session.exerciseId, false) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.exerciseTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${session.achievedBpm} BPM · ${session.accuracyPct}% · ${session.avgTimingMs} ms",
                                    style = tabularStyle(MaterialTheme.typography.bodySmall),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (session.isNewRecord) {
                                Text(
                                    text = "Rekord",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = GuitarTheme.colors.statusGood
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showImportSheet) {
        ImportTabSheet(
            errorText = state.importError,
            onDismiss = { showImportSheet = false },
            onImport = { title, raw ->
                viewModel.importTab(title, raw) {
                    showImportSheet = false
                }
            }
        )
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    HairlineCard(modifier = modifier, shape = GuitarShapes.MetricTile) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = value,
                style = tabularStyle(MaterialTheme.typography.headlineSmall),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
