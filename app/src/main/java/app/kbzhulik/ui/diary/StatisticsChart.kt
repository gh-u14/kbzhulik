package app.kbzhulik.ui.diary

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerEventPass
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kbzhulik.R
import app.kbzhulik.domain.*
import app.kbzhulik.ui.common.AppCard
import app.kbzhulik.ui.common.AppIcons
import app.kbzhulik.ui.theme.AppSpacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal fun StatisticsMetric?.axisLabel(value: Double) =
    if (this == StatisticsMetric.Weight) Format.macro(value) else Format.kcal(value)

internal data class ChartScale(val center: Double, val halfSpan: Double) {
    val ticks = listOf(center + halfSpan, center, center - halfSpan)
    fun fraction(value: Double) = 0.5 + (value - center) / (2 * halfSpan)
}

internal data class ChartBar(
    val date: LocalDate,
    val value: Double?,
    val goal: GoalCondition?,
    val mixed: Boolean,
    val rollingKg: Double? = null,
)

internal fun chartIndex(x: Float, width: Int, count: Int) =
    (x / width.coerceAtLeast(1) * count).toInt().coerceIn(0, count - 1)

@Composable
private fun IntervalTabs(interval: StatisticsInterval, onInterval: (StatisticsInterval) -> Unit) {
    StatisticsTabs(StatisticsInterval.entries, interval, onInterval) { option ->
        when (option) {
            StatisticsInterval.Day -> R.string.stats_day
            StatisticsInterval.Week -> R.string.stats_week
            StatisticsInterval.Month -> R.string.stats_month
        }
    }
}

@Composable
internal fun <T> StatisticsTabs(options: List<T>, current: T, onSelect: (T) -> Unit, label: (T) -> Int) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
    val style = MaterialTheme.typography.labelLarge
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup().background(colors.surfaceContainerHighest)) {
        options.forEach { option ->
            val selected = option == current
            Box(
                Modifier.weight(1f).fillMaxHeight().heightIn(min = 36.dp)
                    .then(if (selected) Modifier.background(colors.surfaceContainer, shape) else Modifier)
                    .selectable(
                        selected = selected,
                        interactionSource = null,
                        indication = null,
                        role = Role.Tab,
                    ) {
                        if (!selected) onSelect(option)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(label(option)), Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    color = if (selected) colors.primary else colors.onSurfaceVariant,
                    style = style, maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = style.fontSize),
                )
                if (selected) {
                    Spacer(Modifier.align(Alignment.TopCenter).width(32.dp).height(3.dp)
                        .background(colors.primary, MaterialTheme.shapes.small))
                }
            }
        }
    }
}

@Composable
internal fun StatisticsChart(
    data: DiaryStatistics,
    metric: StatisticsMetric,
    exactDayLabels: Boolean,
    index: Int,
    goalGradient: Boolean,
    showLine: Boolean,
    onLineChange: (Boolean) -> Unit,
    weightLine: WeightLine,
    onWeightLine: (WeightLine) -> Unit,
    viewport: ChartViewport,
    first: Int,
    scroll: (Int) -> Unit,
    resize: (Int) -> Unit,
    pick: (Int) -> Unit,
    open: (ClosedRange<LocalDate>) -> Unit,
    onInterval: (StatisticsInterval) -> Unit,
) {
    val bars = remember(data, metric, weightLine) { data.bars(metric, weightLine == WeightLine.Rolling) }
    val trend = remember(metric, bars, weightLine) {
        if (metric == StatisticsMetric.Weight && weightLine == WeightLine.Trend) bars.weightTrend() else null
    }
    val bar = bars[index]
    val unit = stringResource(metric.unit)
    val dates = data.points[index].dates
    val singleDay = dates.start == dates.endInclusive
    val action = stringResource(if (singleDay) R.string.stats_open_day else R.string.stats_open_interval)
    AppCard(Modifier.fillMaxWidth()) {
        IntervalTabs(data.interval, onInterval)
        Column(Modifier.padding(AppSpacing.cardPadding)) {
            val weight = metric == StatisticsMetric.Weight
            val average = if (showLine && !weight) metric.average(data) else null
            if (weight) {
                WeightLineSelector(data.interval, weightLine, onWeightLine)
            } else {
                Row(
                    Modifier.fillMaxWidth().toggleable(showLine, role = Role.Switch, onValueChange = onLineChange)
                        .heightIn(min = 48.dp),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.group),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.stats_average),
                        Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                    )
                    if (average != null) {
                        Text(
                            stringResource(R.string.stats_value, metric.format(average), unit),
                            color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Switch(checked = showLine, onCheckedChange = null)
                }
            }
            val hint = when {
                !weight -> null
                data.interval != StatisticsInterval.Day -> R.string.stats_rolling_days
                weightLine == WeightLine.Rolling && bars.none { it.rollingKg != null } -> R.string.stats_rolling_hint
                else -> null
            }
            if (hint != null) {
                Text(stringResource(hint), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (weight && weightLine == WeightLine.Trend && trend == null) {
                Text(
                    stringResource(R.string.stats_trend_hint), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ChartRangeControl(viewport, first, resize) { data.points[it].dates }
            Spacer(Modifier.height(AppSpacing.group))
            Plot(
                bars, metric, index, data.interval, exactDayLabels, trend,
                average, goalGradient, viewport, first, scroll, pick,
            )
            if (metric.nutrient != null && bars.any { it.value == 0.0 }) {
                Text(
                    stringResource(R.string.stats_zero_hint), Modifier.padding(top = AppSpacing.group),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(enabled = index > 0, onClick = { pick(index - 1) }) {
                    Icon(AppIcons.ChevronLeft, stringResource(R.string.stats_prev_point))
                }
                Column(
                    Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }.clickable(
                        enabled = bar.date.year in 0..9999, role = Role.Button, onClickLabel = action,
                    ) { open(dates) }.padding(vertical = AppSpacing.group),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        when {
                            singleDay -> DateKeys.formatLong(bar.date.toString())
                            dates == StatisticsPeriod.Month.dates(bar.date) -> bar.date.monthCaption()
                            else -> dates.summaryDates()
                        },
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center,
                    )
                    val value = bar.value?.let { stringResource(R.string.stats_value, metric.format(it), unit) }
                        ?: stringResource(R.string.stats_no_value)
                    val rolling = weight && weightLine == WeightLine.Rolling
                    Text(
                        if (rolling) stringResource(R.string.stats_measured_value, value) else value,
                        style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                    )
                    if (rolling) {
                        val mean = bar.rollingKg?.let { stringResource(R.string.stats_value, metric.format(it), unit) }
                            ?: stringResource(R.string.stats_insufficient)
                        Text(stringResource(R.string.stats_rolling_value, mean), color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    }
                    if (data.interval != StatisticsInterval.Day) {
                        val point = data.points[index]
                        Text(
                            stringResource(
                                R.string.stats_samples,
                                stringResource(if (weight) R.string.stats_count else R.string.stats_food_count),
                                if (weight) point.measurements else point.foodDays,
                            ),
                            style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                        )
                    }
                    if (metric.nutrient != null) Text(
                        goalCaption(bar, unit), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                    )
                }
                IconButton(enabled = index < bars.lastIndex, onClick = { pick(index + 1) }) {
                    Icon(AppIcons.ChevronRight, stringResource(R.string.stats_next_point))
                }
            }
        }
    }
}

internal enum class WeightLine(val label: Int) {
    None(R.string.stats_no_line), Trend(R.string.stats_trend), Rolling(R.string.stats_rolling);

    fun forInterval(interval: StatisticsInterval, grouped: WeightLine) =
        if (this == Rolling && interval != StatisticsInterval.Day) grouped else this
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WeightLineSelector(interval: StatisticsInterval, selected: WeightLine, select: (WeightLine) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.Center) {
        for (line in WeightLine.entries) {
            if (line == WeightLine.Rolling && interval != StatisticsInterval.Day) continue
            val label = stringResource(line.label)
            val active = selected == line
            val icon = when (line) {
                WeightLine.None -> AppIcons.WeightPoints
                WeightLine.Trend -> AppIcons.WeightTrend
                WeightLine.Rolling -> AppIcons.WeightRolling
            }
            TooltipBox(
                positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
                tooltip = { PlainTooltip { Text(label) } },
                state = rememberTooltipState(),
            ) {
                Box(
                    Modifier.size(48.dp).clip(MaterialTheme.shapes.extraLarge)
                        .selectable(active, role = Role.RadioButton) { select(line) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (active) {
                        Spacer(Modifier.size(40.dp).background(colors.primary, MaterialTheme.shapes.extraLarge))
                    }
                    Icon(icon, label, tint = if (active) colors.onPrimary else colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
internal fun ChartRangeControl(
    viewport: ChartViewport,
    first: Int,
    resize: (Int) -> Unit,
    dates: (Int) -> ClosedRange<LocalDate>,
) {
    if (viewport.limit > 1) {
        var expanded by remember { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(stringResource(R.string.stats_visible, viewport.count))
            }
            if (viewport.count < viewport.total) {
                val from = dates(first).start
                val to = dates(first + viewport.count - 1).endInclusive
                Text(
                    (from..to).summaryDates(), Modifier.weight(1f), textAlign = TextAlign.End,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (expanded) {
            Slider(
                value = viewport.count.toFloat(),
                onValueChange = { resize(it.roundToInt()) },
                valueRange = 1f..viewport.limit.toFloat(),
                steps = viewport.limit - 2,
            )
        }
    }
}

// A null metric represents food mass in grams, drawn as bars like nutrients.
@Composable
internal fun Plot(
    bars: List<ChartBar>,
    metric: StatisticsMetric?,
    selected: Int,
    interval: StatisticsInterval,
    exactDayLabels: Boolean,
    trend: WeightTrend?,
    average: Double?,
    goalGradient: Boolean,
    viewport: ChartViewport,
    first: Int,
    scroll: (Int) -> Unit,
    pick: (Int) -> Unit,
) {
    val onPick by rememberUpdatedState(pick)
    val onScroll by rememberUpdatedState(scroll)
    val start by rememberUpdatedState(first)
    var dragging by remember(viewport, interval) { mutableStateOf<Float?>(null) }
    val gestures = Modifier
        .testTag("statisticsPlot")
        .pointerInput(viewport, interval) {
            awaitEachGesture {
                val down = awaitFirstDown()
                var previous = down.position
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.singleOrNull() ?: break
                        if (change.isConsumed || change.id != down.id) break
                        val movement = change.position - down.position
                        if (dragging == null && movement.getDistance() > viewConfiguration.touchSlop) {
                            if (abs(movement.y) >= abs(movement.x)) break
                            dragging = start.toFloat()
                        }
                        val position = dragging
                        if (position != null) {
                            // Даже на краю ряда свайп по графику не листает период.
                            change.consume()
                            dragging = viewport.scroll(position, change.position.x - previous.x, size.width)
                            previous = change.position
                        }
                        if (!change.pressed) {
                            change.consume()
                            val offset = dragging
                            if (offset == null) onPick(viewport.index(start, down.position.x, size.width))
                            else onScroll(offset.roundToInt())
                            break
                        }
                        if (position == null && awaitPointerEvent(PointerEventPass.Final).changes.any { it.isConsumed }) break
                    }
                } finally {
                    dragging = null
                }
            }
        }
    PlotCanvas(
        bars, metric, selected, interval, exactDayLabels, trend, average, goalGradient,
        viewport, offset = { dragging ?: first.toFloat() }, modifier = gestures,
    )
}

internal val goalExampleBars = run {
    val goal = GoalCondition(GoalMode.Maximum, upper = 2000.0)
    val start = LocalDate.of(2026, 12, 1)
    listOf(1450, 2250, 1750, 2600, 1300, 1850, 2350).mapIndexed { index, kcal ->
        ChartBar(start.plusDays(index.toLong()), kcal.toDouble(), goal, mixed = false)
    }
}

@Composable
internal fun GoalLinePreview(gradient: Boolean) {
    val bars = goalExampleBars
    Text(
        stringResource(R.string.stats_goal_example, goalCaption(bars.first(), stringResource(R.string.total_kcal))),
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    PlotCanvas(
        bars, StatisticsMetric.Calories, index = null, interval = StatisticsInterval.Day,
        exactDayLabels = false, trend = null, average = null, goalGradient = gradient,
        viewport = ChartViewport(bars.size, bars.size), offset = { 0f },
    )
}

@Composable
private fun PlotCanvas(
    bars: List<ChartBar>,
    metric: StatisticsMetric?,
    index: Int?,
    interval: StatisticsInterval,
    exactDayLabels: Boolean,
    trend: WeightTrend?,
    average: Double?,
    goalGradient: Boolean,
    viewport: ChartViewport,
    offset: () -> Float,
    modifier: Modifier = Modifier,
) {
    val accent = metric?.accent?.color() ?: MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val style = MaterialTheme.typography.labelSmall.copy(color = ink)
    val measurer = rememberTextMeasurer()
    val labels = remember(bars, interval, exactDayLabels, style, measurer) {
        val dayMonth = DateTimeFormatter.ofPattern("dd.MM")
        bars.map {
            val label = when {
                interval == StatisticsInterval.Month -> it.date.monthValue.toString()
                exactDayLabels || interval == StatisticsInterval.Week -> it.date.format(dayMonth)
                else -> it.date.dayOfMonth.toString()
            }
            measurer.measure(label, style)
        }
    }
    val lineColor = MaterialTheme.colorScheme.error
    // Ширина поля постоянна при прокрутке, иначе меняется и шаг жеста.
    val gutterWidth = remember(metric, bars, trend, goalGradient, average, measurer, style) {
        val full = if (metric == StatisticsMetric.Weight) bars.weightScale(trend)
            else bars.nutrientScale(goalGradient, average)
        full?.ticks?.maxOf { measurer.measure(metric.axisLabel(it), style).size.width } ?: 0
    }
    val gutter = with(LocalDensity.current) { gutterWidth.toDp() + 6.dp }
    Canvas(Modifier.fillMaxWidth().height(192.dp).padding(start = gutter).then(modifier)) {
        val offset = offset()
        val selected = index ?: -1
        val range = viewport.visible(offset)
        val visible = bars.subList(range.first, range.last + 1)
        val scale = if (metric == StatisticsMetric.Weight) {
            bars.visibleWeightScale(viewport, offset, trend)
        } else {
            visible.nutrientScale(goalGradient, average)
        }
        val ticks = scale?.ticks.orEmpty().map { measurer.measure(metric.axisLabel(it), style) }
        val slot = size.width / viewport.count
        val bottom = size.height - labels.maxOf { it.size.height } - 8.dp.toPx()
        val top = maxOf(8.dp.toPx(), (ticks.firstOrNull()?.size?.height ?: 0) / 2f)
        ticks.forEachIndexed { i, label ->
            val y = top + (bottom - top) * i / 2f
            if (i < ticks.lastIndex) {
                drawLine(ink.copy(alpha = 0.2f), Offset(0f, y), Offset(size.width, y))
            }
            drawText(label, topLeft = Offset(-label.size.width - 6.dp.toPx(), y - label.size.height / 2f))
        }
        drawLine(ink.copy(alpha = 0.28f), Offset(0f, bottom), Offset(size.width, bottom))
        clipRect {
            if (index != null) translate(left = -offset * slot) {
                drawRect(accent.copy(alpha = 0.14f), Offset(selected * slot, 0f), Size(slot, bottom))
            }
            if (scale != null && metric != StatisticsMetric.Weight) {
                translate(left = (range.first - offset) * slot) {
                    drawNutrients(visible, selected - range.first, slot, top, bottom, accent, ink,
                        scale, average, lineColor, goalGradient)
                }
            } else if (scale != null) {
                clipRect(top = top, bottom = bottom) {
                    translate(left = -offset * slot) {
                        drawWeight(bars, selected, slot, top, bottom, accent, scale, trend, lineColor)
                    }
                }
            }
        }
        var next = 0f
        val firstLabel = offset.roundToInt()
        for (i in firstLabel until firstLabel + viewport.count) {
            val label = labels[i]
            val x = ((i - offset + 0.5f) * slot - label.size.width / 2f)
                .coerceIn(0f, (size.width - label.size.width).coerceAtLeast(0f))
            if (x >= next) {
                drawText(label, topLeft = Offset(x, bottom + 8.dp.toPx()))
                next = x + label.size.width + 6.dp.toPx()
            }
        }
    }
}
