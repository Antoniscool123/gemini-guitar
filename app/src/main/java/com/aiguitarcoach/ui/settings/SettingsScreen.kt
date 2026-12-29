package com.aiguitarcoach.ui.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aiguitarcoach.R
import com.aiguitarcoach.data.CoachLanguage
import com.aiguitarcoach.data.ModelRuntimeState
import com.aiguitarcoach.ui.components.HairlineCard
import com.aiguitarcoach.ui.components.PillSectionLabel
import com.aiguitarcoach.ui.components.SegmentedPillSwitch
import com.aiguitarcoach.ui.components.StatusPill
import com.aiguitarcoach.ui.theme.GuitarShapes
import com.aiguitarcoach.ui.theme.GuitarTheme
import com.aiguitarcoach.ui.theme.ThemeMode
import com.aiguitarcoach.ui.theme.tabularStyle

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val gColors = GuitarTheme.colors
    var urlInput by remember { mutableStateOf("") }
    var showAdvanced by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importModelUri(uri)
        }
    }

    val (pillLabel, pillColor) = when (state.modelState) {
        ModelRuntimeState.READY -> "Klar offline" to gColors.statusGood
        ModelRuntimeState.LOADING -> "Indlæser…" to gColors.statusWarn
        ModelRuntimeState.ERROR -> "Fejl" to gColors.statusMiss
        ModelRuntimeState.BASIS_MODE -> "Basis-mode" to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(GuitarTheme.spacing.topBarHeight)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                horizontal = GuitarTheme.spacing.screenHorizontal,
                vertical = 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            // Section 1: Local AI Model
            item {
                Column {
                    PillSectionLabel(stringResource(R.string.settings_section_model))
                    HairlineCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = state.settings.modelName ?: "Ingen .gguf valgt",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sizeMb = state.settings.modelSizeBytes / (1024L * 1024L)
                                    Text(
                                        text = if (sizeMb > 0) "$sizeMb MB · Lokal fil" else "Anbefalet: ${state.hardwareInfo.recommendedTierLabel}",
                                        style = tabularStyle(MaterialTheme.typography.bodySmall),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(label = pillLabel, dotColor = pillColor)
                            }

                            state.importProgressPct?.let { pct ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    LinearProgressIndicator(
                                        progress = { pct / 100f },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text(
                                        text = "Importerer… $pct%",
                                        style = tabularStyle(MaterialTheme.typography.labelSmall),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (state.downloadState.active || state.downloadState.paused) {
                                val ds = state.downloadState
                                val progress = if (ds.totalBytes > 0L) ds.bytesDownloaded.toFloat() / ds.totalBytes.toFloat() else 0f
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text(
                                        text = "${ds.fileName} · ${ds.bytesDownloaded / (1024 * 1024)} MB",
                                        style = tabularStyle(MaterialTheme.typography.labelSmall),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (ds.active) {
                                            OutlinedButton(onClick = { viewModel.pauseDownload(context) }, shape = GuitarShapes.Pill) {
                                                Text("Pause")
                                            }
                                        } else {
                                            Button(onClick = { viewModel.startModelDownload(context, ds.url) }, shape = GuitarShapes.Pill) {
                                                Text("Genoptag")
                                            }
                                        }
                                        TextButton(onClick = { viewModel.cancelDownload(context) }) {
                                            Text("Annuller")
                                        }
                                    }
                                }
                            }

                            state.modelError?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                            state.downloadState.error?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                            state.statusMessage?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = gColors.statusGood)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { filePicker.launch(arrayOf("*/*")) },
                                    modifier = Modifier.weight(1f),
                                    shape = GuitarShapes.Pill
                                ) {
                                    Icon(Icons.Rounded.FileUpload, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Importér", maxLines = 1)
                                }
                                if (state.settings.modelPath != null) {
                                    if (state.modelState == ModelRuntimeState.READY) {
                                        OutlinedButton(
                                            onClick = { viewModel.unloadModel() },
                                            modifier = Modifier.weight(1f),
                                            shape = GuitarShapes.Pill
                                        ) {
                                            Text("Aflast")
                                        }
                                    } else {
                                        Button(
                                            onClick = { viewModel.loadActiveModel() },
                                            modifier = Modifier.weight(1f),
                                            shape = GuitarShapes.Pill
                                        ) {
                                            Text("Indlæs")
                                        }
                                    }
                                }
                            }

                            if (state.settings.modelPath != null) {
                                TextButton(onClick = { viewModel.deleteActiveModel() }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Slet modelfil fra telefonen")
                                }
                            }

                            OutlinedTextField(
                                value = urlInput,
                                onValueChange = { urlInput = it },
                                label = { Text("Direkte .gguf-URL (valgfri)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedButton(
                                onClick = {
                                    if (urlInput.isNotBlank()) {
                                        viewModel.startModelDownload(context, urlInput)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = GuitarShapes.Pill
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Hent model")
                            }

                            val totalRamGb = state.hardwareInfo.totalRamBytes / (1024.0 * 1024.0 * 1024.0)
                            val freeStoreGb = state.hardwareInfo.freeStorageBytes / (1024.0 * 1024.0 * 1024.0)
                            Text(
                                text = "RAM: %.1f GB · Ledig lagerplads: %.1f GB".format(totalRamGb, freeStoreGb),
                                style = tabularStyle(MaterialTheme.typography.labelSmall),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Section 2: Coach & Language
            item {
                Column {
                    PillSectionLabel(stringResource(R.string.settings_section_coach))
                    HairlineCard {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            SegmentedPillSwitch(
                                options = listOf(
                                    CoachLanguage.DANISH to "Dansk",
                                    CoachLanguage.ENGLISH to "English"
                                ),
                                selected = state.settings.coachLanguage,
                                onSelect = viewModel::setLanguage
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Vis debug-statistik", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "Viser tok/s, svartid og tråde under AI-svar",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(checked = state.settings.showDebugStats, onCheckedChange = viewModel::setShowDebug)
                            }
                        }
                    }
                }
            }

            // Section 3: Audio & Mic
            item {
                Column {
                    PillSectionLabel(stringResource(R.string.settings_section_audio))
                    HairlineCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SliderRow("Noise gate", "${state.settings.noiseGateDb.toInt()} dB", state.settings.noiseGateDb, -70f..-20f, viewModel::setNoiseGate)
                            SliderRow("Følsomhed", "%.1f×".format(state.settings.inputSensitivity), state.settings.inputSensitivity, 0.5f..2.5f, viewModel::setSensitivity)
                            SliderRow("Latens-kalibrering", "${state.settings.latencyCalibrationMs} ms", state.settings.latencyCalibrationMs.toFloat(), -100f..100f) {
                                viewModel.setLatencyMs(it.toInt())
                            }
                            SliderRow("Reference A4", "${state.settings.referencePitchHz.toInt()} Hz", state.settings.referencePitchHz, 432f..446f) {
                                viewModel.setRefPitch(it)
                            }
                        }
                    }
                }
            }

            // Section 4: Appearance & Data
            item {
                Column {
                    PillSectionLabel(stringResource(R.string.settings_section_appearance))
                    HairlineCard {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            SegmentedPillSwitch(
                                options = listOf(
                                    ThemeMode.DARK to "Mørk",
                                    ThemeMode.LIGHT to "Lys",
                                    ThemeMode.SYSTEM to "System"
                                ),
                                selected = state.settings.themeMode,
                                onSelect = viewModel::setThemeMode
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Haptisk feedback", style = MaterialTheme.typography.bodyLarge)
                                Switch(checked = state.settings.hapticsEnabled, onCheckedChange = viewModel::setHaptics)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val json = viewModel.exportHistoryJson()
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_TEXT, json)
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, "Eksportér historik"))
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = GuitarShapes.Pill
                                ) {
                                    Text("Eksportér JSON")
                                }
                                TextButton(onClick = { showClearDialog = true }) {
                                    Text("Ryd data", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            // Section 5: Collapsible Advanced LLM
            item {
                Column {
                    HairlineCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showAdvanced = !showAdvanced },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_section_advanced),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Icon(
                                    imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            AnimatedVisibility(visible = showAdvanced) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    SliderRow(
                                        "CPU-tråde (0 = auto)",
                                        "${state.settings.cpuThreads}",
                                        state.settings.cpuThreads.toFloat(),
                                        0f..8f
                                    ) { viewModel.setCpuThreads(it.toInt()) }
                                    SegmentedPillSwitch(
                                        options = listOf(1024 to "1K", 2048 to "2K", 4096 to "4K"),
                                        selected = state.settings.contextLength,
                                        onSelect = viewModel::setContextLength
                                    )
                                    SliderRow(
                                        "Temperatur",
                                        "%.2f".format(state.settings.temperature),
                                        state.settings.temperature,
                                        0.1f..1.2f,
                                        viewModel::setTemperature
                                    )
                                    SliderRow(
                                        "Maks. tokens",
                                        "${state.settings.maxOutputTokens}",
                                        state.settings.maxOutputTokens.toFloat(),
                                        64f..512f
                                    ) { viewModel.setMaxTokens(it.toInt()) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Ryd historik og chat?") },
            text = { Text("Alle gemte øvepas og chatsamtaler slettes lokalt på telefonen.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearAllHistory()
                    showClearDialog = false
                }) {
                    Text("Ryd alt", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Annuller")
                }
            }
        )
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                valueText,
                style = tabularStyle(MaterialTheme.typography.labelLarge),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}
