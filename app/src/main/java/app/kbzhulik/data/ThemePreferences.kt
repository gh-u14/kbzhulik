package app.kbzhulik.data

import android.content.SharedPreferences
import app.kbzhulik.domain.AccentPosition
import app.kbzhulik.domain.StatisticsPeriod
import app.kbzhulik.domain.StatisticsSelection
import app.kbzhulik.domain.ThemeMode
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class HapticEvent(val key: String) {
    Day("haptic_day"),
    Weight("haptic_weight"),
    Food("haptic_food"),
    Goal("haptic_goal"),
    Period("haptic_period"),
}

/**
 * Настройки оформления и тактильного отклика. Хранятся в `SharedPreferences`, не в базе: настройки устройства в резервную копию не входят.
 */
class ThemePreferences(private val prefs: SharedPreferences) {
    private val _haptics = MutableStateFlow(HapticEvent.entries.filter {
        prefs.getBoolean(it.key, true)
    }.toSet())
    val haptics = _haptics.asStateFlow()

    fun setHaptic(event: HapticEvent, enabled: Boolean) {
        _haptics.value = if (enabled) _haptics.value + event else _haptics.value - event
        prefs.edit().putBoolean(event.key, enabled).apply()
    }

    private val _mode = MutableStateFlow(ThemeMode.fromKey(prefs.getString(KEY, null)))
    val mode: StateFlow<ThemeMode> = _mode.asStateFlow()

    private val _portionTotals = MutableStateFlow(prefs.getBoolean(PORTION_TOTALS, true))
    val portionTotals = _portionTotals.asStateFlow()

    fun setPortionTotals(enabled: Boolean) {
        _portionTotals.value = enabled
        prefs.edit().putBoolean(PORTION_TOTALS, enabled).apply()
    }

    private val _coloredFoodLabels = MutableStateFlow(prefs.getBoolean(COLORED_FOOD_LABELS, true))
    val coloredFoodLabels = _coloredFoodLabels.asStateFlow()

    fun setColoredFoodLabels(enabled: Boolean) {
        _coloredFoodLabels.value = enabled
        prefs.edit().putBoolean(COLORED_FOOD_LABELS, enabled).apply()
    }

    private val _showFoodLabels = MutableStateFlow(prefs.getBoolean(SHOW_FOOD_LABELS, true))
    val showFoodLabels = _showFoodLabels.asStateFlow()

    fun setShowFoodLabels(enabled: Boolean) {
        _showFoodLabels.value = enabled
        prefs.edit().putBoolean(SHOW_FOOD_LABELS, enabled).apply()
    }

    fun initialStatisticsSelection(today: LocalDate): StatisticsSelection {
        val saved = prefs.getString(STATISTICS_PERIOD, null)
        val period = StatisticsPeriod.entries.firstOrNull {
            it != StatisticsPeriod.Custom && it.name == saved
        } ?: StatisticsPeriod.Month
        return StatisticsSelection(period, today)
    }

    fun setStatisticsPeriod(period: StatisticsPeriod) {
        val next = if (period == StatisticsPeriod.Custom) StatisticsPeriod.Month else period
        prefs.edit().putString(STATISTICS_PERIOD, next.name).apply()
    }

    private val _goalGradient = MutableStateFlow(prefs.getBoolean(GOAL_GRADIENT, true))
    val goalGradient = _goalGradient.asStateFlow()

    fun setGoalGradient(enabled: Boolean) {
        _goalGradient.value = enabled
        prefs.edit().putBoolean(GOAL_GRADIENT, enabled).apply()
    }

    private val _nutrientAverage = MutableStateFlow(prefs.getBoolean(NUTRIENT_AVERAGE, false))
    val nutrientAverage = _nutrientAverage.asStateFlow()

    fun setNutrientAverage(enabled: Boolean) {
        _nutrientAverage.value = enabled
        prefs.edit().putBoolean(NUTRIENT_AVERAGE, enabled).apply()
    }

    private val _goalSigns = MutableStateFlow(prefs.getBoolean(GOAL_SIGNS, true))
    val goalSigns = _goalSigns.asStateFlow()

    fun setGoalSigns(enabled: Boolean) {
        _goalSigns.value = enabled
        prefs.edit().putBoolean(GOAL_SIGNS, enabled).apply()
    }

    private val _goalLines = MutableStateFlow(prefs.getBoolean(GOAL_LINES, true))
    val goalLines = _goalLines.asStateFlow()

    fun setGoalLines(enabled: Boolean) {
        _goalLines.value = enabled
        prefs.edit().putBoolean(GOAL_LINES, enabled).apply()
    }

    private val _compactCards = MutableStateFlow(prefs.getBoolean(COMPACT_CARDS, false))
    val compactCards = _compactCards.asStateFlow()

    private val _widgetTransparency = MutableStateFlow(prefs.getInt(WIDGET_TRANSPARENCY, 0).coerceIn(0, 100))
    val widgetTransparency = _widgetTransparency.asStateFlow()

    fun setWidgetTransparency(percent: Int) {
        val value = percent.coerceIn(0, 100)
        _widgetTransparency.value = value
        prefs.edit().putInt(WIDGET_TRANSPARENCY, value).apply()
    }

    private val _accentPosition = MutableStateFlow(AccentPosition.fromKey(prefs.getString(ACCENT_POSITION, null)))
    val accentPosition = _accentPosition.asStateFlow()

    private val _coloredFoodIcons = MutableStateFlow(prefs.getBoolean(COLORED_FOOD_ICONS, true))
    val coloredFoodIcons = _coloredFoodIcons.asStateFlow()

    fun setColoredFoodIcons(enabled: Boolean) {
        _coloredFoodIcons.value = enabled
        prefs.edit().putBoolean(COLORED_FOOD_ICONS, enabled).apply()
    }

    fun setAccentPosition(position: AccentPosition) {
        _accentPosition.value = position
        prefs.edit().putString(ACCENT_POSITION, position.key).apply()
    }

    fun setCompactCards(compact: Boolean) {
        _compactCards.value = compact
        prefs.edit().putBoolean(COMPACT_CARDS, compact).apply()
    }

    fun set(mode: ThemeMode) {
        _mode.value = mode
        prefs.edit().putString(KEY, mode.key).apply()
    }

    companion object {
        const val FILE = "settings"
        private const val COLORED_FOOD_ICONS = "colored_food_icons"
        private const val WIDGET_TRANSPARENCY = "widget_background_transparency"
        private const val ACCENT_POSITION = "total_accent_position"
        private const val PORTION_TOTALS = "diary_portion_totals"
        private const val COLORED_FOOD_LABELS = "colored_food_labels"
        private const val SHOW_FOOD_LABELS = "show_food_labels"
        private const val STATISTICS_PERIOD = "statistics_period"
        private const val GOAL_GRADIENT = "statistics_goal_gradient"
        private const val NUTRIENT_AVERAGE = "statistics_nutrient_average"
        private const val GOAL_SIGNS = "diary_goal_signs"
        private const val GOAL_LINES = "diary_goal_lines"
        private const val COMPACT_CARDS = "compact_diary_cards"
        private const val KEY = "theme_mode"
    }
}
