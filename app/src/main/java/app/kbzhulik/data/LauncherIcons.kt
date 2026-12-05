package app.kbzhulik.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

enum class LauncherIcon(val alias: String) {
    Green("MainActivity"),
    Dark("DarkLauncher"),
}

class LauncherIcons internal constructor(
    private val enabled: (LauncherIcon) -> Boolean,
    private val switch: (LauncherIcon, LauncherIcon) -> Unit,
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
                pm.setComponentEnabledSettings(listOf(
                    PackageManager.ComponentEnabledSetting(context.component(next), on, flags),
                    PackageManager.ComponentEnabledSetting(context.component(old), off, flags),
                ))
            } else {
                // До Android 13 сначала обеспечиваем запуск через новый ярлык.
                pm.setComponentEnabledSetting(context.component(next), on, flags)
                if (pm.getComponentEnabledSetting(context.component(next)) == on) {
                    pm.setComponentEnabledSetting(context.component(old), off, flags)
                }
            }
        },
    )

    fun current(): LauncherIcon? = try {
        LauncherIcon.entries.singleOrNull(enabled)
    } catch (_: RuntimeException) {
        null
    }

    fun select(next: LauncherIcon): LauncherIcon? {
        val previous = current()
        if (previous == next) return next
        val other = LauncherIcon.entries.single { it != next }
        try {
            switch(next, other)
        } catch (_: RuntimeException) {
            // При частичной смене откатываемся только при наличии прежней точки запуска.
            if (previous != null && current() == null) {
                try {
                    switch(previous, next)
                } catch (_: RuntimeException) {
                    // При недоступности PackageManager не показываем неподтверждённый выбор.
                }
            }
        }
        return current()
    }
}

private fun Context.component(icon: LauncherIcon) = ComponentName(this, "$packageName.${icon.alias}")
