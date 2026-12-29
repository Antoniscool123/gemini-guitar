package com.aiguitarcoach.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Process
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.log10
import kotlin.math.sqrt

data class AudioFrameSnapshot(
    val rmsDb: Float = -90f,
    val levelNormalized: Float = 0f,
    val frequencyHz: Float = 0f,
    val pitchConfidence: Float = 0f,
    val chordName: String? = null,
    val chordConfidence: Float = 0f,
    val isAboveGate: Boolean = false,
    val onsetDetected: Boolean = false,
    val timestampNs: Long = 0L
)

class AudioCaptureEngine {
    private val running = AtomicBoolean(false)
    private var workerThread: Thread? = null

    private val _frames = MutableStateFlow(AudioFrameSnapshot())
    val frames: StateFlow<AudioFrameSnapshot> = _frames.asStateFlow()

    @Volatile
    var noiseGateDb: Float = -48f

    @Volatile
    var inputSensitivity: Float = 1.0f

    @SuppressLint("MissingPermission")
    fun start() {
        if (running.getAndSet(true)) return

        workerThread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val sampleRate = chooseSampleRate()
            val frameSize = 2048
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(frameSize * 2)

            val record = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.UNPROCESSED,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                ).takeIf { it.state == AudioRecord.STATE_INITIALIZED }
                    ?: AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minBuf * 2
                    )
            }.getOrNull()

            if (record == null || record.state != AudioRecord.STATE_INITIALIZED) {
                running.set(false)
                record?.release()
                return@Thread
            }

            val pcmBuffer = ShortArray(frameSize)
            val floatBuffer = FloatArray(frameSize)
            val yin = YinPitchDetector(sampleRate = sampleRate, bufferSize = frameSize)
            val onset = OnsetDetector()
            val chordMatcher = ChordMatcher(sampleRate = sampleRate)

            try {
                record.startRecording()
                while (running.get()) {
                    val read = record.read(pcmBuffer, 0, frameSize)
                    if (read <= 0) continue

                    val sens = inputSensitivity
                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val v = (pcmBuffer[i] / 32768f) * sens
                        val clamped = v.coerceIn(-1f, 1f)
                        floatBuffer[i] = clamped
                        sumSq += clamped * clamped
                    }
                    val rms = sqrt((sumSq / read).toFloat())
                    val db = if (rms > 1e-6f) (20f * log10(rms)).coerceIn(-90f, 0f) else -90f
                    val normalized = ((db + 75f) / 75f).coerceIn(0f, 1f)
                    val aboveGate = db >= noiseGateDb
                    val nowNs = System.nanoTime()

                    if (aboveGate) {
                        val isOnset = onset.process(rms, nowNs)
                        val pitch = yin.detect(floatBuffer, read)
                        val chord = chordMatcher.detect(floatBuffer, read)
                        _frames.value = AudioFrameSnapshot(
                            rmsDb = db,
                            levelNormalized = normalized,
                            frequencyHz = pitch.frequencyHz,
                            pitchConfidence = pitch.confidence,
                            chordName = chord?.name,
                            chordConfidence = chord?.confidence ?: 0f,
                            isAboveGate = true,
                            onsetDetected = isOnset,
                            timestampNs = nowNs
                        )
                    } else {
                        yin.resetSmoothing()
                        _frames.value = AudioFrameSnapshot(
                            rmsDb = db,
                            levelNormalized = normalized,
                            isAboveGate = false,
                            timestampNs = nowNs
                        )
                    }
                }
            } finally {
                runCatching { record.stop() }
                runCatching { record.release() }
            }
        }, "GuitarAudioCapture").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running.set(false)
        workerThread?.let { runCatching { it.join(300L) } }
        workerThread = null
        _frames.value = AudioFrameSnapshot()
    }

    private fun chooseSampleRate(): Int {
        for (rate in intArrayOf(48000, 44100)) {
            val min = AudioRecord.getMinBufferSize(
                rate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (min > 0) return rate
        }
        return 44100
    }
}
