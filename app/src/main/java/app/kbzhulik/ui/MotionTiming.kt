package app.kbzhulik.ui

import androidx.lifecycle.SavedStateHandle
import kotlin.math.roundToInt

internal const val LaunchFadeMillis = 800
internal const val DiaryLoadingDelayMillis = 180
internal const val DiarySelectionMillis = 180
internal const val DiaryTotalsMillis = 300
internal const val OpenMillis = 320
private const val BackMillis = 320
private const val SavedPopMillis = 405
internal const val PredictiveBackMillis = 405

internal const val ImeFadeOutMillis = 150
internal const val ImeFadeInMillis = 200

private const val KEY_SAVED_POP = "savedPop"

internal fun SavedStateHandle.markSavedPop() {
    this[KEY_SAVED_POP] = true
}

internal fun SavedStateHandle.popMillis(): Int =
    if (get<Boolean>(KEY_SAVED_POP) == true) SavedPopMillis else BackMillis

/** Замедляем только остаток пути после отпускания, включая отмену жеста. */
internal fun releaseMillis(originalMillis: Int): Int = (originalMillis * 1.5f).roundToInt()

internal data class LaunchFrame(val scale: Float, val rotation: Float, val opacity: Float)

/** Один поворот на сектор логотипа. Фон начинает открывать дневник во время увеличения. */
internal fun launchFrame(progress: Float): LaunchFrame {
    fun ease(start: Float, end: Float): Float {
        val t = ((progress - start) / (end - start)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
    return LaunchFrame(
        scale = 1f + 0.14f * ease(0f, 0.42f) - 0.36f * ease(0.42f, 1f),
        rotation = 120f * ease(0f, 0.9f),
        opacity = 1f - ease(0.15f, 1f),
    )
}
