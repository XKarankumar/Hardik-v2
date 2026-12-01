package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.RingSide
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Generates real stereo-panned locator chimes via Android AudioTrack so
 * "Ring Left Bud" plays exclusively in the left channel and "Ring Right Bud"
 * plays exclusively in the right channel.
 */
class BudRingPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var ringJob: Job? = null

    fun startRinging(side: RingSide, onAutoStopped: () -> Unit) {
        stop()
        if (side == RingSide.NONE) return

        ringJob = scope.launch {
            val sampleRate = 44100
            val durationMs = 260
            val totalSamples = (sampleRate * durationMs) / 1000
            val stereoBuffer = ShortArray(totalSamples * 2)

            for (i in 0 until totalSamples) {
                val t = i.toDouble() / sampleRate
                val envelope = when {
                    i < 400 -> i / 400.0
                    i > totalSamples - 1200 -> (totalSamples - i) / 1200.0
                    else -> 1.0
                }.coerceIn(0.0, 1.0)
                val tone = sin(2.0 * PI * 2400.0 * t) * 0.55 + sin(2.0 * PI * 3600.0 * t) * 0.25
                val sample = (tone * envelope * Short.MAX_VALUE * 0.7).toInt().toShort()
                stereoBuffer[i * 2] = if (side == RingSide.LEFT) sample else 0
                stereoBuffer[i * 2 + 1] = if (side == RingSide.RIGHT) sample else 0
            }

            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(stereoBuffer.size * 2)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull()

            if (track == null) {
                delay(2400)
                onAutoStopped()
                return@launch
            }

            try {
                track.play()
                repeat(5) {
                    if (!isActive) return@repeat
                    track.write(stereoBuffer, 0, stereoBuffer.size)
                    delay(420)
                }
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
                if (isActive) {
                    onAutoStopped()
                }
            }
        }
    }

    fun playCalibrationChime() {
        scope.launch {
            val sampleRate = 44100
            val durationMs = 450
            val totalSamples = (sampleRate * durationMs) / 1000
            val stereoBuffer = ShortArray(totalSamples * 2)

            for (i in 0 until totalSamples) {
                val progress = i.toDouble() / totalSamples
                val freq = 320.0 + (880.0 - 320.0) * progress
                val envelope = sin(PI * progress)
                val sample = (sin(2.0 * PI * freq * (i.toDouble() / sampleRate)) * envelope * Short.MAX_VALUE * 0.35)
                    .toInt()
                    .toShort()
                stereoBuffer[i * 2] = sample
                stereoBuffer[i * 2 + 1] = sample
            }

            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(stereoBuffer.size * 2)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            }.getOrNull() ?: return@launch

            try {
                track.write(stereoBuffer, 0, stereoBuffer.size)
                track.play()
                delay(500)
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }

    fun stop() {
        ringJob?.cancel()
        ringJob = null
    }
}
