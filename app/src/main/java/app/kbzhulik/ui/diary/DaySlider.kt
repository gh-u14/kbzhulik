package app.kbzhulik.ui.diary

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.ui.completeSwipe
import app.kbzhulik.ui.releaseMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** Дата меняется только в конце перехода. Даже далёкая дата находится в одной ширине от текущей. */
@Stable
internal class DaySlider(
    val date: String,
    private val scope: CoroutineScope,
    private val prepare: suspend (String) -> Unit,
    private val select: (String) -> Unit,
) {
    var target by mutableStateOf(date)
        private set
    private var distance by mutableFloatStateOf(0f)
    private val previous = DateKeys.shift(date, -1).takeIf(DateKeys::isValid) ?: date
    private val nextDay = DateKeys.shift(date, 1).takeIf(DateKeys::isValid) ?: date
    private var dragging = false
    var animating by mutableStateOf(false)
        private set

    fun go(to: String) {
        if (dragging || animating || to == date || !DateKeys.isValid(to)) return
        target = to
        settle(true)
    }

    fun drag(delta: Float) {
        if (animating) return
        dragging = true
        val next = (distance + delta).coerceIn(-1f, 1f)
        target = when {
            next > 0f -> previous
            next < 0f -> nextDay
            else -> date
        }
        distance = if (target == date) 0f else next
    }

    fun release(velocityDp: Float, widthsPerSecond: Float, cancel: Boolean = false) {
        if (!dragging) return
        dragging = false
        settle(!cancel && completeSwipe(distance, velocityDp), widthsPerSecond)
    }

    private fun settle(commit: Boolean, speed: Float = 0f) {
        if (target == date) return
        animating = true
        val end = if (commit) date.compareTo(target).coerceIn(-1, 1).toFloat() else 0f
        scope.launch {
            try {
                if (commit) prepare(target)
                val original = (270 * abs(end - distance) / maxOf(1f, abs(speed) / 4f)).roundToInt().coerceAtLeast(60)
                val millis = if (distance != 0f) releaseMillis(original) else original
                if (end != distance) {
                    animate(distance, end, animationSpec = tween(millis)) { value, _ ->
                        distance = value
                    }
                }
                if (commit) select(target)
            } finally {
                if (!commit || distance != end) {
                    distance = 0f
                    target = date
                }
                animating = false
            }
        }
    }

    fun offset(page: String, width: Int): Int =
        (distance * width).roundToInt() + page.compareTo(date).coerceIn(-1, 1) * width
}

@Composable
internal fun rememberDaySlider(
    date: String,
    prepare: suspend (String) -> Unit,
    select: (String) -> Unit,
): DaySlider {
    val scope = rememberCoroutineScope()
    return remember(date) { DaySlider(date, scope, prepare, select) }
}

@Composable
internal fun DayPages(slider: DaySlider, modifier: Modifier, content: @Composable (String) -> Unit) {
    Box(
        modifier.clipToBounds().pointerInput(slider) {
            val tracker = VelocityTracker()
            detectHorizontalDragGestures(
                onDragStart = { tracker.resetTracking() },
                onDragCancel = { slider.release(0f, 0f, cancel = true) },
                onDragEnd = {
                    val velocity = tracker.calculateVelocity().x
                    slider.release(velocity / density, velocity / size.width)
                },
            ) { change, delta ->
                tracker.addPointerInputChange(change)
                slider.drag(delta / size.width)
            }
        },
    ) {
        for (date in listOf(slider.date, slider.target).distinct()) {
            key(date) {
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        translationX = slider.offset(date, size.width.roundToInt()).toFloat()
                    },
                ) { content(date) }
            }
        }
        if (slider.animating) {
            Box(Modifier.fillMaxSize().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            })
        }
    }
}
