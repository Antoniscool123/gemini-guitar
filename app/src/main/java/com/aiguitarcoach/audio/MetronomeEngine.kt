package com.aiguitarcoach.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class MetronomeEngine {
    private val sampleRate = 44100
    private val running = AtomicBoolean(false)
    private var thread: Thread? = null

    @Volatile
    var bpm: Int = 96

    @Volatile
    var beatsPerBar: Int = 4

    @Volatile
    var subdivisionsPerBeat: Int = 1 // 1=1/4, 2=1/8, 3=triol, 4=1/16

    @Volatile
    var soundEnabled: Boolean = true

    private val accentClick = synthesizeClick(freqHz = 1480f, durationMs = 28, amp = 0.85f)
    private val regularClick = synthesizeClick(freqHz = 980f, durationMs = 24, amp = 0.60f)
    private val subClick = synthesizeClick(freqHz = 740f, durationMs = 16, amp = 0.30f)

    var onTick: ((beatIndex: Int, subIndex: Int, timestampNs: Long) -> Unit)? = null

    fun start() {
        if (running.getAndSet(true)) return

        thread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val minBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(minBytes)
                    .build()
            }.getOrNull()

            track?.play()
            var beatIndex = 0
            var subIndex = 0
            var nextTickNs = System.nanoTime()

            try {
                while (running.get()) {
                    val safeBpm = bpm.coerceIn(40, 240)
                    val safeSub = subdivisionsPerBeat.coerceIn(1, 4)
                    val safeBeats = beatsPerBar.coerceIn(1, 12)
                    val intervalNs = 60_000_000_000L / (safeBpm.toLong() * safeSub.toLong())

                    val now = System.nanoTime()
                    val waitNs = nextTickNs - now
                    if (waitNs > 1_500_000L) {
                        val ms = (waitNs / 1_000_000L) - 1L
                        if (ms > 0) {
                            runCatching { Thread.sleep(ms.coerceAtMost(40L)) }
                            continue
                        }
                    }

                    val tickTime = System.nanoTime()
                    if (soundEnabled && track != null) {
                        val click = when {
                            subIndex == 0 && beatIndex == 0 -> accentClick
                            subIndex == 0 -> regularClick
                            else -> subClick
                        }
                        track.write(click, 0, click.size)
                    }

                    onTick?.invoke(beatIndex, subIndex, tickTime)

                    subIndex++
                    if (subIndex >= safeSub) {
                        subIndex = 0
                        beatIndex = (beatIndex + 1) % safeBeats
                    }
                    nextTickNs += intervalNs
                    if (System.nanoTime() - nextTickNs > intervalNs) {
                        nextTickNs = System.nanoTime() + intervalNs
                    }
                }
            } finally {
                runCatching { track?.stop() }
                runCatching { track?.release() }
            }
        }, "GuitarMetronome").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running.set(false)
        thread?.let { runCatching { it.join(250L) } }
        thread = null
    }

    private fun synthesizeClick(freqHz: Float, durationMs: Int, amp: Float): ShortArray {
        val count = ((sampleRate * durationMs) / 1000).coerceAtLeast(64)
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate.toFloat()
            val env = exp(-t * 140f)
            val s = sin(2.0 * PI * freqHz * t).toFloat() * env * amp
            (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
    }
}
