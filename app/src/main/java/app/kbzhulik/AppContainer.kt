package app.kbzhulik

import android.content.Context
import app.kbzhulik.data.AppDatabase
import app.kbzhulik.data.AppUpdateClient
import app.kbzhulik.data.AutoBackups
import app.kbzhulik.data.BackupFiles
import app.kbzhulik.data.BackupShare
import app.kbzhulik.data.LauncherIcons
import app.kbzhulik.data.RoomDiaryStore
import app.kbzhulik.data.ThemePreferences
import app.kbzhulik.domain.DiaryService

/** Composition root: зависимости собираются вручную, DI-фреймворка нет. */
class AppContainer(context: Context) {
    internal val store = RoomDiaryStore { AppDatabase.open(context.applicationContext) }
    val service = DiaryService(store)
    val backupFiles = BackupFiles(context.applicationContext.contentResolver)
    internal val autoBackups = AutoBackups(context.applicationContext, service, backupFiles)
    val backupShare = BackupShare(context.applicationContext.cacheDir)
    val themePreferences = ThemePreferences(
        context.applicationContext.getSharedPreferences(ThemePreferences.FILE, Context.MODE_PRIVATE),
    )
    val launcherIcons = LauncherIcons(context.applicationContext)
    val appUpdateClient = AppUpdateClient(context.applicationContext)
}
