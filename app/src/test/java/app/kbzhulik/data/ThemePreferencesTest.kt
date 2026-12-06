package app.kbzhulik.data

import android.content.SharedPreferences
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ThemePreferencesTest {
    @Test
    fun hapticsDefaultToEnabledAndPersistIndependently() {
        val values = mutableMapOf<String, Any>("compact_diary_cards" to true)
        val editor = proxy<SharedPreferences.Editor> { self, name, args ->
            when (name) {
                "putBoolean" -> self.also { values[args[0] as String] = args[1] }
                "apply" -> null
                else -> error(name)
            }
        }
        val prefs = proxy<SharedPreferences> { _, name, args ->
            when (name) {
                "getBoolean", "getString" -> values[args[0]] ?: args[1]
                "edit" -> editor
                else -> error(name)
            }
        }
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
