package app.kbzhulik.ui.food

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.kbzhulik.R
import app.kbzhulik.data.HapticEvent
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.DecimalInput
import app.kbzhulik.domain.DiaryEntry
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.Format
import app.kbzhulik.domain.ManualMeal
import app.kbzhulik.domain.NumberKind
import app.kbzhulik.domain.ParseResult
import app.kbzhulik.ui.common.FlowScreen
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.SubmitLock
import app.kbzhulik.ui.common.addFeedback
import app.kbzhulik.ui.common.attempt
import app.kbzhulik.ui.common.haptic
import app.kbzhulik.ui.common.messageRes
import java.math.BigDecimal

internal class ManualMealViewModel(private val service: DiaryService) : ViewModel() {
    var busy by mutableStateOf(false)
        private set
    var reached by mutableStateOf<Boolean?>(null)
        private set
    var error by mutableStateOf<Int?>(null)
        private set
    private val lock = SubmitLock(viewModelScope) { busy = it }

    fun save(date: String, meal: ManualMeal, name: String, mass: Double, id: String?) {
        lock.run {
            error = null
            attempt {
                service.changeEntryAndCheckGoals(date) { service.saveManual(date, meal, name, mass, id) }
            }.onSuccess { reached = it }.onFailure { error = it.messageRes(R.string.entry_save_failed) }
        }
    }
}

private fun Double?.input() = this?.let {
    BigDecimal.valueOf(it).stripTrailingZeros().toPlainString().replace('.', ',')
}.orEmpty()

@Composable
internal fun ManualMealScreen(
    service: DiaryService,
    date: String,
    entry: DiaryEntry?,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    val vm: ManualMealViewModel = viewModel(factory = viewModelFactory { initializer { ManualMealViewModel(service) } })
    val view = LocalView.current
    LaunchedEffect(vm.reached) {
        val goal = vm.reached ?: return@LaunchedEffect
        if (entry == null) view.addFeedback(goal) else if (goal) view.haptic(HapticEvent.Goal)
        onDone()
    }
    ManualMealForm(date, entry, onBack, vm.busy || vm.reached != null, vm.error) { meal, name, mass ->
        vm.save(date, meal, name, mass, entry?.id)
    }
}

@Composable
internal fun ManualMealForm(
    date: String,
    entry: DiaryEntry?,
    onBack: () -> Unit,
    busy: Boolean,
    error: Int?,
    save: (ManualMeal, String, Double) -> Unit,
) {
    val original = entry?.manual
    var name by rememberSaveable { mutableStateOf(entry?.nameSnapshot.orEmpty()) }
    var mass by rememberSaveable { mutableStateOf(entry?.portionGrams.input()) }
    var calories by rememberSaveable { mutableStateOf(original?.kcal.input()) }
    var protein by rememberSaveable { mutableStateOf(original?.protein.input()) }
    var fat by rememberSaveable { mutableStateOf(original?.fat.input()) }
    var carbs by rememberSaveable { mutableStateOf(original?.carbs.input()) }
    var warning by rememberSaveable { mutableStateOf(false) }

    fun parse(raw: String) = (DecimalInput.parse(raw, NumberKind.NonNegative) as? ParseResult.Ok)?.value
    val meal = ManualMeal(parse(calories), parse(protein), parse(fat), parse(carbs))
    val grams = if (mass.isBlank()) 100.0 else parse(mass) ?: 0.0
    val valid = meal.validFor(grams) && listOf(calories, protein, fat, carbs).all { it.isBlank() || parse(it) != null }
    val total = meal.total.takeIf { valid }
    fun submit() = save(meal, name, grams)

    FlowScreen(
        title = stringResource(R.string.manual_title),
        onBack = onBack,
        formError = error,
        bottomBar = {
            PrimaryButton(
                stringResource(if (entry == null) R.string.portion_add else R.string.save),
                onClick = { if (meal.mismatch) warning = true else submit() },
                enabled = valid && !busy,
            )
        },
    ) {
        Text(stringResource(R.string.date_line, DateKeys.formatLong(date)))
        MealField(R.string.food_name, name, ManualMeal.DEFAULT_NAME) { name = it }
        MealField(R.string.portion_grams_label, mass, "100") { mass = it }
        Text(stringResource(R.string.manual_hint), style = MaterialTheme.typography.bodyMedium)
        MealField(R.string.manual_kcal, calories, total?.kcal?.let(Format::macro)) { calories = it }
        MealField(R.string.manual_protein, protein, total?.protein?.let(Format::macro)) { protein = it }
        MealField(R.string.manual_fat, fat, total?.fat?.let(Format::macro)) { fat = it }
        MealField(R.string.manual_carbs, carbs, total?.carbs?.let(Format::macro)) { carbs = it }
    }

    if (warning && valid) AlertDialog(
        onDismissRequest = { warning = false },
        title = { Text(stringResource(R.string.manual_warning)) },
        text = { Text(stringResource(R.string.manual_difference, meal.kcal.input(), meal.energy.input())) },
        dismissButton = { TextButton({ warning = false }) { Text(stringResource(R.string.manual_fix)) } },
        confirmButton = {
            TextButton({ warning = false; submit() }) { Text(stringResource(R.string.save)) }
        },
    )
}

@Composable
private fun MealField(label: Int, raw: String, hint: String?, change: (String) -> Unit) {
    val name = label == R.string.food_name
    val kind = if (label == R.string.portion_grams_label) NumberKind.Positive else NumberKind.NonNegative
    val error = if (name || raw.isBlank()) null else (DecimalInput.parse(raw, kind) as? ParseResult.Error)?.error
    // Отдельная подпись оставляет подсказку видимой и без фокуса.
    androidx.compose.foundation.layout.Column {
        val caption = stringResource(label)
        Text(caption, style = MaterialTheme.typography.labelLarge)
        OutlinedTextField(
            value = raw, onValueChange = change,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = caption },
            singleLine = true, shape = MaterialTheme.shapes.medium,
            placeholder = { Text(hint.orEmpty(), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)) },
            isError = error != null,
            supportingText = error?.let { { Text(stringResource(it.messageRes())) } },
            keyboardOptions = KeyboardOptions(
                keyboardType = if (name) KeyboardType.Text else KeyboardType.Decimal,
                imeAction = if (label == R.string.manual_carbs) ImeAction.Done else ImeAction.Next,
            ),
        )
    }
}
