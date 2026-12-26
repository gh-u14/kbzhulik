package app.kbzhulik.domain

/** Выбор темы оформления. [System] — следовать системной теме устройства. */
enum class ThemeMode(val key: String) {
    System("system"),
    Light("light"),
    Dark("dark"),
    Amoled("amoled"),
    ;

    fun palette(systemDark: Boolean): ThemePalette = when (this) {
        System -> if (systemDark) ThemePalette.Dark else ThemePalette.Light
        Light -> ThemePalette.Light
        Dark -> ThemePalette.Dark
        Amoled -> ThemePalette.Amoled
    }

    companion object {
        val Default = System

        /** Неизвестное или отсутствующее значение даёт [Default]. */
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: Default
    }
}

enum class ThemePalette(val isDark: Boolean) {
    Light(false), Dark(true), Amoled(true)
}
