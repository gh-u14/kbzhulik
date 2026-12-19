package app.kbzhulik.ui.diary

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.kbzhulik.R
import app.kbzhulik.domain.MaxCustomStatisticsDays
import app.kbzhulik.domain.validStatisticsDates
import app.kbzhulik.ui.theme.AppSpacing
import java.time.LocalDate

private const val MillisPerDay = 86_400_000L
internal fun LocalDate.statisticsPickerMillis() = toEpochDay() * MillisPerDay
internal fun Long.statisticsPickerDate() = LocalDate.ofEpochDay(Math.floorDiv(this, MillisPerDay))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StatisticsDateRangeDialog(
    initial: ClosedRange<LocalDate>,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSelected: (ClosedRange<LocalDate>) -> Unit,
) {
    val end = minOf(initial.endInclusive, today)
    val start = initial.start.coerceIn(end.minusDays(MaxCustomStatisticsDays - 1), end)
    val selectable = remember(today) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis.statisticsPickerDate() <= today
            override fun isSelectableYear(year: Int) = year <= today.year
        }
    }
    val picker = rememberDateRangePickerState(
        initialSelectedStartDateMillis = start.statisticsPickerMillis(),
        initialSelectedEndDateMillis = end.statisticsPickerMillis(),
        initialDisplayedMonthMillis = start.statisticsPickerMillis(),
        yearRange = minOf(start.year, DatePickerDefaults.YearRange.first)..today.year,
        selectableDates = selectable,
    )
    val selectedStart = picker.selectedStartDateMillis?.statisticsPickerDate()
    val selectedEnd = picker.selectedEndDateMillis?.statisticsPickerDate()
    val valid = selectedStart != null && selectedEnd != null && validStatisticsDates(selectedStart, selectedEnd, today)
    val invalid = selectedStart != null && selectedEnd != null && !valid

    // Вертикальному календарю нужен ограниченный размер области прокрутки.
    // Полноэкранный диалог сохраняет место для календаря и кнопок даже при вводе дат.
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().imePadding()) {
                DateRangePicker(
                    state = picker,
                    modifier = Modifier.weight(1f),
                    title = {
                        Text(
                            stringResource(R.string.stats_pick_dates),
                            Modifier.padding(AppSpacing.screen).semantics { heading() },
                            style = MaterialTheme.typography.titleMedium,
                        )
                    },
                )
                Text(
                    stringResource(if (invalid) R.string.stats_date_error else R.string.stats_date_limit),
                    Modifier.padding(horizontal = AppSpacing.screen, vertical = AppSpacing.group),
                    color = if (invalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(
                    Modifier.fillMaxWidth().padding(AppSpacing.screen),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                    TextButton(
                        enabled = valid,
                        onClick = { onSelected(requireNotNull(selectedStart)..requireNotNull(selectedEnd)) },
                    ) { Text(stringResource(R.string.diary_pick_confirm)) }
                }
            }
        }
    }
}
