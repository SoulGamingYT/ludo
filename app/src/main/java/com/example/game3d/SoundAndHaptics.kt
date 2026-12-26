package com.example.game3d

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** Synthesizes crisp tabletop wood, dice clatter, chime, and victory audio without external assets. */
class SoundAndHaptics(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050

    @Volatile
    var isMuted: Boolean = false

    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Exception) {
        null
    }

    fun playDiceRollStart() {
        hapticClick(22L, 120)
        playToneAsync(buildDiceShake(0.14f, 0.32f))
    }

    fun playDiceBounce(intensity: Float) {
        val amp = intensity.coerceIn(0.14f, 1f)
        hapticClick((8 + amp * 13).toLong(), (45 + amp * 125).toInt())
        playToneAsync(buildIvoryClack(freq = 310f + amp * 260f, gain = amp * 0.52f))
    }

    fun playCoinChime() {
        hapticClick(18L, 110)
        playToneAsync(buildChord(floatArrayOf(1046.5f, 1318.5f, 1567.98f), 0.28f, 0.28f))
    }

    fun playPawnHop() {
        hapticClick(10L, 70)
        playToneAsync(buildWoodClick(freq = 520f, gain = 0.25f, durationSec = 0.055f))
    }

    fun playSixChime() {
        hapticClick(28L, 150)
        playToneAsync(buildChord(floatArrayOf(587.33f, 739.99f, 880f), 0.32f, 0.35f))
    }

    fun playCapture() {
        hapticClick(45L, 220)
        playToneAsync(buildCaptureEffect())
    }

    fun playHomeArrival() {
        hapticClick(32L, 180)
        playToneAsync(buildChord(floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f), 0.48f, 0.38f))
    }

    fun playVictory() {
        hapticClick(70L, 240)
        playToneAsync(buildVictoryFanfare())
    }

    private fun hapticClick(durationMs: Long, amplitude: Int) {
        if (isMuted) return
        val v = vibrator ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        } catch (_: Exception) {
        }
    }

    private fun playToneAsync(samples: ShortArray) {
        if (isMuted) return
        scope.launch {
            try {
                val track = AudioTrack.Builder()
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
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep((samples.size * 1000L / sampleRate) + 40L)
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun buildWoodClick(freq: Float, gain: Float, durationSec: Float = 0.065f): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 58f)
            val body = sin(2.0 * PI * freq * t) * 0.72 + sin(2.0 * PI * freq * 2.1 * t) * 0.28
            out[i] = (body * env * gain * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun buildIvoryClack(freq: Float, gain: Float): ShortArray {
        val durationSec = 0.078f
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        val rng = Random(freq.toInt())
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val woodEnv = exp(-t * 48f)
            val clickEnv = exp(-t * 175f)
            val body = sin(2.0 * PI * freq * t) * 0.50 +
                sin(2.0 * PI * freq * 1.92 * t) * 0.28 +
                sin(2.0 * PI * freq * 3.15 * t) * 0.14
            val transient = (rng.nextFloat() * 2f - 1f) * 0.42f * clickEnv
            val sample = body * woodEnv + transient
            out[i] = (sample * gain * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun buildDiceShake(durationSec: Float, gain: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        val rng = Random(42)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 22f)
            val noise = (rng.nextFloat() * 2f - 1f) * 0.45f
            val tone = sin(2.0 * PI * 320.0 * t).toFloat() * 0.55f
            out[i] = ((noise + tone) * env * gain * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun buildCaptureEffect(): ShortArray {
        val count = (sampleRate * 0.24f).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 14f)
            val freq = 420f - t * 980f
            val sample = sin(2.0 * PI * freq.coerceAtLeast(110f) * t)
            out[i] = (sample * env * 0.48 * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun buildChord(freqs: FloatArray, durationSec: Float, gain: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 5.2f)
            var sum = 0.0
            for (f in freqs) sum += sin(2.0 * PI * f * t)
            sum /= freqs.size
            out[i] = (sum * env * gain * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun buildVictoryFanfare(): ShortArray {
        val notes = floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f)
        val total = (sampleRate * 0.9f).toInt()
        val out = ShortArray(total)
        val step = (sampleRate * 0.14f).toInt()
        for (n in notes.indices) {
            val start = n * step
            for (i in start until total) {
                val t = (i - start).toFloat() / sampleRate
                val env = exp(-t * 4.5f)
                val v = sin(2.0 * PI * notes[n] * t) * env * 0.28 * Short.MAX_VALUE
                out[i] = (out[i] + v.toInt()).coerceIn(-32767, 32767).toShort()
            }
        }
        return out
    }
}
