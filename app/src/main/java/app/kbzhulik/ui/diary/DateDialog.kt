package app.kbzhulik.ui.diary

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.kbzhulik.ui.theme.LocalKbzhulikDarkTheme
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.domain.CalendarMark
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.ui.common.AppIcons
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

// Material кодирует календарную дату полуночью UTC независимо от часового пояса устройства.
private const val MillisPerDay = 86_400_000L
private fun Long.calendarDate() = LocalDate.ofEpochDay(Math.floorDiv(this, MillisPerDay))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateDialog(
    current: String,
    today: String,
    calendarMarks: (YearMonth, String) -> Flow<Map<String, CalendarMark>>,
    onStatistics: () -> Unit,
    onDismiss: () -> Unit,
    onSelected: (String) -> Unit,
) {
    val initial = requireNotNull(DateKeys.parse(current))
    val years = DatePickerDefaults.YearRange
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = initial.toEpochDay() * MillisPerDay,
        yearRange = minOf(initial.year, years.first)..maxOf(initial.year, years.last),
    )
    // During predictive Back the diary is already composed, but a dialog would steal
    // window focus and cancel the gesture. Keep the picker state outside this gate.
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    if (lifecycle != Lifecycle.State.RESUMED) return
    val selected = picker.selectedDateMillis?.calendarDate()
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(enabled = selected != null, onClick = { selected?.let { onSelected(DateKeys.format(it)) } }) {
                Text(stringResource(R.string.diary_pick_confirm))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            if (picker.displayMode == DisplayMode.Input) {
                TextButton(onClick = { picker.displayMode = DisplayMode.Picker }) {
                    Text(stringResource(R.string.calendar_days))
                }
                DatePicker(state = picker, showModeToggle = false, title = null, headline = null)
            } else {
                Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        selected?.let { DateKeys.formatLong(DateKeys.format(it)) }.orEmpty(),
                        Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    GoalStatisticsButton(onStatistics)
                    IconButton(onClick = { picker.displayMode = DisplayMode.Input }) {
                        Icon(AppIcons.NotebookPen, stringResource(R.string.calendar_input))
                    }
                }
                CalendarMonths(picker, selected, today, calendarMarks)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarMonths(
    picker: DatePickerState,
    selected: LocalDate?,
    today: String,
    calendarMarks: (YearMonth, String) -> Flow<Map<String, CalendarMark>>,
) {
    val years = picker.yearRange
    val initial = picker.displayedMonthMillis.calendarDate()
    val pager = rememberPagerState(initialPage = (initial.year - years.first) * 12 + initial.monthValue - 1) {
        years.count() * 12
    }
    fun monthAt(page: Int) = YearMonth.of(years.first + page / 12, page % 12 + 1)
    val month = monthAt(pager.currentPage)
    LaunchedEffect(month) { picker.displayedMonthMillis = month.atDay(1).toEpochDay() * MillisPerDay }
    var showYears by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val ru = Locale.forLanguageTag("ru")
    val name = month.month.getDisplayName(TextStyle.FULL_STANDALONE, ru).replaceFirstChar { it.titlecase(ru) }
    Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        val action = stringResource(if (showYears) R.string.calendar_days else R.string.calendar_year)
        TextButton(onClick = { showYears = !showYears }, modifier = Modifier.weight(1f).semantics {
            contentDescription = "$name ${month.year}, $action"
            liveRegion = LiveRegionMode.Polite
        }) { Text("$name ${month.year} ${if (showYears) "▴" else "▾"}", Modifier.clearAndSetSemantics {}) }
        if (!showYears) {
            IconButton(enabled = pager.currentPage > 0, onClick = {
                scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
            }) { Icon(AppIcons.ChevronLeft, stringResource(R.string.calendar_previous)) }
            IconButton(enabled = pager.currentPage < pager.pageCount - 1, onClick = {
                scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            }) { Icon(AppIcons.ChevronRight, stringResource(R.string.calendar_next)) }
        }
    }
    if (showYears) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            state = rememberLazyGridState((month.year - years.first - 6).coerceAtLeast(0)),
            modifier = Modifier.height(320.dp),
        ) {
            items(years.count()) { index ->
                val year = years.first + index
                TextButton(onClick = {
                    pager.requestScrollToPage(index * 12 + month.monthValue - 1)
                    showYears = false
                }, colors = if (year == month.year) ButtonDefaults.filledTonalButtonColors() else ButtonDefaults.textButtonColors()) {
                    Text(year.toString())
                }
            }
        }
    } else {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            DayOfWeek.values().forEach {
                Text(it.getDisplayName(TextStyle.SHORT, ru), Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium)
            }
        }
        HorizontalPager(state = pager) { page ->
            MonthDays(monthAt(page), selected, today, calendarMarks) { picker.selectedDateMillis = it.toEpochDay() * MillisPerDay }
        }
    }
}

@Composable
private fun MonthDays(
    month: YearMonth,
    selected: LocalDate?,
    today: String,
    calendarMarks: (YearMonth, String) -> Flow<Map<String, CalendarMark>>,
    onSelect: (LocalDate) -> Unit,
) {
    var retry by remember { mutableIntStateOf(0) }
    val dates = remember(month, today, retry, calendarMarks) {
        calendarMarks(month, today).catch<Map<String, CalendarMark>?> { emit(null) }
    }.collectAsStateWithLifecycle(initialValue = emptyMap()).value
    val offset = month.atDay(1).dayOfWeek.value - 1
    Column {
        repeat(6) { week ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { column ->
                    val day = week * 7 + column + 1 - offset
                    Box(Modifier.weight(1f).height(48.dp), contentAlignment = Alignment.Center) {
                        if (day in 1..month.lengthOfMonth()) {
                            val date = month.atDay(day)
                            val key = DateKeys.format(date)
                            CalendarDay(date, date == selected, key == today, dates?.get(key)) { onSelect(date) }
                        }
                    }
                }
            }
        }
        if (dates == null) {
            TextButton(onClick = { retry++ }) {
                Text(stringResource(R.string.calendar_error) + ". " + stringResource(R.string.retry))
            }
        }
    }
}

internal fun CalendarMark.style(lightDot: Boolean) = when (this) {
    CalendarMark.Major -> R.string.calendar_major to if (lightDot) Color(0xFFFF9999) else Color(0xFFB52030)
    CalendarMark.Minor -> R.string.calendar_minor to if (lightDot) Color(0xFFFFDA50) else Color(0xFFB68C00)
    CalendarMark.Met -> R.string.calendar_met to if (lightDot) Color(0xFF80F5A3) else Color(0xFF128043)
    CalendarMark.Unrated -> R.string.calendar_unrated to if (lightDot) Color(0xFFDDDDDD) else Color(0xFF666666)
}

@Composable
private fun CalendarDay(date: LocalDate, chosen: Boolean, today: Boolean, mark: CalendarMark?, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ink = when {
        chosen -> colors.onPrimary
        today -> colors.primary
        else -> colors.onSurface
    }
    var label = DateKeys.formatLong(DateKeys.format(date))
    if (today) label = stringResource(R.string.calendar_today, label)
    val lightDot = LocalKbzhulikDarkTheme.current != chosen
    val dot = mark?.style(lightDot)
    if (dot != null) label = stringResource(R.string.calendar_filled, label, stringResource(dot.first))
    Box(
        Modifier.fillMaxSize().clip(CircleShape)
            .selectable(chosen, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        val highlight = when {
            chosen -> Modifier.background(colors.primary, CircleShape)
            today -> Modifier.border(1.dp, colors.primary, CircleShape)
            else -> Modifier
        }
        Box(Modifier.size(40.dp).then(highlight), contentAlignment = Alignment.Center) {
            Text(date.dayOfMonth.toString(), Modifier.clearAndSetSemantics {}.heightIn(max = 26.dp),
                color = ink, style = MaterialTheme.typography.bodyMedium, maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 14.sp))
            if (dot != null) {
                Spacer(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).size(4.dp).background(dot.second, CircleShape))
            }
        }
    }
}
