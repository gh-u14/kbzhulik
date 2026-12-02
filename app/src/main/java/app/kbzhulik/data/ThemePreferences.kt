package app.kbzhulik.data

import android.content.SharedPreferences
import app.kbzhulik.domain.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Выбранная тема. Хранится в `SharedPreferences`, не в базе: это настройка устройства, в резервную копию она не входит.
 * Значение читается один раз при создании и дальше отдаётся через [mode].
 */
class ThemePreferences(private val prefs: SharedPreferences) {
    private val _mode = MutableStateFlow(ThemeMode.fromKey(prefs.getString(KEY, null)))
    val mode: StateFlow<ThemeMode> = _mode.asStateFlow()

    fun set(mode: ThemeMode) {
        _mode.value = mode
        prefs.edit().putString(KEY, mode.key).apply()
    }

    companion object {
        const val FILE = "settings"
        private const val KEY = "theme_mode"
    }
}
