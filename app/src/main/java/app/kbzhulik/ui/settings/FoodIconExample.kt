package app.kbzhulik.ui.settings

import androidx.annotation.StringRes
import app.kbzhulik.R
import app.kbzhulik.domain.FoodLabel
import app.kbzhulik.domain.Nutrients

internal data class FoodIconExample(
    @StringRes val product: Int,
    val productPer100: Nutrients,
    @StringRes val recipe: Int,
    val recipePer100: Nutrients,
)

internal fun FoodLabel.example() = when (this) {
    FoodLabel.Protein -> FoodIconExample(
        R.string.example_chicken, Nutrients(113.0, 23.6, 1.9, 0.0),
        R.string.example_chicken_dish, Nutrients(172.0, 20.0, 8.0, 5.0),
    )
    FoodLabel.Fat -> FoodIconExample(
        R.string.example_avocado, Nutrients(160.0, 2.0, 14.7, 8.5),
        R.string.example_avocado_dish, Nutrients(143.0, 2.0, 13.0, 6.0),
    )
    FoodLabel.Carbs -> FoodIconExample(
        R.string.example_rice, Nutrients(344.0, 6.7, 0.7, 78.0),
        R.string.example_rice_dish, Nutrients(128.0, 3.0, 2.0, 24.5),
    )
    FoodLabel.LowCalorie -> FoodIconExample(
        R.string.example_cucumber, Nutrients(15.0, 0.8, 0.1, 2.8),
        R.string.example_cucumber_dish, Nutrients(45.0, 1.0, 3.0, 3.5),
    )
    FoodLabel.HighCalorie -> FoodIconExample(
        R.string.example_walnuts, Nutrients(654.0, 15.2, 65.2, 13.7),
        R.string.example_walnuts_dish, Nutrients(620.0, 14.0, 58.0, 10.5),
    )
}
