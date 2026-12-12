package app.kbzhulik.ui.common

import android.view.HapticFeedbackConstants
import android.view.View
import app.kbzhulik.appContainer
import app.kbzhulik.data.HapticEvent

internal fun View.addFeedback(goalReached: Boolean) {
    val enabled = context.appContainer.themePreferences.haptics.value
    haptic(if (goalReached && HapticEvent.Goal in enabled) HapticEvent.Goal else HapticEvent.Food)
}

// Без флагов обхода системных настроек. Разрешение VIBRATE не требуется.
internal fun View.haptic(event: HapticEvent) {
    fun tick() = isAttachedToWindow && hasWindowFocus() &&
        event in context.appContainer.themePreferences.haptics.value &&
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)

    if (tick() && event == HapticEvent.Goal) postDelayed({ tick() }, 90L)
}
