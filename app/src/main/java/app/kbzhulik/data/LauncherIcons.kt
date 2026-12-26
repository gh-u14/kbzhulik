package app.kbzhulik.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import app.kbzhulik.R

enum class IconDrawing { Green, Dark }

enum class IconBackground(val color: Int, val label: Int) {
    White(R.color.launcher_white_background, R.string.launcher_white),
    Graphite(R.color.launcher_dark_background, R.string.launcher_graphite),
    Black(R.color.launcher_black_background, R.string.launcher_black),
    Cream(R.color.launcher_green_background, R.string.launcher_cream),
    Lemon(R.color.launcher_lemon_background, R.string.launcher_lemon),
    Peach(R.color.launcher_peach_background, R.string.launcher_peach),
    Rose(R.color.launcher_rose_background, R.string.launcher_rose),
    Lilac(R.color.launcher_lilac_background, R.string.launcher_lilac),
    Mint(R.color.launcher_mint_background, R.string.launcher_mint),
    Lime(R.color.launcher_lime_background, R.string.launcher_lime),
    Sky(R.color.launcher_sky_background, R.string.launcher_sky),
    Blue(R.color.launcher_blue_background, R.string.launcher_blue),
    Teal(R.color.launcher_teal_background, R.string.launcher_teal),
    Navy(R.color.launcher_navy_background, R.string.launcher_navy),
    Plum(R.color.launcher_plum_background, R.string.launcher_plum),
    Wine(R.color.launcher_wine_background, R.string.launcher_wine),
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
    GreenLemon("GreenLemonLauncher", IconDrawing.Green, IconBackground.Lemon, R.mipmap.ic_green_lemon),
    DarkLemon("DarkLemonLauncher", IconDrawing.Dark, IconBackground.Lemon, R.mipmap.ic_dark_lemon),
    GreenPeach("GreenPeachLauncher", IconDrawing.Green, IconBackground.Peach, R.mipmap.ic_green_peach),
    DarkPeach("DarkPeachLauncher", IconDrawing.Dark, IconBackground.Peach, R.mipmap.ic_dark_peach),
    GreenRose("GreenRoseLauncher", IconDrawing.Green, IconBackground.Rose, R.mipmap.ic_green_rose),
    DarkRose("DarkRoseLauncher", IconDrawing.Dark, IconBackground.Rose, R.mipmap.ic_dark_rose),
    GreenLilac("GreenLilacLauncher", IconDrawing.Green, IconBackground.Lilac, R.mipmap.ic_green_lilac),
    DarkLilac("DarkLilacLauncher", IconDrawing.Dark, IconBackground.Lilac, R.mipmap.ic_dark_lilac),
    GreenMint("GreenMintLauncher", IconDrawing.Green, IconBackground.Mint, R.mipmap.ic_green_mint),
    DarkMint("DarkMintLauncher", IconDrawing.Dark, IconBackground.Mint, R.mipmap.ic_dark_mint),
    GreenLime("GreenLimeLauncher", IconDrawing.Green, IconBackground.Lime, R.mipmap.ic_green_lime),
    DarkLime("DarkLimeLauncher", IconDrawing.Dark, IconBackground.Lime, R.mipmap.ic_dark_lime),
    GreenSky("GreenSkyLauncher", IconDrawing.Green, IconBackground.Sky, R.mipmap.ic_green_sky),
    DarkSky("DarkSkyLauncher", IconDrawing.Dark, IconBackground.Sky, R.mipmap.ic_dark_sky),
    GreenBlue("GreenBlueLauncher", IconDrawing.Green, IconBackground.Blue, R.mipmap.ic_green_blue),
    DarkBlue("DarkBlueLauncher", IconDrawing.Dark, IconBackground.Blue, R.mipmap.ic_dark_blue),
    GreenTeal("GreenTealLauncher", IconDrawing.Green, IconBackground.Teal, R.mipmap.ic_green_teal),
    DarkTeal("DarkTealLauncher", IconDrawing.Dark, IconBackground.Teal, R.mipmap.ic_dark_teal),
    GreenNavy("GreenNavyLauncher", IconDrawing.Green, IconBackground.Navy, R.mipmap.ic_green_navy),
    DarkNavy("DarkNavyLauncher", IconDrawing.Dark, IconBackground.Navy, R.mipmap.ic_dark_navy),
    GreenPlum("GreenPlumLauncher", IconDrawing.Green, IconBackground.Plum, R.mipmap.ic_green_plum),
    DarkPlum("DarkPlumLauncher", IconDrawing.Dark, IconBackground.Plum, R.mipmap.ic_dark_plum),
    GreenWine("GreenWineLauncher", IconDrawing.Green, IconBackground.Wine, R.mipmap.ic_green_wine),
    DarkWine("DarkWineLauncher", IconDrawing.Dark, IconBackground.Wine, R.mipmap.ic_dark_wine);

    companion object {
        fun find(drawing: IconDrawing, background: IconBackground) =
            entries.single { it.drawing == drawing && it.background == background }
    }
}

class LauncherIcons internal constructor(
    private val enabled: (LauncherIcon) -> Boolean,
    private val switch: (LauncherIcon, List<LauncherIcon>) -> Unit,
) {
    constructor(context: Context) : this(
        enabled = { icon ->
            when (context.packageManager.getComponentEnabledSetting(context.component(icon))) {
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == LauncherIcon.Green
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

    fun current(): LauncherIcon? = active()?.singleOrNull()

    private fun active(): List<LauncherIcon>? = try {
        LauncherIcon.entries.filter(enabled)
    } catch (_: RuntimeException) {
        null
    }

    fun select(next: LauncherIcon): LauncherIcon? {
        val active = active() ?: return null
        val previous = active.singleOrNull()
        if (previous == next) return next
        try {
            switch(next, active - next)
        } catch (_: RuntimeException) {
            // При частичной смене откатываемся только при наличии прежней точки запуска.
            if (previous != null && current() == null) {
                try {
                    switch(previous, listOf(next))
                } catch (_: RuntimeException) {
                    // При недоступности PackageManager не показываем неподтверждённый выбор.
                }
            }
        }
        return current()
    }
}

private fun Context.component(icon: LauncherIcon) = ComponentName(this, "$packageName.${icon.alias}")
