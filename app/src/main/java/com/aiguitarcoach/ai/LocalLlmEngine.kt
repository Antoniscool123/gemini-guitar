package com.aiguitarcoach.ai

import com.aiguitarcoach.data.AppSettings
import com.aiguitarcoach.data.CoachLanguage
import com.aiguitarcoach.data.LlmRuntimeStats
import com.aiguitarcoach.data.ModelRuntimeState
import com.aiguitarcoach.data.PracticeSessionRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

class LocalLlmEngine(
    private val modelManager: ModelManager
) {
    private val _runtimeState = MutableStateFlow(ModelRuntimeState.BASIS_MODE)
    val runtimeState: StateFlow<ModelRuntimeState> = _runtimeState.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _stats = MutableStateFlow(LlmRuntimeStats())
    val stats: StateFlow<LlmRuntimeStats> = _stats.asStateFlow()

    val isLoaded: Boolean
        get() = NativeLlamaBridge.isLibraryAvailable && NativeLlamaBridge.nativeIsLoaded()

    suspend fun loadModel(path: String, settings: AppSettings): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (!NativeLlamaBridge.isLibraryAvailable) {
                _runtimeState.value = ModelRuntimeState.ERROR
                val msg = "Det native llama.cpp-bibliotek blev ikke indlæst på denne enhed."
                _lastError.value = msg
                return@withContext Result.failure(IllegalStateException(msg))
            }
            if (!File(path).exists()) {
                _runtimeState.value = ModelRuntimeState.BASIS_MODE
                val msg = "Modelfilen findes ikke længere på telefonen."
                _lastError.value = msg
                return@withContext Result.failure(IllegalArgumentException(msg))
            }

            _runtimeState.value = ModelRuntimeState.LOADING
            _lastError.value = null

            val optimalThreads = if (settings.cpuThreads > 0) {
                settings.cpuThreads
            } else {
                (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)
            }
            val availRam = modelManager.getHardwareInfo().availableRamBytes
            val err = NativeLlamaBridge.nativeLoadModel(
                path = path,
                nCtx = settings.contextLength,
                nThreads = optimalThreads,
                availableRamHintBytes = availRam
            )
            if (err.isNotBlank()) {
                _runtimeState.value = ModelRuntimeState.ERROR
                _lastError.value = err
                return@withContext Result.failure(RuntimeException(err))
            }
            refreshRuntimeStats()
            _runtimeState.value = ModelRuntimeState.READY
            Result.success(Unit)
        }

    suspend fun unloadModel() = withContext(Dispatchers.IO) {
        if (NativeLlamaBridge.isLibraryAvailable) {
            NativeLlamaBridge.nativeUnload()
        }
        _stats.value = LlmRuntimeStats()
        _lastError.value = null
        _runtimeState.value = ModelRuntimeState.BASIS_MODE
    }

    fun cancelGeneration() {
        if (NativeLlamaBridge.isLibraryAvailable) {
            NativeLlamaBridge.nativeCancel()
        }
    }

    fun streamReply(
        userMessage: String,
        latestSession: PracticeSessionRecord?,
        recentSessions: List<PracticeSessionRecord>,
        settings: AppSettings
    ): Flow<String> = channelFlow {
        if (!isLoaded) {
            val fallback = CoachFallbackEngine.generateReply(
                userMessage = userMessage,
                latestSession = latestSession,
                language = settings.coachLanguage
            )
            val chunks = fallback.split(" ")
            for ((index, word) in chunks.withIndex()) {
                trySend(if (index == 0) word else " $word")
                delay(18L)
            }
            return@channelFlow
        }

        val systemPrompt = PromptBuilder.buildSystemPrompt(settings.coachLanguage)
        val userPrompt = PromptBuilder.buildUserPrompt(userMessage, latestSession, recentSessions)

        withContext(Dispatchers.IO) {
            val decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPLACE)
                .onUnmappableCharacter(CodingErrorAction.REPLACE)
            var pendingBytes = ByteArray(0)

            val err = NativeLlamaBridge.nativeStreamGenerate(
                systemPrompt = systemPrompt,
                userPrompt = userPrompt,
                maxTokens = settings.maxOutputTokens,
                temperature = settings.temperature
            ) { incoming ->
                val merged = if (pendingBytes.isEmpty()) incoming else pendingBytes + incoming
                val validLen = findUtf8Boundary(merged)
                if (validLen > 0) {
                    val decoded = decoder.decode(ByteBuffer.wrap(merged, 0, validLen)).toString()
                    if (decoded.isNotEmpty()) {
                        trySend(decoded)
                    }
                }
                pendingBytes = if (validLen < merged.size) {
                    merged.copyOfRange(validLen, merged.size)
                } else {
                    ByteArray(0)
                }
            }

            if (pendingBytes.isNotEmpty()) {
                val tail = String(pendingBytes, Charsets.UTF_8)
                if (tail.isNotEmpty()) trySend(tail)
            }
            if (err.isNotBlank()) {
                trySend("\n\n**Fejl:** $err")
            }
            refreshRuntimeStats()
        }
    }

    fun refreshRuntimeStats() {
        if (!NativeLlamaBridge.isLibraryAvailable) return
        val json = runCatching { JSONObject(NativeLlamaBridge.nativeGetRuntimeInfo()) }.getOrNull() ?: return
        _stats.value = LlmRuntimeStats(
            loaded = json.optBoolean("loaded", false),
            ctx = json.optInt("ctx", 2048),
            threads = json.optInt("threads", 4),
            modelGb = json.optDouble("modelGb", 0.0),
            tokensPerSec = json.optDouble("tokensPerSec", 0.0)
        )
    }

    fun systemPromptPreview(language: CoachLanguage): String = PromptBuilder.buildSystemPrompt(language)

    private fun findUtf8Boundary(bytes: ByteArray): Int {
        var idx = bytes.size
        var contCount = 0
        while (idx > 0 && (bytes[idx - 1].toInt() and 0xC0) == 0x80) {
            idx--
            contCount++
            if (contCount > 3) return bytes.size
        }
        if (idx == 0) return bytes.size
        val lead = bytes[idx - 1].toInt() and 0xFF
        val expectedLen = when {
            (lead and 0x80) == 0 -> 1
            (lead and 0xE0) == 0xC0 -> 2
            (lead and 0xF0) == 0xE0 -> 3
            (lead and 0xF8) == 0xF0 -> 4
            else -> 1
        }
        val available = bytes.size - (idx - 1)
        return if (available < expectedLen) idx - 1 else bytes.size
    }
}
