package com.aiguitarcoach.ui.coach

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aiguitarcoach.R
import com.aiguitarcoach.data.AppSettings
import com.aiguitarcoach.data.ChatMessage
import com.aiguitarcoach.data.ChatRole
import com.aiguitarcoach.data.ModelRuntimeState
import com.aiguitarcoach.ui.components.AiGlowCard
import com.aiguitarcoach.ui.components.AiSparkDefaults
import com.aiguitarcoach.ui.components.AiSparkIcon
import com.aiguitarcoach.ui.components.MarkdownText
import com.aiguitarcoach.ui.components.StatusPill
import com.aiguitarcoach.ui.components.SuggestionChipPill
import com.aiguitarcoach.ui.navigation.rememberIsKeyboardOpen
import com.aiguitarcoach.ui.theme.GuitarShapes
import com.aiguitarcoach.ui.theme.GuitarTheme
import com.aiguitarcoach.ui.theme.tabularStyle

@Composable
fun CoachScreen(
    viewModel: CoachViewModel,
    settings: AppSettings,
    onOpenSettings: () -> Unit,
    onStartRecommended: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val isKeyboardOpen = rememberIsKeyboardOpen()
    val gColors = GuitarTheme.colors

    LaunchedEffect(Unit) {
        viewModel.refreshContext()
    }

    LaunchedEffect(state.messages.size, state.messages.lastOrNull()?.content?.length) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.size)
        }
    }

    val (statusLabel, statusDot) = when (state.modelState) {
        ModelRuntimeState.READY -> stringResource(R.string.coach_status_offline) to gColors.statusGood
        ModelRuntimeState.LOADING -> stringResource(R.string.coach_status_loading) to gColors.statusWarn
        ModelRuntimeState.ERROR -> "Model-fejl" to gColors.statusMiss
        ModelRuntimeState.BASIS_MODE -> stringResource(R.string.coach_status_basis) to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        // Minimal 56dp Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(GuitarTheme.spacing.topBarHeight)
                .padding(horizontal = GuitarTheme.spacing.screenHorizontal),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AiSparkIcon(
                size = AiSparkDefaults.InlineSize,
                isGlowing = state.isStreaming
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.coach_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            StatusPill(
                label = statusLabel,
                dotColor = statusDot,
                onClick = onOpenSettings
            )
            if (state.messages.isNotEmpty()) {
                IconButton(onClick = { viewModel.clearChat() }) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Ryd chat",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.cd_settings),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Scrollable Welcome + Messages
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                start = GuitarTheme.spacing.screenHorizontal,
                end = GuitarTheme.spacing.screenHorizontal,
                top = GuitarTheme.spacing.sm,
                bottom = GuitarTheme.spacing.md
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "welcome_hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (state.messages.isEmpty()) 28.dp else 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (state.messages.isEmpty()) {
                        AiSparkIcon(
                            size = AiSparkDefaults.HeroSize,
                            isGlowing = state.isStreaming
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.coach_welcome_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.coach_welcome_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(22.dp))
                    }

                    state.recommendedExercise?.let { exercise ->
                        AiGlowCard {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    AiSparkIcon(size = 14.dp)
                                    Text(
                                        text = stringResource(R.string.coach_recommended_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = gColors.accentBlue
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = exercise.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${exercise.startBpm} → ${exercise.targetBpm} BPM · ${exercise.tuning}",
                                    style = tabularStyle(MaterialTheme.typography.bodyMedium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = { onStartRecommended(exercise.id) },
                                        shape = GuitarShapes.Pill,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Start øvelse",
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    state.lastSession?.let { last ->
                                        Text(
                                            text = "Seneste: ${last.accuracyPct}%",
                                            style = tabularStyle(MaterialTheme.typography.labelMedium),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (state.messages.isEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SuggestionChipPill(
                                text = "Analysér seneste pas",
                                onClick = {
                                    viewModel.sendQuickChip(
                                        "Analysér mit seneste øvepas ud fra måledata og giv mig 3 skarpe tips.",
                                        settings
                                    )
                                }
                            )
                            SuggestionChipPill(
                                text = "10 min opvarmning",
                                onClick = {
                                    viewModel.sendQuickChip(
                                        "Lav en kort 10-minutters opvarmning med fokus på timing og let hånd.",
                                        settings
                                    )
                                }
                            )
                            SuggestionChipPill(
                                text = "Power chords uden buzz",
                                onClick = {
                                    viewModel.sendQuickChip(
                                        "Hvordan undgår jeg buzz og løse strenge på power chords?",
                                        settings
                                    )
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.coach_privacy_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(state.messages, key = { "${it.role}_${it.id}_${it.timestampMs}" }) { msg ->
                ChatMessageRow(message = msg, showDebugStats = settings.showDebugStats)
            }
        }

        // Attached session chip preview
        AnimatedVisibility(visible = state.attachedSession != null) {
            state.attachedSession?.let { sess ->
                Surface(
                    modifier = Modifier
                        .padding(horizontal = GuitarTheme.spacing.screenHorizontal)
                        .padding(bottom = 8.dp),
                    shape = GuitarShapes.Pill,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Vedhæftet: ${sess.exerciseTitle} · ${sess.accuracyPct}% · ${sess.achievedBpm} BPM",
                            style = tabularStyle(MaterialTheme.typography.labelMedium),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = { viewModel.clearAttachedSession() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Fjern",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Gemini-style Pill Composer
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = GuitarTheme.spacing.screenHorizontal)
                .then(
                    if (isKeyboardOpen) {
                        Modifier.padding(bottom = 12.dp)
                    } else {
                        Modifier
                            .navigationBarsPadding()
                            .padding(bottom = GuitarTheme.spacing.floatingNavContentPadding)
                    }
                ),
            shape = GuitarShapes.Composer,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { viewModel.toggleAttachLatestSession() },
                    enabled = state.lastSession != null
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = stringResource(R.string.cd_attach_session),
                        tint = if (state.attachedSession != null) {
                            gColors.accentBlue
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (state.inputText.isEmpty()) {
                        Text(
                            text = stringResource(R.string.coach_composer_hint),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = state.inputText,
                        onValueChange = viewModel::onInputChange,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(gColors.accentBlue),
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = { viewModel.sendCurrentInput(settings) }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                if (state.isStreaming) {
                    Surface(
                        onClick = { viewModel.stopStreaming() },
                        modifier = Modifier.size(40.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = stringResource(R.string.cd_stop),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                } else {
                    val canSend = state.inputText.isNotBlank()
                    Surface(
                        onClick = { if (canSend) viewModel.sendCurrentInput(settings) },
                        modifier = Modifier.size(40.dp),
                        shape = CircleShape,
                        color = if (canSend) gColors.accentBlue else MaterialTheme.colorScheme.surfaceContainerHighest
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = stringResource(R.string.cd_send),
                                tint = if (canSend) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageRow(
    message: ChatMessage,
    showDebugStats: Boolean
) {
    val gColors = GuitarTheme.colors
    if (message.role == ChatRole.USER) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterEnd
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 292.dp),
                shape = GuitarShapes.UserBubble,
                color = gColors.userBubble
            ) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = gColors.userBubbleText,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            AiSparkIcon(
                size = AiSparkDefaults.ChatSize,
                isGlowing = message.isStreaming,
                modifier = Modifier.padding(top = 2.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                if (message.content.isBlank() && message.isStreaming) {
                    Text(
                        text = "Tænker…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    MarkdownText(markdown = message.content)
                }
                if (showDebugStats && !message.debugInfo.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = message.debugInfo,
                        style = tabularStyle(MaterialTheme.typography.labelSmall),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
