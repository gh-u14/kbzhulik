package app.kbzhulik.ui

import androidx.activity.compose.PredictiveBackHandler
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalFocusManager
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal const val DiarySection = 0
internal const val DictionarySection = 1
internal const val SettingsSection = 2

// Смещение измеряется в ширинах экрана. Положительное — палец движется вправо.
internal fun sectionOffset(section: Int, offset: Float): Float = when (section) {
    DictionarySection -> offset.coerceIn(-1f, 1f)
    SettingsSection -> offset.coerceIn(0f, 1f)
    else -> 0f
}

internal fun completeSwipe(offset: Float, velocityDp: Float): Boolean =
    if (abs(velocityDp) >= 400f) velocityDp * offset > 0f else abs(offset) >= 0.5f

@Stable
internal class SectionSlider(private val scope: CoroutineScope, initial: Int) {
    var current by mutableIntStateOf(initial)
        private set
    var target by mutableIntStateOf(initial)
        private set
    private var progress by mutableFloatStateOf(0f)
    var animating by mutableStateOf(false)
        private set
    private var dragging by mutableStateOf(false)
    val busy get() = dragging || animating
    val position get() = current + (target - current) * progress

    // При прямом переходе между крайними вкладками словарь остаётся неактивным.
    fun selectionFraction(section: Int): Float = when (section) {
        current -> 1f - progress
        target -> progress
        else -> 0f
    }

    fun select(section: Int) {
        if (busy || current == section) return
        target = section
        settle(true)
    }

    fun begin(): Boolean {
        if (busy) return false
        dragging = true
        return true
    }

    fun drag(offset: Float) {
        val distance = sectionOffset(current, offset)
        target = current - distance.sign.toInt()
        progress = abs(distance)
    }

    fun back(fraction: Float) {
        target = DiarySection
        progress = fraction.coerceIn(0f, 1f)
    }

    fun offset(section: Int, width: Int): Int {
        val step = target.compareTo(current) * width
        return (if (section == current) 0 else step) - (progress * step).roundToInt()
    }

    fun settle(commit: Boolean, speed: Float = 0f) {
        dragging = false
        animating = true
        val end = if (commit) 1f else 0f
        val remaining = abs(end - progress)
        val original = (320 * remaining / maxOf(1f, abs(speed) * 0.3f)).roundToInt().coerceAtLeast(60)
        val duration = if (progress > 0f) releaseMillis(original) else original
        scope.launch {
            try {
                if (target != current && remaining > 0f) {
                    animate(progress, end, animationSpec = tween(duration)) { value, _ -> progress = value }
                }
                if (commit) current = target
            } finally {
                progress = 0f
                target = current
                animating = false
            }
        }
    }
}

@Composable
internal fun rememberSectionSlider(): SectionSlider {
    val scope = rememberCoroutineScope()
    return rememberSaveable(saver = Saver(save = { it.current }, restore = { SectionSlider(scope, it) })) {
        SectionSlider(scope, DiarySection)
    }
}

@Composable
internal fun SectionPages(slider: SectionSlider, active: Boolean, content: @Composable (Int) -> Unit) {
    val holder = rememberSaveableStateHolder()
    val focus = LocalFocusManager.current
    PredictiveBackHandler(enabled = active && slider.current != DiarySection) { events ->
        val started = slider.begin()
        try {
            events.collect { if (started) slider.back(it.progress) }
            if (started) {
                if (slider.target != DiarySection) slider.back(0f)
                focus.clearFocus()
                slider.settle(true)
            }
        } catch (e: CancellationException) {
            if (started) slider.settle(false)
            throw e
        }
    }

    val gestures = if (!active || slider.current == DiarySection) Modifier else Modifier.pointerInput(slider.current) {
        val tracker = VelocityTracker()
        var distance = 0f
        var started = false
        detectHorizontalDragGestures(
            onDragStart = {
                started = slider.begin()
                distance = 0f
                tracker.resetTracking()
            },
            onDragCancel = { if (started) slider.settle(false) },
            onDragEnd = {
                if (started) {
                    val velocity = tracker.calculateVelocity().x
                    val commit = completeSwipe(distance, velocity / density)
                    if (commit) focus.clearFocus()
                    slider.settle(commit, velocity / size.width)
                }
            },
        ) { change, delta ->
            if (started) {
                tracker.addPointerInputChange(change)
                distance = sectionOffset(slider.current, distance + delta / size.width)
                slider.drag(distance)
            }
        }
    }
    Box(Modifier.fillMaxSize().clipToBounds().then(gestures)) {
        for (section in DiarySection..SettingsSection) {
            if (section != slider.current && section != slider.target) continue
            key(section) {
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        translationX = slider.offset(section, size.width.roundToInt()).toFloat()
                    },
                ) {
                    holder.SaveableStateProvider(section) { content(section) }
                }
            }
        }
        // Новое касание не должно открыть карточку на движущейся странице.
        if (slider.animating) {
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent().changes.forEach { it.consume() }
                    }
                },
            )
        }
    }
}
