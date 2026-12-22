package app.kbzhulik.ui

import androidx.lifecycle.SavedStateHandle
import kotlin.math.abs
import kotlin.math.roundToInt

// Панели и доводка шапок, основные переходы, смена режима и возврат после сохранения.
internal const val ShortMotionMillis = 200
internal const val StandardMotionMillis = 300
internal const val LongMotionMillis = 500

internal const val IconPressMillis = 100
internal const val LaunchFadeMillis = 800

// Задержка надписи загрузки не зависит от масштаба анимаций.
internal const val DiaryLoadingDelayMillis = 180

private const val MinSlideMillis = 60
private const val ReleaseMultiplier = 1.5f

private const val KEY_SAVED_POP = "savedPop"

internal fun SavedStateHandle.markSavedPop() {
    this[KEY_SAVED_POP] = true
}

internal fun SavedStateHandle.popMillis(): Int =
    if (get<Boolean>(KEY_SAVED_POP) == true) LongMotionMillis else StandardMotionMillis

/** После отпускания пальца замедляем только остаток пути, включая отмену жеста. */
internal fun slideMillis(offset: Float, end: Float, speedFactor: Float): Int {
    val duration = (StandardMotionMillis * abs(end - offset) / maxOf(1f, abs(speedFactor)))
        .roundToInt().coerceAtLeast(MinSlideMillis)
    return if (offset == 0f) duration else (duration * ReleaseMultiplier).roundToInt()
}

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
