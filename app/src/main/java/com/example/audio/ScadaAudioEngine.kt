package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Lightweight zero-asset industrial SCADA sound synthesizer using Android AudioTrack.
 * Generates mechanical relay clicks, dual-tone warning beeps, pulsing critical alarm sirens,
 * ESD klaxon, and shift confirmation chords without external audio files or permissions.
 */
class ScadaAudioEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    var isMuted: Boolean = false

    private var alarmLoopJob: Job? = null
    private var currentAlarmMode: AlarmSoundMode = AlarmSoundMode.NONE

    enum class AlarmSoundMode { NONE, WARNING, CRITICAL }

    fun setAlarmMode(mode: AlarmSoundMode) {
        if (currentAlarmMode == mode) return
        currentAlarmMode = mode
        alarmLoopJob?.cancel()
        alarmLoopJob = null

        if (mode == AlarmSoundMode.NONE) return

        alarmLoopJob = scope.launch {
            while (isActive) {
                if (!isMuted) {
                    when (mode) {
                        AlarmSoundMode.WARNING -> {
                            playToneSequence(
                                tones = listOf(
                                    ToneSegment(880.0, 95, 0.16),
                                    ToneSegment(0.0, 55, 0.0),
                                    ToneSegment(660.0, 110, 0.14),
                                ),
                            )
                        }
                        AlarmSoundMode.CRITICAL -> {
                            playToneSequence(
                                tones = listOf(
                                    ToneSegment(1040.0, 150, 0.24, harmonic = 0.22),
                                    ToneSegment(740.0, 150, 0.24, harmonic = 0.22),
                                    ToneSegment(1040.0, 150, 0.22, harmonic = 0.22),
                                    ToneSegment(740.0, 140, 0.20, harmonic = 0.22),
                                ),
                            )
                        }
                        AlarmSoundMode.NONE -> break
                    }
                }
                delay(if (mode == AlarmSoundMode.CRITICAL) 820L else 2400L)
            }
        }
    }

    fun playClick(isOn: Boolean = true) {
        if (isMuted) return
        scope.launch {
            val freq = if (isOn) 1180.0 else 720.0
            playToneSequence(listOf(ToneSegment(freq, 28, 0.12, decay = 9.0)))
        }
    }

    fun playAck() {
        if (isMuted) return
        scope.launch {
            playToneSequence(
                listOf(
                    ToneSegment(587.33, 55, 0.14),
                    ToneSegment(880.0, 85, 0.14),
                ),
            )
        }
    }

    fun playReset() {
        if (isMuted) return
        scope.launch {
            playToneSequence(
                listOf(
                    ToneSegment(440.0, 60, 0.15),
                    ToneSegment(554.37, 60, 0.15),
                    ToneSegment(659.25, 95, 0.16),
                ),
            )
        }
    }

    fun playDispatch() {
        if (isMuted) return
        scope.launch {
            playToneSequence(
                listOf(
                    ToneSegment(523.25, 65, 0.13),
                    ToneSegment(659.25, 65, 0.13),
                    ToneSegment(783.99, 110, 0.15),
                ),
            )
        }
    }

    fun playEsdTrip() {
        if (isMuted) return
        scope.launch {
            playToneSequence(
                listOf(
                    ToneSegment(620.0, 220, 0.28, harmonic = 0.35),
                    ToneSegment(480.0, 220, 0.28, harmonic = 0.35),
                    ToneSegment(340.0, 380, 0.26, harmonic = 0.35, decay = 2.0),
                ),
            )
        }
    }

    fun playShiftComplete() {
        if (isMuted) return
        scope.launch {
            playToneSequence(
                listOf(
                    ToneSegment(523.25, 110, 0.18),
                    ToneSegment(659.25, 110, 0.18),
                    ToneSegment(783.99, 110, 0.18),
                    ToneSegment(1046.50, 260, 0.20, decay = 2.5),
                ),
            )
        }
    }

    fun stopAll() {
        currentAlarmMode = AlarmSoundMode.NONE
        alarmLoopJob?.cancel()
        alarmLoopJob = null
    }

    fun release() {
        stopAll()
        scope.cancel()
    }

    private data class ToneSegment(
        val freqHz: Double,
        val durationMs: Int,
        val amplitude: Double,
        val harmonic: Double = 0.0,
        val decay: Double = 1.2,
    )

    private fun playToneSequence(tones: List<ToneSegment>) {
        val totalSamples = tones.sumOf { (sampleRate * it.durationMs) / 1000 }
        if (totalSamples <= 0) return

        val pcm = ShortArray(totalSamples)
        var cursor = 0
        for (seg in tones) {
            val count = (sampleRate * seg.durationMs) / 1000
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                val progress = i.toDouble() / count.coerceAtLeast(1)
                val attack = (progress / 0.04).coerceIn(0.0, 1.0)
                val release = ((1.0 - progress) / 0.08).coerceIn(0.0, 1.0)
                val env = attack * release * exp(-seg.decay * progress)
                val sample = if (seg.freqHz <= 0.0) {
                    0.0
                } else {
                    val base = sin(2.0 * PI * seg.freqHz * t)
                    val overtone = if (seg.harmonic > 0.0) {
                        seg.harmonic * sin(4.0 * PI * seg.freqHz * t)
                    } else 0.0
                    (base + overtone) * seg.amplitude * env
                }
                pcm[cursor++] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            }
        }

        val bufferSize = (pcm.size * 2).coerceAtLeast(
            AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(0),
        )

        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(pcm, 0, pcm.size)
            track.play()
            val sleepMs = (totalSamples * 1000L) / sampleRate + 25L
            Thread.sleep(sleepMs)
        } catch (_: Throwable) {
            // Ignore audio hardware issues on restricted devices/emulators
        } finally {
            try {
                track?.stop()
                track?.release()
            } catch (_: Throwable) {
            }
        }
    }
}
