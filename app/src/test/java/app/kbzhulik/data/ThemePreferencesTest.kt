package app.kbzhulik.data

import android.content.SharedPreferences
import app.kbzhulik.domain.AccentPosition
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ThemePreferencesTest {
    private fun preferences(): SharedPreferences {
        val values = mutableMapOf<String, Any>("compact_diary_cards" to true)
        val editor = proxy<SharedPreferences.Editor> { self, name, args ->
            when (name) {
                "putBoolean", "putString" -> self.also { values[args[0] as String] = args[1] }
                "apply" -> null
                else -> error(name)
            }
        }
        return proxy<SharedPreferences> { _, name, args ->
            when (name) {
                "getBoolean", "getString" -> values[args[0]] ?: args[1]
                "edit" -> editor
                else -> error(name)
            }
        }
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
        for (enabled in listOf(false, true)) {
            settings.setGoalGradient(enabled)
            val restored = ThemePreferences(prefs)
            assertEquals(enabled, restored.goalGradient.value)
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
