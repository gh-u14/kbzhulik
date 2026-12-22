package app.kbzhulik.ui.diary

import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kbzhulik.R
import app.kbzhulik.domain.FoodLabel
import app.kbzhulik.domain.Format
import app.kbzhulik.domain.Nutrients
import app.kbzhulik.ui.common.AppCard
import app.kbzhulik.ui.common.AppIcons
import app.kbzhulik.ui.common.EntryNutrients
import app.kbzhulik.ui.common.FoodLabelRow
import app.kbzhulik.ui.theme.AppSpacing

/** В примерах нет действий с записью, нажатие получает родительский переключатель. */
@Composable
internal fun EntryCard(
    name: String,
    grams: Double,
    nutrients: Nutrients,
    compact: Boolean,
    labels: Set<FoodLabel> = emptySet(),
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    manual: Boolean = false,
    onSelect: (() -> Unit)? = null,
    isSelected: Boolean = false,
    onStatistics: (() -> Unit)? = null,
) {
    val highlight = if (isSelected) Modifier.border(
        2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.large,
    ) else Modifier
    AppCard(Modifier.fillMaxWidth().then(highlight)) {
        Box(Modifier.fillMaxWidth()) {
            val edit = if (onEdit == null) Modifier else Modifier
                .semantics { selected = isSelected }
                .combinedClickable(
                    role = Role.Button, onClick = onEdit, onLongClick = onSelect,
                    onLongClickLabel = stringResource(R.string.repeat_select),
                    hapticFeedbackEnabled = false,
                )
            Column(
                Modifier.fillMaxWidth().then(edit).padding(AppSpacing.cardPadding),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.related),
            ) {
                Row(
                    Modifier.padding(end = if (onStatistics != null) 80.dp else 32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (manual) Icon(
                        AppIcons.Hand, stringResource(R.string.manual_title), Modifier.size(AppIcons.Small),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = if (compact) 1 else Int.MAX_VALUE,
                        overflow = if (compact) TextOverflow.Ellipsis else TextOverflow.Clip,
                    )
                }
                EntryPortion(grams, labels, energy = if (compact) nutrients.kcal else null)
                if (compact) CompactMacros(nutrients) else EntryNutrients(nutrients)
            }
            val trash = @Composable {
                Icon(
                    AppIcons.Trash2,
                    modifier = Modifier.size(AppIcons.Auxiliary),
                    contentDescription = if (onDelete != null) stringResource(R.string.delete) else null,
                    tint = MaterialTheme.colorScheme.error,
                )
            }
            val corner = Modifier.align(Alignment.TopEnd).size(48.dp)
            if (onStatistics != null) {
                IconButton(
                    onClick = onStatistics,
                    modifier = Modifier.align(Alignment.TopEnd).padding(end = 48.dp).size(48.dp),
                ) {
                    Icon(
                        AppIcons.ChartColumn, stringResource(R.string.food_stats_open, name),
                        Modifier.size(AppIcons.Auxiliary), tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (isSelected) {
                Box(corner, contentAlignment = Alignment.Center) {
                    Icon(AppIcons.GoalMet, null, tint = MaterialTheme.colorScheme.primary)
                }
            } else if (onDelete != null) {
                IconButton(onClick = onDelete, modifier = corner, content = trash)
            } else if (onEdit == null) {
                Box(corner, contentAlignment = Alignment.Center) { trash() }
            }
        }
    }
}

@Composable
private fun EntryPortion(grams: Double, labels: Set<FoodLabel>, energy: Double?) {
    val style = MaterialTheme.typography.bodyMedium
    val autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = style.fontSize)
    val mass = stringResource(R.string.grams_value, Format.grams(grams))
    val calories = energy?.let { stringResource(R.string.entry_energy, Format.kcal(it)) }
    FoodLabelRow(labels, mass) { portion ->
        Text(
            buildAnnotatedString {
                append(portion)
                if (calories != null) {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(calories) }
                }
            },
            style = style,
            maxLines = 1,
            autoSize = autoSize,
        )
    }
}

@Composable
private fun CompactMacros(nutrients: Nutrients) {
    val style = MaterialTheme.typography.bodyMedium
    Text(
        stringResource(
            R.string.entry_macros,
            Format.macro(nutrients.protein),
            Format.macro(nutrients.fat),
            Format.macro(nutrients.carbs),
        ),
        style = style,
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = style.fontSize),
    )
}
