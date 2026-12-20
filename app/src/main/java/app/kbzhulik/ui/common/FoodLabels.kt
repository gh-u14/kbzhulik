package app.kbzhulik.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.kbzhulik.R
import app.kbzhulik.domain.FoodLabel
import app.kbzhulik.ui.theme.AppSpacing
import app.kbzhulik.ui.theme.LocalColoredFoodLabels
import app.kbzhulik.ui.theme.NutrientAccent
import app.kbzhulik.ui.theme.highCalorieTint

internal fun FoodLabel.title() = when (this) {
    FoodLabel.Protein -> R.string.label_protein
    FoodLabel.Fat -> R.string.label_fat
    FoodLabel.Carbs -> R.string.label_carbs
    FoodLabel.LowCalorie -> R.string.label_low_calorie
    FoodLabel.HighCalorie -> R.string.label_high_calorie
}

@Composable
internal fun LabelIcon(label: FoodLabel, modifier: Modifier = Modifier) {
    val vector = when (label) {
        FoodLabel.Protein -> AppIcons.Protein
        FoodLabel.Fat -> AppIcons.Fat
        FoodLabel.Carbs -> AppIcons.Carbs
        FoodLabel.LowCalorie -> AppIcons.LowCalorie
        FoodLabel.HighCalorie -> AppIcons.HighCalorie
    }
    val tint = if (!LocalColoredFoodLabels.current) MaterialTheme.colorScheme.onSurfaceVariant else when (label) {
        FoodLabel.Protein -> NutrientAccent.Protein.color()
        FoodLabel.Fat -> NutrientAccent.Fat.color()
        FoodLabel.Carbs -> NutrientAccent.Carbs.color()
        FoodLabel.LowCalorie -> NutrientAccent.Calories.color()
        FoodLabel.HighCalorie -> highCalorieTint()
    }
    Icon(vector, null, modifier.size(AppIcons.Small), tint = tint)
}

@Composable
private fun FoodLabelIcon(label: FoodLabel) {
    // Текст объединяется с названием и значением в узле кликабельной карточки.
    val description = AnnotatedString(stringResource(label.title()))
    LabelIcon(label, Modifier.semantics { text = description })
}

@Composable
internal fun FoodLabelRow(labels: Set<FoodLabel>, value: String, content: @Composable (String) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.related),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (labels.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (label in labels) FoodLabelIcon(label)
            }
        }
        content(if (labels.isEmpty()) value else stringResource(R.string.food_labeled_value, value))
    }
}

@Composable
internal fun FoodLabelLegend(selected: FoodLabel, onSelect: (FoodLabel) -> Unit) {
    FlowRow(
        Modifier.padding(horizontal = AppSpacing.cardPadding).padding(bottom = AppSpacing.related),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.related),
    ) {
        for (label in FoodLabel.entries) {
            FilterChip(
                selected = label == selected,
                onClick = { onSelect(label) },
                leadingIcon = { LabelIcon(label) },
                label = { Text(stringResource(label.title())) },
            )
        }
    }
}
