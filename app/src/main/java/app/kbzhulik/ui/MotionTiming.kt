package app.kbzhulik.ui

import kotlin.math.roundToInt

internal const val BackMillis = 270

/** Замедляем только остаток пути после отпускания, включая отмену жеста. */
internal fun releaseMillis(originalMillis: Int): Int = (originalMillis * 1.5f).roundToInt()
