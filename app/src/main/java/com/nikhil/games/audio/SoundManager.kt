package com.nikhil.games.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.sin
import kotlin.random.Random

enum class SoundEffect {
    EAT,
    BONUS,
    JUMP,
    MILESTONE,
    BOUNCE,
    BRICK_HIT,
    MOVE,
    ROTATE,
    DROP,
    LINE_CLEAR,
    TETRIS_CLEAR,
    SHIELD,
    DIG,
    FLAG,
    EXPLOSION,
    GAME_OVER,
    VICTORY,
    CLICK
}

class SoundManager {
    @Volatile
    var isSoundEnabled: Boolean = true

    private val audioExecutor = Executors.newSingleThreadExecutor()
    private val sampleRate = 44100

    private val soundBuffers: Map<SoundEffect, ByteArray> by lazy {
        SoundEffect.entries.associateWith { effect ->
            generateSoundBuffer(effect)
        }
    }

    fun playSound(effect: SoundEffect) {
        if (!isSoundEnabled) return

        try {
            audioExecutor.execute {
                if (!isSoundEnabled) return@execute
                try {
                    val buffer = soundBuffers[effect] ?: generateSoundBuffer(effect)
                    val bufferSize = buffer.size

                    val attributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()

                    val format = AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()

                    val minBufferSize = AudioTrack.getMinBufferSize(
                        sampleRate,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT
                    )
                    val trackBufferSize = maxOf(bufferSize, if (minBufferSize > 0) minBufferSize else bufferSize)

                    val audioTrack = AudioTrack.Builder()
                        .setAudioAttributes(attributes)
                        .setAudioFormat(format)
                        .setBufferSizeInBytes(trackBufferSize)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()

                    audioTrack.write(buffer, 0, bufferSize)
                    audioTrack.play()

                    // Release track after sound finishes playing
                    val durationMs = (bufferSize.toDouble() / (sampleRate * 2) * 1000).toLong() + 50
                    Thread.sleep(durationMs)
                    audioTrack.stop()
                    audioTrack.release()
                } catch (e: Exception) {
                    // Ignore transient audio playback errors
                }
            }
        } catch (e: Exception) {
            // Executor rejected or shutdown
        }
    }

    fun release() {
        audioExecutor.shutdown()
    }

    companion object {
        fun generateSoundBuffer(effect: SoundEffect, sampleRate: Int = 44100): ByteArray {
            return when (effect) {
                SoundEffect.EAT -> generateSweep(480f, 850f, 60, sampleRate)
                SoundEffect.BONUS -> generateArpeggio(listOf(523f, 659f, 784f, 1046f), 35, sampleRate)
                SoundEffect.JUMP -> generateSweep(180f, 650f, 100, sampleRate)
                SoundEffect.MILESTONE -> generateDoubleBeep(1000f, 1400f, 40, 60, 15, sampleRate)
                SoundEffect.BOUNCE -> generateSquareWave(280f, 30, sampleRate)
                SoundEffect.BRICK_HIT -> generateSweep(550f, 280f, 35, sampleRate)
                SoundEffect.MOVE -> generateTone(580f, 12, sampleRate)
                SoundEffect.ROTATE -> generateArpeggio(listOf(440f, 660f), 15, sampleRate)
                SoundEffect.DROP -> generateSweep(320f, 90f, 25, sampleRate)
                SoundEffect.LINE_CLEAR -> generateArpeggio(listOf(523.25f, 659.25f, 784.00f, 1046.50f), 35, sampleRate)
                SoundEffect.TETRIS_CLEAR -> generateArpeggio(listOf(523.25f, 659.25f, 784.00f, 1046.50f, 1318.51f, 1567.98f), 45, sampleRate)
                SoundEffect.SHIELD -> generateArpeggio(listOf(600f, 850f, 1100f), 45, sampleRate)
                SoundEffect.DIG -> generateTone(480f, 15, sampleRate)
                SoundEffect.FLAG -> generateTone(750f, 25, sampleRate)
                SoundEffect.EXPLOSION -> generateNoise(180, sampleRate)
                SoundEffect.GAME_OVER -> generateArpeggio(listOf(360f, 280f, 220f, 160f), 70, sampleRate)
                SoundEffect.VICTORY -> generateArpeggio(listOf(523f, 659f, 784f, 1046f), 70, sampleRate)
                SoundEffect.CLICK -> generateTone(900f, 15, sampleRate)
            }
        }

        private fun generateTone(freqHz: Float, durationMs: Int, sampleRate: Int): ByteArray {
            val numSamples = (sampleRate * durationMs / 1000)
            val buffer = ByteArray(numSamples * 2)
            for (i in 0 until numSamples) {
                val t = i.toDouble() / sampleRate
                val angle = 2.0 * Math.PI * freqHz * t
                // Apply subtle fade envelope to prevent clicks
                val envelope = fadeEnvelope(i, numSamples)
                val sample = (sin(angle) * 32767 * envelope).toInt().coerceIn(-32768, 32767).toShort()
                buffer[i * 2] = (sample.toInt() and 0x00FF).toByte()
                buffer[i * 2 + 1] = ((sample.toInt() and 0xFF00) shr 8).toByte()
            }
            return buffer
        }

        private fun generateSquareWave(freqHz: Float, durationMs: Int, sampleRate: Int): ByteArray {
            val numSamples = (sampleRate * durationMs / 1000)
            val buffer = ByteArray(numSamples * 2)
            val periodSamples = sampleRate / freqHz
            for (i in 0 until numSamples) {
                val envelope = fadeEnvelope(i, numSamples)
                val isHigh = (i % periodSamples) < (periodSamples / 2)
                val amplitude = if (isHigh) 16000 else -16000
                val sample = (amplitude * envelope).toInt().coerceIn(-32768, 32767).toShort()
                buffer[i * 2] = (sample.toInt() and 0x00FF).toByte()
                buffer[i * 2 + 1] = ((sample.toInt() and 0xFF00) shr 8).toByte()
            }
            return buffer
        }

        private fun generateSweep(startFreq: Float, endFreq: Float, durationMs: Int, sampleRate: Int): ByteArray {
            val numSamples = (sampleRate * durationMs / 1000)
            val buffer = ByteArray(numSamples * 2)
            var currentPhase = 0.0
            for (i in 0 until numSamples) {
                val progress = i.toDouble() / numSamples
                val currentFreq = startFreq + (endFreq - startFreq) * progress
                currentPhase += 2.0 * Math.PI * currentFreq / sampleRate
                val envelope = fadeEnvelope(i, numSamples)
                val sample = (sin(currentPhase) * 28000 * envelope).toInt().coerceIn(-32768, 32767).toShort()
                buffer[i * 2] = (sample.toInt() and 0x00FF).toByte()
                buffer[i * 2 + 1] = ((sample.toInt() and 0xFF00) shr 8).toByte()
            }
            return buffer
        }

        private fun generateArpeggio(notes: List<Float>, noteDurationMs: Int, sampleRate: Int): ByteArray {
            val noteSamples = sampleRate * noteDurationMs / 1000
            val totalSamples = noteSamples * notes.size
            val buffer = ByteArray(totalSamples * 2)

            notes.forEachIndexed { noteIndex, freq ->
                for (i in 0 until noteSamples) {
                    val overallIndex = noteIndex * noteSamples + i
                    val t = i.toDouble() / sampleRate
                    val angle = 2.0 * Math.PI * freq * t
                    val envelope = fadeEnvelope(i, noteSamples)
                    val sample = (sin(angle) * 28000 * envelope).toInt().coerceIn(-32768, 32767).toShort()
                    buffer[overallIndex * 2] = (sample.toInt() and 0x00FF).toByte()
                    buffer[overallIndex * 2 + 1] = ((sample.toInt() and 0xFF00) shr 8).toByte()
                }
            }
            return buffer
        }

        private fun generateDoubleBeep(f1: Float, f2: Float, d1Ms: Int, d2Ms: Int, gapMs: Int, sampleRate: Int): ByteArray {
            val b1 = generateTone(f1, d1Ms, sampleRate)
            val bGap = ByteArray((sampleRate * gapMs / 1000) * 2)
            val b2 = generateTone(f2, d2Ms, sampleRate)
            return b1 + bGap + b2
        }

        private fun generateNoise(durationMs: Int, sampleRate: Int): ByteArray {
            val numSamples = (sampleRate * durationMs / 1000)
            val buffer = ByteArray(numSamples * 2)
            val random = Random(42)
            for (i in 0 until numSamples) {
                val decay = kotlin.math.exp(-6.0 * i / numSamples)
                val noiseVal = random.nextInt(-28000, 28000)
                val sample = (noiseVal * decay).toInt().coerceIn(-32768, 32767).toShort()
                buffer[i * 2] = (sample.toInt() and 0x00FF).toByte()
                buffer[i * 2 + 1] = ((sample.toInt() and 0xFF00) shr 8).toByte()
            }
            return buffer
        }

        private fun fadeEnvelope(index: Int, total: Int): Double {
            val attack = (total * 0.1).toInt().coerceAtLeast(1)
            val release = (total * 0.2).toInt().coerceAtLeast(1)
            return when {
                index < attack -> index.toDouble() / attack
                index > total - release -> (total - index).toDouble() / release
                else -> 1.0
            }
        }
    }
}
