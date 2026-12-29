package com.aiguitarcoach.ui.practice

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.aiguitarcoach.R
import com.aiguitarcoach.data.AppSettings
import com.aiguitarcoach.data.PracticeSessionRecord
import com.aiguitarcoach.ui.components.AiSparkIcon
import com.aiguitarcoach.ui.components.FretboardCanvas
import com.aiguitarcoach.ui.components.HairlineCard
import com.aiguitarcoach.ui.components.MicPermissionCard
import com.aiguitarcoach.ui.components.StatusPill
import com.aiguitarcoach.ui.components.TabStripCanvas
import com.aiguitarcoach.ui.theme.GuitarShapes
import com.aiguitarcoach.ui.theme.GuitarTheme
import com.aiguitarcoach.ui.theme.tabularStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeScreen(
    viewModel: PracticeViewModel,
    settings: AppSettings,
    onOpenTuner: () -> Unit,
    onOpenSettings: () -> Unit,
    onAskCoachWithSession: (PracticeSessionRecord) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
    }

    LaunchedEffect(settings) {
        viewModel.updateSettingsSnapshot(settings)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                viewModel.releaseAudio()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.releaseAudio()
        }
    }

    val exercise = state.activeExercise
    if (!state.isActiveSession || exercise == null) {
        PracticeLibraryContent(
            exercises = state.allExercises,
            records = state.records,
            selectedCategory = state.selectedCategory,
            onSelectCategory = viewModel::selectCategory,
            onOpenExercise = { ex -> viewModel.openExercise(ex, settings) },
            onOpenSettings = onOpenSettings
        )
        return
    }
    val gColors = GuitarTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Focused Fullscreen Practice Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(GuitarTheme.spacing.topBarHeight)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { viewModel.exitExercise(saveIfPlayed = true) }) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.practice_exit),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = exercise.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${state.currentBpm} / ${state.targetBpm} BPM · ${exercise.tuning}",
                    style = tabularStyle(MaterialTheme.typography.labelSmall),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(
                label = "${state.accuracyPct}%",
                dotColor = when {
                    state.accuracyPct >= 85 -> gColors.statusGood
                    state.accuracyPct >= 65 -> gColors.statusWarn
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Spacer(modifier = Modifier.width(6.dp))
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = GuitarTheme.spacing.screenHorizontal),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!hasMicPermission) {
                MicPermissionCard(onRequestPermission = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) })
            }

            state.autoBpmBanner?.let { banner ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = GuitarShapes.Pill,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = banner,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        style = tabularStyle(MaterialTheme.typography.labelMedium),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            TabStripCanvas(
                notes = exercise.notes,
                judgements = state.judgements,
                currentBeat = state.currentBeat,
                beatsPerMeasure = exercise.beatsPerMeasure,
                loopStartBeat = state.loopStartBeat,
                loopEndBeat = state.loopEndBeat
            )

            FretboardCanvas(
                activeNote = state.activeNote,
                nextNote = state.nextNote
            )

            // Subtle mic input meter & live feedback hint
            HairlineCard(shape = GuitarShapes.MetricTile) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = state.statusHint,
                            style = tabularStyle(MaterialTheme.typography.bodyMedium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = if (hasMicPermission) "Mic live" else "Uden mic",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasMicPermission) gColors.statusGood else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { state.micLevel },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp),
                        color = gColors.accentBlue,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                }
            }
        }

        // Bottom Control Dock (no FloatingNavBar during focused practice)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = GuitarTheme.spacing.screenHorizontal, vertical = 14.dp),
            shape = GuitarShapes.Pill,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // BPM stepper
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { viewModel.adjustBpm(-5) }) {
                        Icon(Icons.Rounded.Remove, contentDescription = "-5 BPM")
                    }
                    Text(
                        text = "${state.currentBpm}",
                        style = tabularStyle(MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = { viewModel.adjustBpm(5) }) {
                        Icon(Icons.Rounded.Add, contentDescription = "+5 BPM")
                    }
                }

                // Play / Pause pill
                Surface(
                    onClick = { viewModel.togglePlayPause(hasMicPermission) },
                    modifier = Modifier.size(56.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                // Loop + Tuner shortcuts
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { viewModel.toggleLoopMeasure() }) {
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = stringResource(R.string.cd_loop),
                            tint = if (state.loopEnabled) gColors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        viewModel.releaseAudio()
                        onOpenTuner()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = stringResource(R.string.cd_tuner_shortcut),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    // Session Summary Modal Sheet
    state.completedRecord?.let { rec ->
        ModalBottomSheet(
            onDismissRequest = { viewModel.dismissSummary() },
            shape = GuitarShapes.BottomSheet,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.practice_completed),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (rec.isNewRecord) {
                        StatusPill(
                            label = stringResource(R.string.practice_new_record),
                            dotColor = gColors.statusGood
                        )
                    }
                }
                Text(
                    text = rec.exerciseTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryMetricTile("BPM", "${rec.achievedBpm}", Modifier.weight(1f))
                    SummaryMetricTile("Træf", "${rec.accuracyPct}%", Modifier.weight(1f))
                    SummaryMetricTile("Timing", "${rec.avgTimingMs} ms", Modifier.weight(1f))
                }

                if (rec.weakTransitions.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Svageste skift",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        rec.weakTransitions.forEach { w ->
                            Text(
                                text = "• $w",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        viewModel.dismissSummary()
                        onAskCoachWithSession(rec)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = GuitarShapes.Pill
                ) {
                    AiSparkIcon(size = 18.dp, tint = MaterialTheme.colorScheme.onPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.practice_get_ai_coaching))
                }
                OutlinedButton(
                    onClick = { viewModel.restartExercise() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = GuitarShapes.Pill
                ) {
                    Text(stringResource(R.string.practice_again))
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = GuitarShapes.MetricTile,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = tabularStyle(MaterialTheme.typography.titleLarge),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
