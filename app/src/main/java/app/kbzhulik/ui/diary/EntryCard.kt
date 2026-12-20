package app.kbzhulik.ui.diary

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import app.kbzhulik.ui.common.FoodLabelIcon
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
) {
    val portion = stringResource(R.string.grams_value, Format.grams(grams))
    AppCard(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth()) {
            val edit = if (onEdit == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onEdit)
            Column(
                Modifier.fillMaxWidth().then(edit).padding(AppSpacing.cardPadding),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.related),
            ) {
                Text(
                    name,
                    Modifier.padding(end = 32.dp),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = if (compact) 1 else Int.MAX_VALUE,
                    overflow = if (compact) TextOverflow.Ellipsis else TextOverflow.Clip,
                )
                if (compact) {
                    CompactNutrition(portion, nutrients, labels)
                } else {
                    Text(portion, style = MaterialTheme.typography.bodyMedium)
                    EntryNutrients(nutrients, labels)
                }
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
            if (onDelete != null) {
                IconButton(onClick = onDelete, modifier = corner, content = trash)
            } else {
                Box(corner, contentAlignment = Alignment.Center) { trash() }
            }
        }
    }
}

@Composable
private fun CompactNutrition(portion: String, nutrients: Nutrients, labels: Set<FoodLabel>) {
    val style = MaterialTheme.typography.bodyMedium
    val autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = style.fontSize)
    val energy = stringResource(R.string.entry_energy, Format.kcal(nutrients.kcal))
    Row(
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.related),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (labels.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (label in labels) FoodLabelIcon(label)
            }
        }
        Text(
            buildAnnotatedString {
                append(portion)
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(energy) }
            },
            style = style,
            maxLines = 1,
            autoSize = autoSize,
        )
    }
    Text(
        stringResource(
            R.string.entry_macros,
            Format.macro(nutrients.protein),
            Format.macro(nutrients.fat),
            Format.macro(nutrients.carbs),
        ),
        style = style,
        maxLines = 1,
        autoSize = autoSize,
    )
}
