package app.kbzhulik.ui.diary

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.kbzhulik.R
import app.kbzhulik.data.HapticEvent
import app.kbzhulik.ui.common.haptic
import app.kbzhulik.domain.BodyWeight
import app.kbzhulik.domain.WeightParts
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.theme.AppSpacing
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeightPickerSheet(
    initial: WeightParts,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit,
) {
    var whole by rememberSaveable { mutableIntStateOf(initial.whole) }
    var tenth by rememberSaveable { mutableIntStateOf(initial.tenth) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = AppSpacing.screen).padding(bottom = AppSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.group),
        ) {
            Text(
                stringResource(R.string.weight_label),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.fillMaxWidth().semantics { heading() },
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.weight_value, whole, tenth),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                NumberWheel(
                    label = stringResource(R.string.weight_whole),
                    values = wholes,
                    selected = whole,
                    onSelected = { whole = it },
                    modifier = Modifier.width(128.dp),
                )
                val labelHeight = with(LocalDensity.current) { MaterialTheme.typography.labelLarge.lineHeight.toDp() }
                Box(
                    Modifier.padding(start = AppSpacing.group, end = AppSpacing.group, top = labelHeight).height(ItemHeight * VISIBLE_ROWS),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.weight_separator), style = MaterialTheme.typography.headlineSmall)
                }
                NumberWheel(
                    label = stringResource(R.string.weight_tenth),
                    values = tenths,
                    selected = tenth,
                    onSelected = { tenth = it },
                    modifier = Modifier.width(128.dp),
                )
            }
            PrimaryButton(
                stringResource(R.string.weight_done),
                onClick = { onConfirm(WeightParts(whole, tenth).kg) },
            )
        }
    }
}

@Composable
internal fun NumberWheel(
    label: String,
    values: List<Int>,
    selected: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    visibleRows: Int = VISIBLE_ROWS,
    listState: LazyListState = rememberLazyListState(values.indexOf(selected).coerceAtLeast(0)),
) {
    val selectedIndex = values.indexOf(selected).coerceAtLeast(0)
    val fling = rememberSnapFlingBehavior(lazyListState = listState)
    val itemHeightPx = with(LocalDensity.current) { ItemHeight.toPx() }
    val scope = rememberCoroutineScope()
    val increase = stringResource(R.string.weight_increase)
    val decrease = stringResource(R.string.weight_decrease)
    val centered by remember(itemHeightPx) {
        derivedStateOf {
            val extra = if (listState.firstVisibleItemScrollOffset > itemHeightPx / 2) 1 else 0
            (listState.firstVisibleItemIndex + extra).coerceIn(0, values.lastIndex)
        }
    }
    val view = LocalView.current
    LaunchedEffect(listState, itemHeightPx) {
        var first = true
        snapshotFlow { centered }.collect { index ->
            onSelected(values[index])
            if (!first) view.haptic(HapticEvent.Weight)
            first = false
        }
    }
    val fade = MaterialTheme.colorScheme.surfaceContainerLow
    Column(
        modifier.semantics(mergeDescendants = true) {
            stateDescription = selected.toString()
            customActions = listOf(
                CustomAccessibilityAction(increase) {
                    val next = selectedIndex + 1
                    if (next > values.lastIndex) false
                    else {
                        onSelected(values[next])
                        scope.launch { listState.animateScrollToItem(next) }
                        true
                    }
                },
                CustomAccessibilityAction(decrease) {
                    val previous = selectedIndex - 1
                    if (previous < 0) false
                    else {
                        onSelected(values[previous])
                        scope.launch { listState.animateScrollToItem(previous) }
                        true
                    }
                },
            )
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(ItemHeight * visibleRows)
                .drawWithContent {
                    drawContent()
                    val band = size.height * (visibleRows / 2) / visibleRows
                    drawRect(
                        brush = Brush.verticalGradient(listOf(fade, Color.Transparent), endY = band),
                        size = Size(size.width, band),
                    )
                    drawRect(
                        brush = Brush.verticalGradient(listOf(Color.Transparent, fade), startY = size.height - band),
                        topLeft = Offset(0f, size.height - band),
                        size = Size(size.width, band),
                    )
                },
        ) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(ItemHeight)
                    .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.small),
            )
            LazyColumn(
                state = listState,
                flingBehavior = fling,
                horizontalAlignment = Alignment.CenterHorizontally,
                contentPadding = PaddingValues(vertical = ItemHeight * (visibleRows / 2)),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(values.size) { index ->
                    val value = values[index]
                    val chosen = index == centered
                    Box(
                        Modifier.fillMaxWidth().height(ItemHeight).clearAndSetSemantics {},
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            value.toString(),
                            style = if (chosen) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.bodyLarge,
                            color = if (chosen) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
    }
}

private val wholes = (BodyWeight.MIN_WHOLE..BodyWeight.MAX_WHOLE).toList()
private val tenths = (0..9).toList()
private val ItemHeight = 48.dp
private const val VISIBLE_ROWS = 5
