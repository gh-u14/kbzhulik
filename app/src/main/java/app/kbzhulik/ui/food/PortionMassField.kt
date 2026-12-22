package app.kbzhulik.ui.food

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import app.kbzhulik.R
import app.kbzhulik.domain.Format
import app.kbzhulik.domain.ParseResult
import app.kbzhulik.domain.PortionCalculation
import app.kbzhulik.ui.common.AppIcons
import app.kbzhulik.ui.common.messageRes
import java.math.BigDecimal

@Composable
internal fun PortionMassField(
    grams: String,
    error: Int?,
    suggestion: String?,
    onGrams: (String) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    var editor by remember { mutableStateOf(TextFieldValue()) }
    val field = if (editor.text == grams) editor else TextFieldValue(grams, TextRange(grams.length))
    fun change(next: TextFieldValue) {
        editor = next
        if (next.text != grams) onGrams(next.text)
    }

    val parsed = remember(grams) { PortionCalculation.parse(grams) }
    val result = (parsed as? ParseResult.Ok)?.value
    val hasOperator = grams.any { it in "+-−×÷*/" }
    val message = when {
        error != null -> stringResource(error)
        hasOperator && result != null -> stringResource(R.string.portion_result, Format.inputNumber(result))
        else -> null
    }
    var calculationError by remember(grams) { mutableStateOf<Int?>(null) }
    OutlinedTextField(
        value = field,
        onValueChange = ::change,
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        label = { Text(stringResource(R.string.portion_grams_label)) },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
        isError = error != null || calculationError != null,
        supportingText = if (calculationError != null || message != null) {
            { Text(calculationError?.let { stringResource(it) } ?: message.orEmpty()) }
        } else null,
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (grams.isEmpty() && suggestion != null) {
                    FilledTonalButton(
                        onClick = { change(TextFieldValue(suggestion, TextRange(suggestion.length))) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(stringResource(R.string.grams_value, suggestion), maxLines = 1)
                    }
                }
                IconToggleButton(checked = expanded, onCheckedChange = {
                    expanded = it
                    if (it) focus.requestFocus()
                }) {
                    Icon(AppIcons.Calculator, stringResource(R.string.portion_calculator))
                }
            }
        },
    )
    if (expanded) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (key in "+−×÷=") {
                FilledTonalButton(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(0.dp),
                    onClick = {
                        focus.requestFocus()
                        if (key != '=') {
                            val start = field.selection.min
                            val text = grams.replaceRange(start, field.selection.max, key.toString())
                            change(TextFieldValue(text, TextRange(start + 1)))
                        } else when (parsed) {
                            is ParseResult.Error -> calculationError = parsed.error.messageRes()
                            is ParseResult.Ok -> {
                                val text = BigDecimal.valueOf(parsed.value).stripTrailingZeros()
                                    .toPlainString().replace('.', ',')
                                change(TextFieldValue(text, TextRange(text.length)))
                            }
                        }
                    },
                ) {
                    Text(key.toString(), style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}
