package app.kbzhulik.data

import android.content.SharedPreferences
import app.kbzhulik.domain.AccentPosition
import app.kbzhulik.domain.ThemeMode
import app.kbzhulik.domain.StatisticsPeriod
import app.kbzhulik.domain.StatisticsSelection
import java.lang.reflect.Proxy
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ThemePreferencesTest {
    @Test
    fun restoresAmoledAndSwitchesBackToSystem() {
        val prefs = preferences()
        for (mode in listOf(ThemeMode.Amoled, ThemeMode.System)) {
            val settings = ThemePreferences(prefs)
            settings.set(mode)
            assertEquals(mode, settings.mode.value)
            assertEquals(mode, ThemePreferences(prefs).mode.value)
        }
    }

    @Test
    fun widgetBackgroundDefaultsToOpaqueAndRestoresTransparency() {
        val prefs = preferences()
        val settings = ThemePreferences(prefs)
        assertEquals(0, settings.widgetTransparency.value)
        for (percent in listOf(37, 100, 0)) {
            settings.setWidgetTransparency(percent)
            assertEquals(percent, ThemePreferences(prefs).widgetTransparency.value)
        }
    }

    private fun preferences(): SharedPreferences {
        val values = mutableMapOf<String, Any>("compact_diary_cards" to true)
        val editor = proxy<SharedPreferences.Editor> { self, name, args ->
            when (name) {
                "putInt", "putBoolean", "putString" -> self.also { values[args[0] as String] = args[1] }
                "apply" -> null
                else -> error(name)
            }
        }
        return proxy<SharedPreferences> { _, name, args ->
            when (name) {
                "getInt", "getBoolean", "getString" -> values[args[0]] ?: args[1]
                "edit" -> editor
                else -> error(name)
            }
        }
    }

    @Test
    fun standardPeriodsReopenRelativeToToday() {
        val prefs = preferences()
        val december = LocalDate.parse("2026-12-31")
        val january = december.plusDays(1)
        val settings = ThemePreferences(prefs)
        assertEquals(StatisticsPeriod.Month, settings.initialStatisticsSelection(december).period)
        for (period in StatisticsPeriod.entries.filterNot { it == StatisticsPeriod.Custom }) {
            settings.setStatisticsPeriod(period)
            assertEquals(StatisticsSelection(period, december), settings.initialStatisticsSelection(december))
            val restored = ThemePreferences(prefs).initialStatisticsSelection(january)
            assertEquals(StatisticsSelection(period, january), restored)
            assertEquals(period.dates(january), restored.dates)
        }
        settings.setStatisticsPeriod(StatisticsPeriod.Week)
        val monday = LocalDate.parse("2027-01-04")
        assertEquals(monday, ThemePreferences(prefs).initialStatisticsSelection(monday).dates.start)
    }

    @Test
    fun applyingCustomDatesReplacesLast60WithCurrentMonthOnReopen() {
        val prefs = preferences()
        val settings = ThemePreferences(prefs)
        val today = LocalDate.parse("2027-01-01")
        settings.setStatisticsPeriod(StatisticsPeriod.Last60)
        assertEquals(today.minusDays(59)..today, ThemePreferences(prefs).initialStatisticsSelection(today).dates)
        settings.setStatisticsPeriod(StatisticsPeriod.Custom)
        assertEquals(today..today.plusDays(30), ThemePreferences(prefs).initialStatisticsSelection(today).dates)
    }

    @Test
    fun labelColorIsIndependentOfVisibilityAndFoodTypeColor() {
        val prefs = preferences()
        val settings = ThemePreferences(prefs)
        assertTrue(settings.coloredFoodLabels.value)
        settings.setShowFoodLabels(false)
        for (enabled in listOf(false, true)) {
            settings.setColoredFoodLabels(enabled)
            assertEquals(enabled, settings.coloredFoodLabels.value)
            val restored = ThemePreferences(prefs)
            assertEquals(enabled, restored.coloredFoodLabels.value)
            assertEquals(false, restored.showFoodLabels.value)
            assertTrue(restored.coloredFoodIcons.value)
        }
    }

    @Test
    fun foodLabelsDefaultOnAndSurviveReopeningSettings() {
        val prefs = preferences()
        val settings = ThemePreferences(prefs)
        assertTrue(settings.showFoodLabels.value)
        for (enabled in listOf(false, true)) {
            settings.setShowFoodLabels(enabled)
            assertEquals(enabled, settings.showFoodLabels.value)
            val restored = ThemePreferences(prefs)
            assertEquals(enabled, restored.showFoodLabels.value)
            assertTrue(restored.compactCards.value)
        }
    }

    @Test
    fun gradientDefaultsOnAndRestoresIndependentlyOfAverage() {
        val prefs = preferences()
        val settings = ThemePreferences(prefs)
        assertTrue(settings.goalGradient.value)
        settings.setNutrientAverage(true)
        settings.setStatisticsPeriod(StatisticsPeriod.Week)
        for (enabled in listOf(false, true)) {
            settings.setGoalGradient(enabled)
            val restored = ThemePreferences(prefs)
            assertEquals(enabled, restored.goalGradient.value)
            assertEquals(StatisticsPeriod.Week, restored.initialStatisticsSelection(LocalDate.of(2026, 12, 1)).period)
            assertTrue(restored.nutrientAverage.value)
        }
    }

    @Test
    fun nutrientAverageDefaultsOffAndRestoresBothChoices() {
        val prefs = preferences()
        val initial = ThemePreferences(prefs)
        assertEquals(false, initial.nutrientAverage.value)
        initial.setNutrientAverage(true)
        assertTrue(initial.nutrientAverage.value)
        val restored = ThemePreferences(prefs)
        assertTrue(restored.nutrientAverage.value)
        restored.setNutrientAverage(false)
        assertEquals(false, ThemePreferences(prefs).nutrientAverage.value)
    }

    @Test
    fun bothCardStylesSurviveReopeningWithEitherForecastMode() {
        val prefs = preferences()
        for (compact in listOf(false, true)) {
            ThemePreferences(prefs).setCompactCards(compact)
            for (totals in listOf(false, true)) {
                ThemePreferences(prefs).setPortionTotals(totals)
                val restored = ThemePreferences(prefs)
                assertEquals(compact, restored.compactCards.value)
                assertEquals(totals, restored.portionTotals.value)
            }
        }
    }

    @Test
    fun portionTotalsDefaultToOnAndPersistSeparately() {
        val prefs = preferences()
        val settings = ThemePreferences(prefs)
        assertTrue(settings.portionTotals.value)
        settings.setPortionTotals(false)
        val restored = ThemePreferences(prefs)
        assertEquals(false, restored.portionTotals.value)
        assertTrue(restored.goalLines.value)
        assertTrue(restored.goalSigns.value)
    }

    @Test
    fun goalLinesPersistIndependentlyOfAccentPosition() {
        val prefs = preferences()
        val settings = ThemePreferences(prefs)
        assertTrue(settings.goalLines.value)
        assertTrue(settings.goalSigns.value)
        for (position in AccentPosition.entries) {
            settings.setAccentPosition(position)
            for (enabled in listOf(false, true)) {
                settings.setGoalLines(enabled)
                for (signs in listOf(false, true)) {
                    settings.setGoalSigns(signs)
                    val restored = ThemePreferences(prefs)
                    assertEquals(signs, restored.goalSigns.value)
                    assertEquals(enabled, restored.goalLines.value)
                    assertEquals(position, restored.accentPosition.value)
                    assertTrue(restored.coloredFoodIcons.value)
                }
            }
        }
    }

    @Test
    fun hapticsDefaultToEnabledAndPersistIndependently() {
        val prefs = preferences()
        val all = HapticEvent.entries.toSet()
        val settings = ThemePreferences(prefs)
        assertEquals(5, all.size)
        assertEquals(all, settings.haptics.value)
        for (event in all) {
            settings.setHaptic(event, false)
            assertEquals(all - event, settings.haptics.value)
            assertEquals(all - event, ThemePreferences(prefs).haptics.value)
            settings.setHaptic(event, true)
            assertEquals(all, ThemePreferences(prefs).haptics.value)
        }
        assertTrue(ThemePreferences(prefs).compactCards.value)
    }

    private inline fun <reified T> proxy(crossinline call: (Any, String, Array<out Any>) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { self, method, args ->
            call(self, method.name, args.orEmpty())
        } as T
}
