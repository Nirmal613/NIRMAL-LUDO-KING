package com.example.ludo.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates clean 16-bit mono PCM waveforms at 22,050 Hz for every Ludo sound effect
 * and background music loop, ensuring zero missing/broken audio assets on mobile devices.
 */
object SoundSynthesizer {

    const val SAMPLE_RATE = 22050

    fun synthesizeButtonClick(): ShortArray {
        val len = (SAMPLE_RATE * 0.045f).toInt()
        return ShortArray(len) { i ->
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 95f)
            val wave = sin(2.0 * PI * 980.0 * t) * 0.65 + sin(2.0 * PI * 1720.0 * t) * 0.35
            (wave * env * Short.MAX_VALUE * 0.45).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    fun synthesizeDiceRoll(): ShortArray {
        val durationSec = 0.42f
        val len = (SAMPLE_RATE * durationSec).toInt()
        val out = ShortArray(len)
        val rng = Random(42)
        // 7 crisp wooden clatter impulses across the roll window
        val impactTimes = listOf(0.01f, 0.06f, 0.12f, 0.17f, 0.23f, 0.30f, 0.36f)
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            var sample = 0.0
            for ((idx, hit) in impactTimes.withIndex()) {
                if (t >= hit) {
                    val dt = t - hit
                    val env = exp(-dt * 75f)
                    val freq = 340.0 + (idx % 3) * 145.0
                    val clickTone = sin(2.0 * PI * freq * dt) * 0.6 + (rng.nextDouble() * 2.0 - 1.0) * 0.4
                    sample += clickTone * env
                }
            }
            out[i] = (sample * Short.MAX_VALUE * 0.36).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    fun synthesizeDiceLand(): ShortArray {
        val len = (SAMPLE_RATE * 0.18f).toInt()
        val out = ShortArray(len)
        val hits = listOf(0.0f to 1.0f, 0.065f to 0.45f)
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            var sample = 0.0
            for ((hit, amp) in hits) {
                if (t >= hit) {
                    val dt = t - hit
                    val env = exp(-dt * 42f)
                    val thud = sin(2.0 * PI * (190.0 - dt * 600.0).coerceAtLeast(80.0) * dt)
                    val woodyTap = sin(2.0 * PI * 620.0 * dt) * exp(-dt * 90f)
                    sample += (thud * 0.7 + woodyTap * 0.4) * env * amp
                }
            }
            out[i] = (sample * Short.MAX_VALUE * 0.52).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    fun synthesizeTokenStep(stepIndex: Int = 0): ShortArray {
        val len = (SAMPLE_RATE * 0.09f).toInt()
        val baseFreq = 440.0 + (stepIndex % 6) * 44.0
        return ShortArray(len) { i ->
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 36f)
            val tone = sin(2.0 * PI * baseFreq * t) * 0.7 + sin(2.0 * PI * baseFreq * 2.0 * t) * 0.25
            (tone * env * Short.MAX_VALUE * 0.45).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    fun synthesizeTokenCapture(): ShortArray {
        val len = (SAMPLE_RATE * 0.36f).toInt()
        return ShortArray(len) { i ->
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 8.5f)
            val sweepFreq = (680.0 * exp(-t * 4.5)).coerceAtLeast(110.0)
            val zap = sin(2.0 * PI * sweepFreq * t) * 0.65 + sin(2.0 * PI * sweepFreq * 1.5 * t) * 0.35
            (zap * env * Short.MAX_VALUE * 0.55).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    fun synthesizeTokenHome(): ShortArray {
        val notes = listOf(523.25, 659.25, 783.99, 1046.50) // C5 - E5 - G5 - C6
        return synthesizeArpeggio(notes, noteSec = 0.085f, tailSec = 0.22f, amp = 0.45f)
    }

    fun synthesizeTurnNotify(): ShortArray {
        val notes = listOf(587.33, 880.0) // D5 -> A5
        return synthesizeArpeggio(notes, noteSec = 0.075f, tailSec = 0.14f, amp = 0.36f)
    }

    fun synthesizeTimerTick(urgent: Boolean): ShortArray {
        val len = (SAMPLE_RATE * 0.07f).toInt()
        val freq = if (urgent) 1180.0 else 860.0
        return ShortArray(len) { i ->
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 58f)
            val wave = sin(2.0 * PI * freq * t)
            (wave * env * Short.MAX_VALUE * 0.42).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    fun synthesizeWinFanfare(): ShortArray {
        val notes = listOf(523.25, 659.25, 783.99, 1046.50, 783.99, 1046.50, 1318.51)
        return synthesizeArpeggio(notes, noteSec = 0.11f, tailSec = 0.45f, amp = 0.48f)
    }

    fun synthesizeLoseEffect(): ShortArray {
        val notes = listOf(440.0, 392.0, 349.23, 293.66) // Descending A4-G4-F4-D4
        return synthesizeArpeggio(notes, noteSec = 0.14f, tailSec = 0.28f, amp = 0.40f)
    }

    fun synthesizeMenuMusicLoop(): ShortArray {
        // 4-second calm royal harp/marimba loop in D Dorian / Major warmth
        val freqs = listOf(
            293.66, 369.99, 440.00, 587.33,
            329.63, 440.00, 523.25, 659.25,
            261.63, 329.63, 392.00, 523.25,
            293.66, 392.00, 440.00, 587.33
        )
        return synthesizeMusicPattern(freqs, stepSec = 0.25f, bassFreqs = listOf(146.83, 164.81, 130.81, 146.83))
    }

    fun synthesizeGameMusicLoop(): ShortArray {
        // 4-second lively regal board-game groove
        val freqs = listOf(
            392.00, 493.88, 587.33, 493.88,
            440.00, 523.25, 659.25, 523.25,
            349.23, 440.00, 523.25, 440.00,
            392.00, 493.88, 587.33, 783.99
        )
        return synthesizeMusicPattern(freqs, stepSec = 0.22f, bassFreqs = listOf(196.00, 220.00, 174.61, 196.00))
    }

    private fun synthesizeArpeggio(
        notes: List<Double>,
        noteSec: Float,
        tailSec: Float,
        amp: Float
    ): ShortArray {
        val totalSec = notes.size * noteSec + tailSec
        val len = (SAMPLE_RATE * totalSec).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            var sum = 0.0
            for ((idx, freq) in notes.withIndex()) {
                val start = idx * noteSec
                if (t >= start) {
                    val dt = t - start
                    val env = exp(-dt * 9.5f)
                    val tone = sin(2.0 * PI * freq * dt) * 0.75 + sin(2.0 * PI * freq * 2.0 * dt) * 0.25
                    sum += tone * env
                }
            }
            out[i] = (sum * amp * Short.MAX_VALUE * 0.65).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeMusicPattern(
        melody: List<Double>,
        stepSec: Float,
        bassFreqs: List<Double>
    ): ShortArray {
        val totalSec = melody.size * stepSec
        val len = (SAMPLE_RATE * totalSec).toInt()
        val out = ShortArray(len)
        val samplesPerStep = (SAMPLE_RATE * stepSec).toInt().coerceAtLeast(1)
        val stepsPerBass = (melody.size / bassFreqs.size).coerceAtLeast(1)

        for (i in 0 until len) {
            val stepIdx = (i / samplesPerStep).coerceAtMost(melody.lastIndex)
            val stepOffset = i - stepIdx * samplesPerStep
            val dt = stepOffset.toFloat() / SAMPLE_RATE
            val noteFreq = melody[stepIdx]
            val noteEnv = exp(-dt * 5.2f) * (1f - exp(-dt * 85f))

            val bassIdx = (stepIdx / stepsPerBass).coerceAtMost(bassFreqs.lastIndex)
            val bassStepOffset = i - (bassIdx * stepsPerBass * samplesPerStep)
            val bassDt = bassStepOffset.toFloat() / SAMPLE_RATE
            val bassEnv = exp(-bassDt * 2.2f) * (1f - exp(-bassDt * 45f))
            val bassFreq = bassFreqs[bassIdx]

            val melodyWave = sin(2.0 * PI * noteFreq * dt) * 0.65 + sin(2.0 * PI * noteFreq * 2.0 * dt) * 0.18
            val bassWave = sin(2.0 * PI * bassFreq * bassDt) * 0.55

            val mixed = (melodyWave * noteEnv * 0.45 + bassWave * bassEnv * 0.35)
            out[i] = (mixed * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }
}
