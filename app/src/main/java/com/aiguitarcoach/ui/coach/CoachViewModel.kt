package com.aiguitarcoach.ui.coach

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aiguitarcoach.data.AppSettings
import com.aiguitarcoach.data.ChatMessage
import com.aiguitarcoach.data.ChatRole
import com.aiguitarcoach.data.Exercise
import com.aiguitarcoach.data.ModelRuntimeState
import com.aiguitarcoach.data.PracticeSessionRecord
import com.aiguitarcoach.di.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CoachUiState(
    val messages: List<ChatMessage> = emptyList(),
    val inputText: String = "",
    val isStreaming: Boolean = false,
    val modelState: ModelRuntimeState = ModelRuntimeState.BASIS_MODE,
    val modelName: String? = null,
    val recommendedExercise: Exercise? = null,
    val lastSession: PracticeSessionRecord? = null,
    val attachedSession: PracticeSessionRecord? = null
)

class CoachViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(CoachUiState())
    val uiState: StateFlow<CoachUiState> = _uiState.asStateFlow()

    private var streamJob: Job? = null

    init {
        viewModelScope.launch {
            container.llmEngine.runtimeState.collect { st ->
                _uiState.update { it.copy(modelState = st) }
            }
        }
        viewModelScope.launch {
            container.settingsRepository.settingsFlow.collect { s ->
                _uiState.update { it.copy(modelName = s.modelName) }
            }
        }
        refreshContext()
        viewModelScope.launch {
            container.pendingSessionForCoach.collect { pending ->
                if (pending != null) {
                    val consumed = container.consumePendingSession()
                    if (consumed != null) {
                        _uiState.update { it.copy(attachedSession = consumed, lastSession = consumed) }
                        val settings = container.settingsRepository.settingsFlow.first()
                        sendPromptInternal(
                            prompt = "Analysér mit seneste øvepas og giv mig 3 konkrete fokuspunkter til næste runde.",
                            sessionContext = consumed,
                            settings = settings
                        )
                    }
                }
            }
        }
    }

    fun refreshContext() {
        viewModelScope.launch(Dispatchers.IO) {
            val msgs = container.database.getChatMessages()
            val rec = container.exerciseRepository.getRecommendedExercise()
            val latest = container.database.getRecentSessions(1).firstOrNull()
            _uiState.update {
                it.copy(
                    messages = msgs,
                    recommendedExercise = rec,
                    lastSession = latest
                )
            }
        }
    }

    fun onInputChange(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun toggleAttachLatestSession() {
        _uiState.update { state ->
            if (state.attachedSession != null) {
                state.copy(attachedSession = null)
            } else {
                state.copy(attachedSession = state.lastSession)
            }
        }
    }

    fun clearAttachedSession() {
        _uiState.update { it.copy(attachedSession = null) }
    }

    fun sendCurrentInput(settings: AppSettings) {
        val text = _uiState.value.inputText.trim()
        if (text.isEmpty() || _uiState.value.isStreaming) return
        val attached = _uiState.value.attachedSession
        _uiState.update { it.copy(inputText = "", attachedSession = null) }
        sendPromptInternal(text, attached ?: _uiState.value.lastSession, settings)
    }

    fun sendQuickChip(prompt: String, settings: AppSettings) {
        if (_uiState.value.isStreaming) return
        val attach = if (prompt.lowercase().contains("analys") || prompt.lowercase().contains("øvepas")) {
            _uiState.value.lastSession
        } else {
            _uiState.value.attachedSession
        }
        _uiState.update { it.copy(attachedSession = null) }
        sendPromptInternal(prompt, attach, settings)
    }

    fun stopStreaming() {
        container.llmEngine.cancelGeneration()
        streamJob?.cancel()
        streamJob = null
        _uiState.update { state ->
            val fixed = state.messages.map {
                if (it.isStreaming) it.copy(isStreaming = false) else it
            }
            state.copy(isStreaming = false, messages = fixed)
        }
    }

    fun clearChat() {
        viewModelScope.launch(Dispatchers.IO) {
            container.database.clearChatHistory()
            _uiState.update { it.copy(messages = emptyList()) }
        }
    }

    private fun sendPromptInternal(
        prompt: String,
        sessionContext: PracticeSessionRecord?,
        settings: AppSettings
    ) {
        val now = System.currentTimeMillis()
        val userMsg = ChatMessage(role = ChatRole.USER, content = prompt, timestampMs = now)
        val assistantPlaceholder = ChatMessage(
            id = -now,
            role = ChatRole.ASSISTANT,
            content = "",
            timestampMs = now + 1,
            isStreaming = true
        )
        _uiState.update {
            it.copy(
                messages = it.messages + userMsg + assistantPlaceholder,
                isStreaming = true
            )
        }

        streamJob = viewModelScope.launch {
            withContext(Dispatchers.IO) {
                container.database.insertChatMessage(userMsg)
            }
            val recent = withContext(Dispatchers.IO) {
                container.database.getRecentSessions(4)
            }
            val acc = StringBuilder()
            val startMs = System.currentTimeMillis()
            try {
                container.llmEngine.streamReply(
                    userMessage = prompt,
                    latestSession = sessionContext,
                    recentSessions = recent,
                    settings = settings
                ).collect { chunk ->
                    acc.append(chunk)
                    val snapshot = acc.toString()
                    _uiState.update { state ->
                        val updated = state.messages.dropLast(1) + state.messages.last().copy(
                            content = snapshot,
                            isStreaming = true
                        )
                        state.copy(messages = updated)
                    }
                }
            } finally {
                val elapsedSec = ((System.currentTimeMillis() - startMs) / 1000.0).coerceAtLeast(0.1)
                val runtimeStats = container.llmEngine.stats.value
                val debugInfo = if (runtimeStats.loaded) {
                    "%.1f tok/s · %.1fs · %d tråde".format(runtimeStats.tokensPerSec, elapsedSec, runtimeStats.threads)
                } else {
                    "Basis-mode · %.1fs".format(elapsedSec)
                }
                val finalText = acc.toString().ifBlank { "(Svar stoppet)" }
                val finalMsg = ChatMessage(
                    role = ChatRole.ASSISTANT,
                    content = finalText,
                    timestampMs = System.currentTimeMillis(),
                    debugInfo = debugInfo,
                    isStreaming = false
                )
                withContext(Dispatchers.IO) {
                    container.database.insertChatMessage(finalMsg)
                }
                _uiState.update { state ->
                    val updated = if (state.messages.isNotEmpty() && state.messages.last().role == ChatRole.ASSISTANT) {
                        state.messages.dropLast(1) + finalMsg
                    } else {
                        state.messages + finalMsg
                    }
                    state.copy(messages = updated, isStreaming = false)
                }
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    CoachViewModel(container) as T
            }
    }
}
