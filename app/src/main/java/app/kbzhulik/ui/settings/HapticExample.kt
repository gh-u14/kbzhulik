package app.kbzhulik.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.kbzhulik.R
import app.kbzhulik.data.HapticEvent
import app.kbzhulik.ui.common.AppIcons
import app.kbzhulik.ui.common.SecondaryButton
import app.kbzhulik.ui.common.haptic
import app.kbzhulik.ui.diary.NumberWheel
import app.kbzhulik.ui.theme.AppSpacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

@Composable
internal fun HapticExample(event: HapticEvent) {
    val view = LocalView.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = AppSpacing.cardPadding).padding(bottom = AppSpacing.cardPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.group),
    ) {
        when (event) {
            HapticEvent.Day -> DayExample { view.haptic(event) }
            HapticEvent.Weight -> {
                // Само колесо подаёт сигнал при смене центрального значения.
                var whole by remember { mutableIntStateOf(70) }
                NumberWheel(
                    label = stringResource(R.string.haptics_scroll),
                    values = remember { (50..90).toList() },
                    selected = whole,
                    onSelected = { whole = it },
                    listState = remember { LazyListState(20) },
                    visibleRows = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            HapticEvent.Food -> {
                var count by remember { mutableIntStateOf(0) }
                Text(stringResource(R.string.haptics_portion))
                SecondaryButton(stringResource(R.string.portion_add), {
                    count++
                    view.haptic(event)
                })
                Text(stringResource(R.string.haptics_added, count), style = MaterialTheme.typography.bodyMedium)
            }
            HapticEvent.Goal -> {
                var reached by remember { mutableStateOf(false) }
                val progress by animateFloatAsState(if (reached) 1f else .95f)
                Text(stringResource(R.string.stats_macro_percent, if (reached) "100" else "95"))
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                SecondaryButton(stringResource(if (reached) R.string.haptics_reset else R.string.haptics_fill), {
                    reached = !reached
                    if (reached) view.haptic(event)
                })
            }
            HapticEvent.Period -> PeriodExample { view.haptic(event) }
        }
    }
}

@Composable
private fun DayExample(onChange: () -> Unit) {
    val today = remember { LocalDate.now() }
    val format = remember { DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("ru")) }
    val pager = remember { PagerState(currentPage = 365, pageCount = { 731 }) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.drop(1).collect { onChange() }
    }
    Text(stringResource(R.string.haptics_swipe), style = MaterialTheme.typography.labelLarge)
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            enabled = pager.canScrollBackward,
            onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
        ) { Icon(AppIcons.ChevronLeft, stringResource(R.string.diary_prev_day)) }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            Text(
                today.plusDays(page - 365L).format(format),
                Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
            )
        }
        IconButton(
            enabled = pager.canScrollForward,
            onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
        ) { Icon(AppIcons.ChevronRight, stringResource(R.string.diary_next_day)) }
    }
}

private val sampleDays = listOf(
    48, 41, 54, 35, 44, 49, 39, 58, 52, 43, 40, 50, 37, 45, 59,
    42, 44, 38, 51, 57, 48, 46, 41, 52, 39, 57, 43, 48, 56, 46,
)

@Composable
private fun PeriodExample(onChange: () -> Unit) {
    var days by remember { mutableIntStateOf(7) }
    Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
        for (period in listOf(7, 30)) {
            FilterChip(
                selected = days == period,
                onClick = {
                    if (days != period) {
                        days = period
                        onChange()
                    }
                },
                label = { Text(stringResource(R.string.haptics_days, period)) },
            )
        }
    }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        sampleDays.takeLast(days).forEach { value ->
            Box(Modifier.weight(1f).height(value.dp).background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small))
        }
    }
}
