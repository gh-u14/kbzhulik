package app.kbzhulik.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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

private fun FoodLabel.title() = when (this) {
    FoodLabel.Protein -> R.string.label_protein
    FoodLabel.Fat -> R.string.label_fat
    FoodLabel.Carbs -> R.string.label_carbs
    FoodLabel.LowCalorie -> R.string.label_low_calorie
    FoodLabel.HighCalorie -> R.string.label_high_calorie
}

@Composable
private fun LabelIcon(label: FoodLabel, modifier: Modifier = Modifier) {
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
        FoodLabel.HighCalorie -> NutrientAccent.Calories.color()
        FoodLabel.LowCalorie -> {
            val color = NutrientAccent.Calories.color()
            val gray = 0.213f * color.red + 0.715f * color.green + 0.072f * color.blue
            lerp(color, Color(gray, gray, gray), 0.55f)
        }
    }
    Icon(vector, null, modifier.size(AppIcons.Small), tint = tint)
}

@Composable
internal fun FoodTitle(name: String, labels: Set<FoodLabel>, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.titleSmall
    if (labels.isEmpty()) {
        Text(name, modifier, style = style)
        return
    }
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(AppSpacing.related)) {
        Text(name, Modifier.align(Alignment.CenterVertically), style = style)
        Row(Modifier.align(Alignment.CenterVertically), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (label in labels) {
                // Текст объединяется с названием и порцией в узле кликабельной карточки.
                val description = AnnotatedString(stringResource(label.title()))
                LabelIcon(label, Modifier.semantics { text = description })
            }
        }
    }
}

@Composable
internal fun FoodLabelLegend() {
    FlowRow(
        Modifier.padding(horizontal = AppSpacing.cardPadding).padding(bottom = AppSpacing.cardPadding),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.group),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.related),
    ) {
        for (label in FoodLabel.entries) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                LabelIcon(label)
                Text(stringResource(label.title()), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
