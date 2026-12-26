package app.kbzhulik.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import app.kbzhulik.R

enum class IconDrawing { Green, Dark, Glass }

enum class IconBackground(val color: Int, val label: Int) {
    White(R.color.launcher_white_background, R.string.launcher_white),
    Graphite(R.color.launcher_dark_background, R.string.launcher_graphite),
    Black(R.color.launcher_black_background, R.string.launcher_black),
    Cream(R.color.launcher_green_background, R.string.launcher_cream),
    Peach(R.color.launcher_peach_background, R.string.launcher_peach),
    Lilac(R.color.launcher_lilac_background, R.string.launcher_lilac),
    Sky(R.color.launcher_sky_background, R.string.launcher_sky),
    Navy(R.color.launcher_navy_background, R.string.launcher_navy),
}

enum class LauncherIcon(
    val alias: String,
    val drawing: IconDrawing,
    val background: IconBackground,
    val mipmap: Int,
) {
    GreenWhite("GreenWhiteLauncher", IconDrawing.Green, IconBackground.White, R.mipmap.ic_green_white),
    DarkWhite("DarkWhiteLauncher", IconDrawing.Dark, IconBackground.White, R.mipmap.ic_dark_white),
    GreenGraphite("GreenGraphiteLauncher", IconDrawing.Green, IconBackground.Graphite, R.mipmap.ic_green_graphite),
    Dark("DarkLauncher", IconDrawing.Dark, IconBackground.Graphite, R.mipmap.ic_kbzhulik_dark),
    GreenBlack("GreenBlackLauncher", IconDrawing.Green, IconBackground.Black, R.mipmap.ic_green_black),
    DarkBlack("DarkBlackLauncher", IconDrawing.Dark, IconBackground.Black, R.mipmap.ic_dark_black),
    Green("MainActivity", IconDrawing.Green, IconBackground.Cream, R.mipmap.ic_kbzhulik),
    DarkCream("DarkCreamLauncher", IconDrawing.Dark, IconBackground.Cream, R.mipmap.ic_dark_cream),
    GreenPeach("GreenPeachLauncher", IconDrawing.Green, IconBackground.Peach, R.mipmap.ic_green_peach),
    DarkPeach("DarkPeachLauncher", IconDrawing.Dark, IconBackground.Peach, R.mipmap.ic_dark_peach),
    GreenLilac("GreenLilacLauncher", IconDrawing.Green, IconBackground.Lilac, R.mipmap.ic_green_lilac),
    DarkLilac("DarkLilacLauncher", IconDrawing.Dark, IconBackground.Lilac, R.mipmap.ic_dark_lilac),
    GreenSky("GreenSkyLauncher", IconDrawing.Green, IconBackground.Sky, R.mipmap.ic_green_sky),
    DarkSky("DarkSkyLauncher", IconDrawing.Dark, IconBackground.Sky, R.mipmap.ic_dark_sky),
    GreenNavy("GreenNavyLauncher", IconDrawing.Green, IconBackground.Navy, R.mipmap.ic_green_navy),
    DarkNavy("DarkNavyLauncher", IconDrawing.Dark, IconBackground.Navy, R.mipmap.ic_dark_navy),
    GlassWhite("GlassWhiteLauncher", IconDrawing.Glass, IconBackground.White, R.mipmap.ic_glass_white),
    GlassGraphite("GlassGraphiteLauncher", IconDrawing.Glass, IconBackground.Graphite, R.mipmap.ic_glass_graphite),
    GlassBlack("GlassBlackLauncher", IconDrawing.Glass, IconBackground.Black, R.mipmap.ic_glass_black),
    GlassCream("GlassCreamLauncher", IconDrawing.Glass, IconBackground.Cream, R.mipmap.ic_glass_cream),
    GlassPeach("GlassPeachLauncher", IconDrawing.Glass, IconBackground.Peach, R.mipmap.ic_glass_peach),
    GlassLilac("GlassLilacLauncher", IconDrawing.Glass, IconBackground.Lilac, R.mipmap.ic_glass_lilac),
    GlassSky("GlassSkyLauncher", IconDrawing.Glass, IconBackground.Sky, R.mipmap.ic_glass_sky),
    GlassNavy("GlassNavyLauncher", IconDrawing.Glass, IconBackground.Navy, R.mipmap.ic_glass_navy);

    companion object {
        // Сохраняем адреса активных ярлыков 5.23.0, даже если их фон убран.
        internal val byAlias = buildMap {
            for (icon in LauncherIcon.entries) put(icon.alias, icon)
            val replacements = mapOf(
                "Lemon" to IconBackground.Peach,
                "Rose" to IconBackground.Peach,
                "Mint" to IconBackground.Sky,
                "Lime" to IconBackground.Cream,
                "Blue" to IconBackground.Sky,
                "Teal" to IconBackground.Navy,
                "Plum" to IconBackground.Navy,
                "Wine" to IconBackground.Navy,
            )
            for ((old, background) in replacements) {
                put("Green${old}Launcher", find(IconDrawing.Green, background))
                put("Dark${old}Launcher", find(IconDrawing.Dark, background))
            }
        }

        fun find(drawing: IconDrawing, background: IconBackground) =
            entries.single { it.drawing == drawing && it.background == background }
    }
}

class LauncherIcons internal constructor(
    private val enabled: (String) -> Boolean,
    private val switch: (String, List<String>) -> Unit,
) {
    constructor(context: Context) : this(
        enabled = { icon ->
            when (context.packageManager.getComponentEnabledSetting(context.component(icon))) {
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == LauncherIcon.Green.alias
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                else -> false
            }
        },
        switch = { next, old ->
            val pm = context.packageManager
            val on = PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            val off = PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            val flags = PackageManager.DONT_KILL_APP
            if (Build.VERSION.SDK_INT >= 33) {
                val changes = (listOf(next) + old).map { icon ->
                    PackageManager.ComponentEnabledSetting(context.component(icon), if (icon == next) on else off, flags)
                }
                pm.setComponentEnabledSettings(changes)
            } else {
                // До Android 13 сначала обеспечиваем запуск через новый ярлык.
                pm.setComponentEnabledSetting(context.component(next), on, flags)
                check(pm.getComponentEnabledSetting(context.component(next)) == on)
                for (icon in old) {
                    pm.setComponentEnabledSetting(context.component(icon), off, flags)
                }
            }
        },
    )

    fun current(): LauncherIcon? = active()?.singleOrNull()?.let(LauncherIcon.byAlias::get)

    private fun active(): List<String>? = try {
        LauncherIcon.byAlias.keys.filter(enabled)
    } catch (_: RuntimeException) {
        null
    }

    fun select(next: LauncherIcon): LauncherIcon? {
        val active = active() ?: return null
        val previous = active.singleOrNull()
        if (previous != null && LauncherIcon.byAlias[previous] == next) return next
        try {
            switch(next.alias, active - next.alias)
        } catch (_: RuntimeException) {
            // При частичной смене откатываемся только при наличии прежней точки запуска.
            if (previous != null && current() == null) {
                try {
                    switch(previous, listOf(next.alias))
                } catch (_: RuntimeException) {
                    // При недоступности PackageManager не показываем неподтверждённый выбор.
                }
            }
        }
        return current()
    }
}

private fun Context.component(alias: String) = ComponentName(this, "$packageName.$alias")
