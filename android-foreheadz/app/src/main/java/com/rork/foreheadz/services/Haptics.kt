package com.rork.foreheadz.services

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Arcade haptics mirroring the iOS feedback set. */
object Haptics {
    private var vibrator: Vibrator? = null

    private enum class Effect { Tick, Click, Heavy, Double }

    fun init(context: Context) {
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun success() = pattern(longArrayOf(0, 18, 70, 28), intArrayOf(0, 140, 0, 220))
    fun error() = pattern(longArrayOf(0, 30, 60, 30, 60, 40), intArrayOf(0, 230, 0, 230, 0, 255))
    fun warning() = pattern(longArrayOf(0, 26, 90, 26), intArrayOf(0, 200, 0, 160))
    fun tick(heavy: Boolean) = play(if (heavy) Effect.Heavy else Effect.Tick, if (heavy) 28 else 10, if (heavy) 255 else 90)
    fun tap() = play(Effect.Tick, 8, 70)
    fun thump() = play(Effect.Heavy, 24, 230)

    private fun play(effect: Effect, fallbackMs: Long, amplitude: Int) {
        val v = vibrator ?: return
        runCatching {
            if (!v.hasVibrator()) return
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    val id = when (effect) {
                        Effect.Tick -> VibrationEffect.EFFECT_TICK
                        Effect.Click -> VibrationEffect.EFFECT_CLICK
                        Effect.Heavy -> VibrationEffect.EFFECT_HEAVY_CLICK
                        Effect.Double -> VibrationEffect.EFFECT_DOUBLE_CLICK
                    }
                    v.vibrate(VibrationEffect.createPredefined(id))
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ->
                    v.vibrate(VibrationEffect.createOneShot(fallbackMs, amplitude))
                else -> @Suppress("DEPRECATION") v.vibrate(fallbackMs)
            }
        }
    }

    private fun pattern(timings: LongArray, amplitudes: IntArray) {
        val v = vibrator ?: return
        runCatching {
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (v.hasAmplitudeControl()) {
                    v.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
                } else {
                    v.vibrate(VibrationEffect.createWaveform(timings, -1))
                }
            } else {
                @Suppress("DEPRECATION") v.vibrate(timings, -1)
            }
        }
    }
}
