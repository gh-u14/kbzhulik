package app.kbzhulik.ui.food

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.FoodSummary
import app.kbzhulik.ui.common.CenteredMessage
import app.kbzhulik.ui.common.ErrorWithRetry
import app.kbzhulik.ui.common.FlowScreen

/**
 * Выбор позиции. [date] — дата дневника для добавления еды; `null` — выбор другой позиции для существующей записи.
 */
@Composable
fun FoodPickerScreen(
    viewModel: FoodListViewModel,
    title: String,
    date: String?,
    onBack: () -> Unit,
    onSelect: (FoodSummary) -> Unit,
    onCreate: (query: String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.reload() }

    FlowScreen(title = title, onBack = onBack) {
        if (date != null) {
            Text(stringResource(R.string.date_line, DateKeys.formatLong(date)))
        }
        val foods = state.foods
        when {
            foods != null -> FoodSearchPanel(foods, query, { query = it }, onSelect, onCreate)
            state.failed -> ErrorWithRetry(R.string.dictionary_read_error, viewModel::reload)
            else -> CenteredMessage(stringResource(R.string.loading))
        }
    }
}
