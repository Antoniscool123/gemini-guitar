package com.aiguitarcoach.ai

object NativeLlamaBridge {

    fun interface TokenCallback {
        fun onTokenBytes(bytes: ByteArray)
    }

    val isLibraryAvailable: Boolean = runCatching {
        System.loadLibrary("guitar_llm")
        true
    }.getOrDefault(false)

    external fun nativeLoadModel(
        path: String,
        nCtx: Int,
        nThreads: Int,
        availableRamHintBytes: Long
    ): String

    external fun nativeStreamGenerate(
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int,
        temperature: Float,
        callback: TokenCallback
    ): String

    external fun nativeCancel()

    external fun nativeUnload()

    external fun nativeIsLoaded(): Boolean

    external fun nativeGetRuntimeInfo(): String
}
