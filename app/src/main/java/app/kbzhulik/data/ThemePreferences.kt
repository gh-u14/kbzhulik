package app.kbzhulik.data

import android.content.SharedPreferences
import app.kbzhulik.domain.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Тема и вид карточек. Хранятся в `SharedPreferences`, не в базе: настройки устройства в резервную копию не входят.
 */
class ThemePreferences(private val prefs: SharedPreferences) {
    private val _mode = MutableStateFlow(ThemeMode.fromKey(prefs.getString(KEY, null)))
    val mode: StateFlow<ThemeMode> = _mode.asStateFlow()

    private val _compactCards = MutableStateFlow(prefs.getBoolean(COMPACT_CARDS, false))
    val compactCards = _compactCards.asStateFlow()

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
        private const val COMPACT_CARDS = "compact_diary_cards"
        private const val KEY = "theme_mode"
    }
}
