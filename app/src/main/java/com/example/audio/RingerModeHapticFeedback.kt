package com.example.audio

import android.content.Context
import android.media.AudioManager
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/**
 * System-ringer-aware [HapticFeedback] wrapper provided via [androidx.compose.ui.platform.LocalHapticFeedback]:
 * - [AudioManager.RINGER_MODE_NORMAL]: haptics ON (alongside mechanical sounds)
 * - [AudioManager.RINGER_MODE_VIBRATE]: haptics ON (mechanical sounds muted)
 * - [AudioManager.RINGER_MODE_SILENT]: haptics OFF (visuals only)
 */
class RingerModeHapticFeedback(
    context: Context,
    private val delegate: HapticFeedback
) : HapticFeedback {

    private val audioManager: AudioManager? =
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        val ringerMode = runCatching { audioManager?.ringerMode }.getOrNull()
            ?: AudioManager.RINGER_MODE_NORMAL
        if (ringerMode != AudioManager.RINGER_MODE_SILENT) {
            delegate.performHapticFeedback(hapticFeedbackType)
        }
    }
}
