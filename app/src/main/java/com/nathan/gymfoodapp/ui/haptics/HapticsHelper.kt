package com.nathan.gymfoodapp.ui.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

class HapticsHelper(private val context: Context, private val enabled: Boolean = true) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vibratorManager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    /** Plays [effect] unless haptics are off or the device can't vibrate; never throws. */
    private inline fun vibrate(effect: () -> VibrationEffect) {
        val v = vibrator ?: return
        if (!enabled || !v.hasVibrator()) return
        runCatching { v.vibrate(effect()) }
    }

    // Predefined effects need API 29; older devices get a short one-shot instead.
    private fun oneShot(ms: Long) = VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)

    fun subtleClick() = vibrate {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK) else oneShot(12)
    }

    fun standardClick() = vibrate {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK) else oneShot(28)
    }

    fun favoriteHold() = vibrate {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK) else oneShot(55)
    }

    fun heavyDeleteImpact() = favoriteHold()

    fun successBuzz() = vibrate {
        VibrationEffect.createWaveform(longArrayOf(0, 25, 40, 50), intArrayOf(0, 180, 0, 255), -1)
    }
}

@Composable
fun rememberHaptics(enabled: Boolean = true): HapticsHelper {
    val context = LocalContext.current
    return remember(context, enabled) {
        HapticsHelper(context, enabled)
    }
}
