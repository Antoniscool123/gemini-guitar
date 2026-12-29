package com.aiguitarcoach.ui.tuner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aiguitarcoach.R
import com.aiguitarcoach.ui.components.HairlineCard
import com.aiguitarcoach.ui.components.SuggestionChipPill
import com.aiguitarcoach.ui.theme.GuitarShapes
import com.aiguitarcoach.ui.theme.GuitarTheme
import com.aiguitarcoach.ui.theme.tabularStyle

@Composable
fun MetronomeContent(
    state: TunerUiState,
    onAdjustBpm: (Int) -> Unit,
    onSetBpm: (Int) -> Unit,
    onSetBeatsPerBar: (Int) -> Unit,
    onSetSubdivision: (Int) -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onTapTempo: () -> Unit,
    onTogglePlay: () -> Unit
) {
    val gColors = GuitarTheme.colors

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Spacer(modifier = Modifier.height(4.dp))

        // Large tabular BPM readout
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                IconButton(onClick = { onAdjustBpm(-1) }) {
                    Icon(Icons.Rounded.Remove, contentDescription = "-1 BPM")
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${state.bpm}",
                    style = tabularStyle(MaterialTheme.typography.displayLarge),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "BPM",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                IconButton(onClick = { onAdjustBpm(1) }) {
                    Icon(Icons.Rounded.Add, contentDescription = "+1 BPM")
                }
            }
        }

        // Beat indicator dots
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (i in 0 until state.beatsPerBar) {
                val active = state.isMetronomeRunning && state.activeBeatDot == i
                val dotColor = when {
                    active && i == 0 -> gColors.accentBlue
                    active -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.outlineVariant
                }
                Box(
                    modifier = Modifier
                        .size(if (i == 0) 16.dp else 13.dp)
                        .background(dotColor, CircleShape)
                )
            }
        }

        Slider(
            value = state.bpm.toFloat(),
            onValueChange = { onSetBpm(it.toInt()) },
            valueRange = 40f..240f,
            modifier = Modifier.fillMaxWidth()
        )

        // Start/Stop + Tap Tempo
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onTogglePlay,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = GuitarShapes.Pill
            ) {
                Icon(
                    imageVector = if (state.isMetronomeRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (state.isMetronomeRunning) "Stop" else "Start")
            }
            OutlinedButton(
                onClick = onTapTempo,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = GuitarShapes.Pill
            ) {
                Text(stringResource(R.string.metronome_tap_tempo))
            }
        }

        // Time signature & Subdivision chips
        HairlineCard {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Taktart",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3 to "3/4", 4 to "4/4", 6 to "6/8").forEach { (beats, label) ->
                        if (state.beatsPerBar == beats) {
                            Surface(
                                onClick = { onSetBeatsPerBar(beats) },
                                shape = GuitarShapes.Pill,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    label,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        } else {
                            SuggestionChipPill(label, onClick = { onSetBeatsPerBar(beats) })
                        }
                    }
                }

                Text(
                    text = "Underdeling",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1 to "1/4", 2 to "1/8", 3 to "Triol", 4 to "1/16").forEach { (sub, label) ->
                        if (state.subdivision == sub) {
                            Surface(
                                onClick = { onSetSubdivision(sub) },
                                shape = GuitarShapes.Pill,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    label,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        } else {
                            SuggestionChipPill(label, onClick = { onSetSubdivision(sub) })
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.metronome_sound), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = state.soundEnabled, onCheckedChange = { onToggleSound() })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.metronome_haptic), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = state.hapticEnabled, onCheckedChange = { onToggleHaptics() })
                }
            }
        }
    }
}
