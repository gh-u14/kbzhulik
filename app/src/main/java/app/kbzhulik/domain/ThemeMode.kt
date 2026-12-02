package app.kbzhulik.domain

/** Выбор темы оформления. [System] — следовать системной теме устройства. */
enum class ThemeMode(val key: String) {
    System("system"),
    Light("light"),
    Dark("dark"),
    ;

    /** Нужна ли тёмная тема при текущей системной настройке [systemDark]. */
    fun isDark(systemDark: Boolean): Boolean = when (this) {
        System -> systemDark
        Light -> false
        Dark -> true
    }

    companion object {
        val Default = System

        /** Неизвестное или отсутствующее значение даёт [Default]. */
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: Default
    }
}
