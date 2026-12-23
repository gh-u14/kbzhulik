package app.kbzhulik

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import app.kbzhulik.widget.WidgetUpdates

class KbzhulikApplication : Application() {
    lateinit var container: AppContainer
        private set

    internal val widgets by lazy { WidgetUpdates(this) }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        widgets.refresh()
    }

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        if (container.autoBackups.state.value.enabled) container.autoBackups.configure()
        widgets.refresh()
    }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as KbzhulikApplication).container
