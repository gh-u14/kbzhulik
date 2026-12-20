package app.kbzhulik.ui.diary

internal const val MaxVisibleIntervals = 60

internal data class ChartViewport(val total: Int, val requested: Int) {
    val limit = minOf(total, MaxVisibleIntervals)
    val count = requested.coerceIn(1, limit)
    val lastStart = total - count

    // Во время свайпа у обоих краёв могут быть видны части интервалов.
    fun visible(offset: Float): IntRange =
        offset.toInt() until kotlin.math.ceil(offset).toInt() + count

    fun showing(first: Int, selected: Int): Int =
        first.coerceIn(selected - count + 1, selected).coerceIn(0, lastStart)

    fun scroll(first: Float, deltaPx: Float, width: Int): Float =
        (first - deltaPx * count / width.coerceAtLeast(1)).coerceIn(0f, lastStart.toFloat())

    fun index(first: Int, x: Float, width: Int) = first + chartIndex(x, width, count)
}
