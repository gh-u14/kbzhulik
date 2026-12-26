package app.kbzhulik.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import app.kbzhulik.R

enum class IconShape(val label: Int) {
    Plate(R.string.app_icon_plate),
    Fork(R.string.app_icon_fork),
    Bowl(R.string.app_icon_bowl),
    Flame(R.string.app_icon_flame),
}

enum class IconDrawing(val label: Int) {
    Green(R.string.app_icon_green),
    Dark(R.string.app_icon_dark),
    Glass(R.string.app_icon_glass),
}

enum class IconBackground(val color: Int, val label: Int) {
    White(R.color.launcher_white_background, R.string.launcher_white),
    Graphite(R.color.launcher_dark_background, R.string.launcher_graphite),
    Black(R.color.launcher_black_background, R.string.launcher_black),
    Cream(R.color.launcher_green_background, R.string.launcher_cream),
    Mint(R.color.launcher_mint_background, R.string.launcher_mint),
    Pine(R.color.launcher_pine_background, R.string.launcher_pine),
}

enum class LauncherIcon(
    val alias: String,
    val drawing: IconDrawing,
    val background: IconBackground,
    val mipmap: Int,
    val shape: IconShape = IconShape.Plate,
) {
    GreenWhite("GreenWhiteLauncher", IconDrawing.Green, IconBackground.White, R.mipmap.ic_green_white),
    DarkWhite("DarkWhiteLauncher", IconDrawing.Dark, IconBackground.White, R.mipmap.ic_dark_white),
    GreenGraphite("GreenGraphiteLauncher", IconDrawing.Green, IconBackground.Graphite, R.mipmap.ic_green_graphite),
    Dark("DarkLauncher", IconDrawing.Dark, IconBackground.Graphite, R.mipmap.ic_kbzhulik_dark),
    GreenBlack("GreenBlackLauncher", IconDrawing.Green, IconBackground.Black, R.mipmap.ic_green_black),
    DarkBlack("DarkBlackLauncher", IconDrawing.Dark, IconBackground.Black, R.mipmap.ic_dark_black),
    Green("MainActivity", IconDrawing.Green, IconBackground.Cream, R.mipmap.ic_kbzhulik),
    DarkCream("DarkCreamLauncher", IconDrawing.Dark, IconBackground.Cream, R.mipmap.ic_dark_cream),
    GlassWhite("GlassWhiteLauncher", IconDrawing.Glass, IconBackground.White, R.mipmap.ic_glass_white),
    GlassGraphite("GlassGraphiteLauncher", IconDrawing.Glass, IconBackground.Graphite, R.mipmap.ic_glass_graphite),
    GlassBlack("GlassBlackLauncher", IconDrawing.Glass, IconBackground.Black, R.mipmap.ic_glass_black),
    GlassCream("GlassCreamLauncher", IconDrawing.Glass, IconBackground.Cream, R.mipmap.ic_glass_cream),
    GreenMint("GreenMintLauncher", IconDrawing.Green, IconBackground.Mint, R.mipmap.ic_green_mint),
    DarkMint("DarkMintLauncher", IconDrawing.Dark, IconBackground.Mint, R.mipmap.ic_dark_mint),
    GlassMint("GlassMintLauncher", IconDrawing.Glass, IconBackground.Mint, R.mipmap.ic_glass_mint),
    GreenPine("GreenPineLauncher", IconDrawing.Green, IconBackground.Pine, R.mipmap.ic_green_pine),
    DarkPine("DarkPineLauncher", IconDrawing.Dark, IconBackground.Pine, R.mipmap.ic_dark_pine),
    GlassPine("GlassPineLauncher", IconDrawing.Glass, IconBackground.Pine, R.mipmap.ic_glass_pine),
    // BEGIN generate_launcher_icons.py
    ForkGreenWhite("ForkGreenWhiteLauncher", IconDrawing.Green, IconBackground.White, R.mipmap.ic_fork_green_white, IconShape.Fork),
    ForkGreenGraphite("ForkGreenGraphiteLauncher", IconDrawing.Green, IconBackground.Graphite, R.mipmap.ic_fork_green_graphite, IconShape.Fork),
    ForkGreenBlack("ForkGreenBlackLauncher", IconDrawing.Green, IconBackground.Black, R.mipmap.ic_fork_green_black, IconShape.Fork),
    ForkGreenCream("ForkGreenCreamLauncher", IconDrawing.Green, IconBackground.Cream, R.mipmap.ic_fork_green_cream, IconShape.Fork),
    ForkGreenMint("ForkGreenMintLauncher", IconDrawing.Green, IconBackground.Mint, R.mipmap.ic_fork_green_mint, IconShape.Fork),
    ForkGreenPine("ForkGreenPineLauncher", IconDrawing.Green, IconBackground.Pine, R.mipmap.ic_fork_green_pine, IconShape.Fork),
    ForkDarkWhite("ForkDarkWhiteLauncher", IconDrawing.Dark, IconBackground.White, R.mipmap.ic_fork_dark_white, IconShape.Fork),
    ForkDarkGraphite("ForkDarkGraphiteLauncher", IconDrawing.Dark, IconBackground.Graphite, R.mipmap.ic_fork_dark_graphite, IconShape.Fork),
    ForkDarkBlack("ForkDarkBlackLauncher", IconDrawing.Dark, IconBackground.Black, R.mipmap.ic_fork_dark_black, IconShape.Fork),
    ForkDarkCream("ForkDarkCreamLauncher", IconDrawing.Dark, IconBackground.Cream, R.mipmap.ic_fork_dark_cream, IconShape.Fork),
    ForkDarkMint("ForkDarkMintLauncher", IconDrawing.Dark, IconBackground.Mint, R.mipmap.ic_fork_dark_mint, IconShape.Fork),
    ForkDarkPine("ForkDarkPineLauncher", IconDrawing.Dark, IconBackground.Pine, R.mipmap.ic_fork_dark_pine, IconShape.Fork),
    ForkGlassWhite("ForkGlassWhiteLauncher", IconDrawing.Glass, IconBackground.White, R.mipmap.ic_fork_glass_white, IconShape.Fork),
    ForkGlassGraphite("ForkGlassGraphiteLauncher", IconDrawing.Glass, IconBackground.Graphite, R.mipmap.ic_fork_glass_graphite, IconShape.Fork),
    ForkGlassBlack("ForkGlassBlackLauncher", IconDrawing.Glass, IconBackground.Black, R.mipmap.ic_fork_glass_black, IconShape.Fork),
    ForkGlassCream("ForkGlassCreamLauncher", IconDrawing.Glass, IconBackground.Cream, R.mipmap.ic_fork_glass_cream, IconShape.Fork),
    ForkGlassMint("ForkGlassMintLauncher", IconDrawing.Glass, IconBackground.Mint, R.mipmap.ic_fork_glass_mint, IconShape.Fork),
    ForkGlassPine("ForkGlassPineLauncher", IconDrawing.Glass, IconBackground.Pine, R.mipmap.ic_fork_glass_pine, IconShape.Fork),
    BowlGreenWhite("BowlGreenWhiteLauncher", IconDrawing.Green, IconBackground.White, R.mipmap.ic_bowl_green_white, IconShape.Bowl),
    BowlGreenGraphite("BowlGreenGraphiteLauncher", IconDrawing.Green, IconBackground.Graphite, R.mipmap.ic_bowl_green_graphite, IconShape.Bowl),
    BowlGreenBlack("BowlGreenBlackLauncher", IconDrawing.Green, IconBackground.Black, R.mipmap.ic_bowl_green_black, IconShape.Bowl),
    BowlGreenCream("BowlGreenCreamLauncher", IconDrawing.Green, IconBackground.Cream, R.mipmap.ic_bowl_green_cream, IconShape.Bowl),
    BowlGreenMint("BowlGreenMintLauncher", IconDrawing.Green, IconBackground.Mint, R.mipmap.ic_bowl_green_mint, IconShape.Bowl),
    BowlGreenPine("BowlGreenPineLauncher", IconDrawing.Green, IconBackground.Pine, R.mipmap.ic_bowl_green_pine, IconShape.Bowl),
    BowlDarkWhite("BowlDarkWhiteLauncher", IconDrawing.Dark, IconBackground.White, R.mipmap.ic_bowl_dark_white, IconShape.Bowl),
    BowlDarkGraphite("BowlDarkGraphiteLauncher", IconDrawing.Dark, IconBackground.Graphite, R.mipmap.ic_bowl_dark_graphite, IconShape.Bowl),
    BowlDarkBlack("BowlDarkBlackLauncher", IconDrawing.Dark, IconBackground.Black, R.mipmap.ic_bowl_dark_black, IconShape.Bowl),
    BowlDarkCream("BowlDarkCreamLauncher", IconDrawing.Dark, IconBackground.Cream, R.mipmap.ic_bowl_dark_cream, IconShape.Bowl),
    BowlDarkMint("BowlDarkMintLauncher", IconDrawing.Dark, IconBackground.Mint, R.mipmap.ic_bowl_dark_mint, IconShape.Bowl),
    BowlDarkPine("BowlDarkPineLauncher", IconDrawing.Dark, IconBackground.Pine, R.mipmap.ic_bowl_dark_pine, IconShape.Bowl),
    BowlGlassWhite("BowlGlassWhiteLauncher", IconDrawing.Glass, IconBackground.White, R.mipmap.ic_bowl_glass_white, IconShape.Bowl),
    BowlGlassGraphite("BowlGlassGraphiteLauncher", IconDrawing.Glass, IconBackground.Graphite, R.mipmap.ic_bowl_glass_graphite, IconShape.Bowl),
    BowlGlassBlack("BowlGlassBlackLauncher", IconDrawing.Glass, IconBackground.Black, R.mipmap.ic_bowl_glass_black, IconShape.Bowl),
    BowlGlassCream("BowlGlassCreamLauncher", IconDrawing.Glass, IconBackground.Cream, R.mipmap.ic_bowl_glass_cream, IconShape.Bowl),
    BowlGlassMint("BowlGlassMintLauncher", IconDrawing.Glass, IconBackground.Mint, R.mipmap.ic_bowl_glass_mint, IconShape.Bowl),
    BowlGlassPine("BowlGlassPineLauncher", IconDrawing.Glass, IconBackground.Pine, R.mipmap.ic_bowl_glass_pine, IconShape.Bowl),
    FlameGreenWhite("FlameGreenWhiteLauncher", IconDrawing.Green, IconBackground.White, R.mipmap.ic_flame_green_white, IconShape.Flame),
    FlameGreenGraphite("FlameGreenGraphiteLauncher", IconDrawing.Green, IconBackground.Graphite, R.mipmap.ic_flame_green_graphite, IconShape.Flame),
    FlameGreenBlack("FlameGreenBlackLauncher", IconDrawing.Green, IconBackground.Black, R.mipmap.ic_flame_green_black, IconShape.Flame),
    FlameGreenCream("FlameGreenCreamLauncher", IconDrawing.Green, IconBackground.Cream, R.mipmap.ic_flame_green_cream, IconShape.Flame),
    FlameGreenMint("FlameGreenMintLauncher", IconDrawing.Green, IconBackground.Mint, R.mipmap.ic_flame_green_mint, IconShape.Flame),
    FlameGreenPine("FlameGreenPineLauncher", IconDrawing.Green, IconBackground.Pine, R.mipmap.ic_flame_green_pine, IconShape.Flame),
    FlameDarkWhite("FlameDarkWhiteLauncher", IconDrawing.Dark, IconBackground.White, R.mipmap.ic_flame_dark_white, IconShape.Flame),
    FlameDarkGraphite("FlameDarkGraphiteLauncher", IconDrawing.Dark, IconBackground.Graphite, R.mipmap.ic_flame_dark_graphite, IconShape.Flame),
    FlameDarkBlack("FlameDarkBlackLauncher", IconDrawing.Dark, IconBackground.Black, R.mipmap.ic_flame_dark_black, IconShape.Flame),
    FlameDarkCream("FlameDarkCreamLauncher", IconDrawing.Dark, IconBackground.Cream, R.mipmap.ic_flame_dark_cream, IconShape.Flame),
    FlameDarkMint("FlameDarkMintLauncher", IconDrawing.Dark, IconBackground.Mint, R.mipmap.ic_flame_dark_mint, IconShape.Flame),
    FlameDarkPine("FlameDarkPineLauncher", IconDrawing.Dark, IconBackground.Pine, R.mipmap.ic_flame_dark_pine, IconShape.Flame),
    FlameGlassWhite("FlameGlassWhiteLauncher", IconDrawing.Glass, IconBackground.White, R.mipmap.ic_flame_glass_white, IconShape.Flame),
    FlameGlassGraphite("FlameGlassGraphiteLauncher", IconDrawing.Glass, IconBackground.Graphite, R.mipmap.ic_flame_glass_graphite, IconShape.Flame),
    FlameGlassBlack("FlameGlassBlackLauncher", IconDrawing.Glass, IconBackground.Black, R.mipmap.ic_flame_glass_black, IconShape.Flame),
    FlameGlassCream("FlameGlassCreamLauncher", IconDrawing.Glass, IconBackground.Cream, R.mipmap.ic_flame_glass_cream, IconShape.Flame),
    FlameGlassMint("FlameGlassMintLauncher", IconDrawing.Glass, IconBackground.Mint, R.mipmap.ic_flame_glass_mint, IconShape.Flame),
    FlameGlassPine("FlameGlassPineLauncher", IconDrawing.Glass, IconBackground.Pine, R.mipmap.ic_flame_glass_pine, IconShape.Flame);
    // END generate_launcher_icons.py

    companion object {
        // Старые адреса остаются точками запуска при обновлении с 5.23.0 и 5.23.1.
        internal val byAlias = buildMap {
            for (icon in LauncherIcon.entries) put(icon.alias, icon)
            val replacements = mapOf(
                "Peach" to IconBackground.Cream,
                "Lilac" to IconBackground.Mint,
                "Sky" to IconBackground.Mint,
                "Navy" to IconBackground.Pine,
                "Lemon" to IconBackground.Cream,
                "Rose" to IconBackground.Cream,
                "Blue" to IconBackground.Mint,
                "Lime" to IconBackground.Mint,
                "Teal" to IconBackground.Pine,
                "Plum" to IconBackground.Pine,
                "Wine" to IconBackground.Pine,
            )
            for ((old, background) in replacements) {
                put("Green${old}Launcher", find(IconDrawing.Green, background))
                put("Dark${old}Launcher", find(IconDrawing.Dark, background))
                if (old in setOf("Peach", "Lilac", "Sky", "Navy")) {
                    put("Glass${old}Launcher", find(IconDrawing.Glass, background))
                }
            }
        }

        fun find(drawing: IconDrawing, background: IconBackground, shape: IconShape = IconShape.Plate) =
            entries.single { it.shape == shape && it.drawing == drawing && it.background == background }
    }
}

class LauncherIcons internal constructor(
    private val enabledAliases: () -> List<String>,
    private val switch: (String, List<String>) -> Unit,
) {
    constructor(context: Context) : this(
        enabledAliases = {
            // Один запрос для всех значков, включая адреса предыдущих версий.
            val launcher = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setPackage(context.packageName)
            context.packageManager.queryIntentActivities(launcher, 0)
                .map { it.activityInfo.name.removePrefix(context.packageName + ".") }
                .filter { it in LauncherIcon.byAlias }
                .distinct()
                .ifEmpty { context.readLauncherStates() }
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
        enabledAliases()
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

// Некоторые оболочки не возвращают ярлыки сразу после изменения компонентов.
private fun Context.readLauncherStates() = LauncherIcon.byAlias.keys.filter { alias ->
    when (packageManager.getComponentEnabledSetting(component(alias))) {
        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> alias == LauncherIcon.Green.alias
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        else -> false
    }
}
