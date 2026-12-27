package app.kbzhulik.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import app.kbzhulik.R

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
    GlassPine("GlassPineLauncher", IconDrawing.Glass, IconBackground.Pine, R.mipmap.ic_glass_pine);

    companion object {
        // Старые адреса остаются точками запуска при обновлении с 5.23.0 и 5.23.1.
        internal val byAlias = buildMap {
            for (icon in LauncherIcon.entries) {
                put(icon.alias, icon)
                // Сохраняем адрес установленного ярлыка при обновлении с 5.24.x.
                for (prefix in listOf("Fork", "Bowl", "Flame")) {
                    put("$prefix${icon.drawing}${icon.background}Launcher", icon)
                }
            }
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

        fun find(drawing: IconDrawing, background: IconBackground) =
            entries.single { it.drawing == drawing && it.background == background }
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
