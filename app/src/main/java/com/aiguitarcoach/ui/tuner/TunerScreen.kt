package com.aiguitarcoach.ui.tuner

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.aiguitarcoach.R
import com.aiguitarcoach.data.AppSettings
import com.aiguitarcoach.data.TuningPreset
import com.aiguitarcoach.domain.PitchMath
import com.aiguitarcoach.ui.components.HairlineCard
import com.aiguitarcoach.ui.components.MicPermissionCard
import com.aiguitarcoach.ui.components.PitchGaugeCanvas
import com.aiguitarcoach.ui.components.SegmentedPillSwitch
import com.aiguitarcoach.ui.components.StatusPill
import com.aiguitarcoach.ui.components.SuggestionChipPill
import com.aiguitarcoach.ui.theme.GuitarShapes
import com.aiguitarcoach.ui.theme.GuitarTheme
import com.aiguitarcoach.ui.theme.tabularStyle

@Composable
fun TunerScreen(
    viewModel: TunerViewModel,
    settings: AppSettings,
    onOpenSettings: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val gColors = GuitarTheme.colors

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
        if (granted && state.activeTab == TunerTab.TUNER) {
            viewModel.startTunerAudio(settings)
        }
    }

    LaunchedEffect(hasMicPermission, state.activeTab, settings.referencePitchHz) {
        if (hasMicPermission && state.activeTab == TunerTab.TUNER) {
            viewModel.startTunerAudio(settings)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                viewModel.stopAllAudio()
            } else if (event == Lifecycle.Event.ON_RESUME && hasMicPermission && state.activeTab == TunerTab.TUNER) {
                viewModel.startTunerAudio(settings)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopAllAudio()
        }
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
                text = stringResource(R.string.tuner_title),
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

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = GuitarTheme.spacing.screenHorizontal)
                .padding(bottom = GuitarTheme.spacing.floatingNavContentPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SegmentedPillSwitch(
                options = listOf(
                    TunerTab.TUNER to stringResource(R.string.tuner_tab_tuner),
                    TunerTab.METRONOME to stringResource(R.string.tuner_tab_metronome)
                ),
                selected = state.activeTab,
                onSelect = viewModel::selectTab
            )

            if (state.activeTab == TunerTab.TUNER) {
                if (!hasMicPermission) {
                    MicPermissionCard(
                        onRequestPermission = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                    )
                }

                // Tuning preset chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    TuningPreset.entries.forEach { preset ->
                        if (preset == state.tuning) {
                            Surface(
                                onClick = { viewModel.selectTuning(preset) },
                                shape = GuitarShapes.Pill,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = preset.displayName,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        } else {
                            SuggestionChipPill(
                                text = preset.displayName,
                                onClick = { viewModel.selectTuning(preset) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Huge calm note readout
                val noteColor = when {
                    !state.hasSignal -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                    state.inTune -> gColors.statusGood
                    else -> MaterialTheme.colorScheme.onSurface
                }

                Text(
                    text = state.detectedNote,
                    style = tabularStyle(MaterialTheme.typography.displayLarge),
                    color = noteColor
                )

                Text(
                    text = if (state.hasSignal) {
                        "${"%.1f".format(state.detectedFreqHz)} Hz · ${PitchMath.formatSignedCents(state.centsOffset)} cents"
                    } else {
                        "A4 = ${settings.referencePitchHz.toInt()} Hz"
                    },
                    style = tabularStyle(MaterialTheme.typography.bodyMedium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                PitchGaugeCanvas(
                    centsOffset = state.centsOffset,
                    hasSignal = state.hasSignal
                )

                val guidanceLabel = when {
                    !state.hasSignal -> stringResource(R.string.tuner_listening)
                    state.inTune -> stringResource(R.string.tuner_in_tune)
                    state.centsOffset > 0f -> stringResource(R.string.tuner_tune_down)
                    else -> stringResource(R.string.tuner_tune_up)
                }
                val guidanceColor = when {
                    !state.hasSignal -> MaterialTheme.colorScheme.onSurfaceVariant
                    state.inTune -> gColors.statusGood
                    kotlin.math.abs(state.centsOffset) <= 15f -> gColors.statusWarn
                    else -> gColors.statusMiss
                }
                StatusPill(label = guidanceLabel, dotColor = guidanceColor)

                // String selector circles
                HairlineCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            state.tuning.stringLabels.forEachIndexed { idx, label ->
                                val selected = state.selectedStringIndex == idx
                                Surface(
                                    onClick = { viewModel.selectString(if (selected) null else idx) },
                                    modifier = Modifier.size(44.dp),
                                    shape = CircleShape,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = if (state.selectedStringIndex == null) "Auto-strengvalg" else "Manuel låst streng (tryk igen for auto)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                MetronomeContent(
                    state = state,
                    onAdjustBpm = viewModel::adjustBpm,
                    onSetBpm = viewModel::setBpm,
                    onSetBeatsPerBar = viewModel::setBeatsPerBar,
                    onSetSubdivision = viewModel::setSubdivision,
                    onToggleSound = viewModel::toggleSound,
                    onToggleHaptics = viewModel::toggleHaptics,
                    onTapTempo = viewModel::onTapTempo,
                    onTogglePlay = {
                        viewModel.toggleMetronome {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                )
            }
        }
    }
}
