package app.kbzhulik.ui

import androidx.lifecycle.SavedStateHandle
import kotlin.math.roundToInt

internal const val LaunchFadeMillis = 400
internal const val DiaryLoadingDelayMillis = 180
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
