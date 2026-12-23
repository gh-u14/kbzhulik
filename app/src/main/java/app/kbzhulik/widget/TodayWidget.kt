package app.kbzhulik.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import app.kbzhulik.KbzhulikApplication
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.Nutrition
import java.time.ZonedDateTime
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class TodayWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext as KbzhulikApplication
        app.widgets.refresh().invokeOnCompletion { pending.finish() }
    }
}

internal fun nextMidnight(now: ZonedDateTime): Long =
    now.toLocalDate().plusDays(1).atStartOfDay(now.zone).toInstant().toEpochMilli()

internal class WidgetUpdates(private val app: KbzhulikApplication) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private var observer: Job? = null

    // Все события перечитывают текущий день под одной блокировкой, включая смену даты.
    fun refresh() = scope.launch {
        try {
            lock.withLock { update() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("TodayWidget", "Widget refresh failed", e)
        }
    }

    private suspend fun update() {
        val manager = AppWidgetManager.getInstance(app) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(app, TodayWidget::class.java))
        val alarms = app.getSystemService(AlarmManager::class.java)!!
        val midnight = PendingIntent.getBroadcast(
            app, 0, Intent(app, TodayWidget::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        if (ids.isEmpty()) {
            observer?.cancel()
            observer = null
            alarms.cancel(midnight)
            return
        }

        val prefs = app.container.themePreferences
        val store = app.container.store
        if (observer?.isActive != true) {
            observer = combine(
                store.calendarChanges(), prefs.mode, prefs.accentPosition, prefs.widgetTransparency,
            ) { _, _, _, _ -> Unit }
                .conflate()
                .onEach { refresh().join() }
                .catch { Log.e("TodayWidget", "Widget observation failed", it) }
                .launchIn(scope)
        }

        val now = ZonedDateTime.now()
        alarms.setAndAllowWhileIdle(AlarmManager.RTC, nextMidnight(now), midnight)
        val day = now.toLocalDate()
        val key = DateKeys.format(day)
        val service = app.container.service
        val metrics = try {
            store.transaction {
                widgetMetrics(Nutrition.summarize(service.loadDay(key).entries), service.goalsOn(key))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("TodayWidget", "Cannot read diary", e)
            null
        }
        if (DateKeys.today() != key) {
            refresh()
            return
        }
        manager.updateAppWidget(ids, app.todayViews(day, metrics))
    }
}
