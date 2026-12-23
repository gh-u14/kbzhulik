package app.kbzhulik.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kbzhulik.R
import app.kbzhulik.data.AppUpdateClient
import app.kbzhulik.data.BackupFiles
import app.kbzhulik.data.BackupShare
import app.kbzhulik.data.FileReadResult
import app.kbzhulik.data.LauncherIcon
import app.kbzhulik.data.LauncherIcons
import app.kbzhulik.data.HapticEvent
import app.kbzhulik.data.ThemePreferences
import app.kbzhulik.data.InvalidUpdateException
import app.kbzhulik.data.UpdateHttpException
import app.kbzhulik.domain.AccentPosition
import app.kbzhulik.domain.AppUpdate
import app.kbzhulik.domain.ManifestRead
import app.kbzhulik.domain.RemoteRelease
import app.kbzhulik.domain.UpdateDecision
import app.kbzhulik.domain.Backup
import app.kbzhulik.domain.BackupFile
import app.kbzhulik.domain.BackupReadResult
import app.kbzhulik.domain.BackupSummary
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.ThemeMode
import app.kbzhulik.ui.common.SubmitLock
import app.kbzhulik.ui.common.attempt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicBoolean
import java.io.File
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: RemoteRelease) : UpdateState
    data class Downloading(val percent: Int?) : UpdateState
    data class Ready(val versionName: String, val promptInstall: Boolean, val permissionHint: Boolean) : UpdateState
    data class Failed(@StringRes val messageRes: Int) : UpdateState
}

sealed interface RestoreState {
    data object Idle : RestoreState
    data class Confirm(val data: BackupFile, val summary: BackupSummary) : RestoreState

    /** [detail] — причина из проверки файла; `null` — используется [messageRes]. */
    data class Error(@StringRes val messageRes: Int, val detail: String? = null) : RestoreState
    data object Done : RestoreState
}

/** Файл в кэше готов к листу отправки. [token] отличает повторное нажатие. */
data class PendingShare(val file: File, val token: Long)

data class SettingsUiState(
    val restore: RestoreState = RestoreState.Idle,
    @StringRes val exportMessage: Int? = null,
    @StringRes val shareMessage: Int? = null,
    val pendingShare: PendingShare? = null,
    val busy: Boolean = false,
    val launcherIcon: LauncherIcon? = null,
    val iconChangeFailed: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.Default,
    val update: UpdateState = UpdateState.Idle,
)

class SettingsViewModel(
    private val service: DiaryService,
    private val files: BackupFiles,
    private val shares: BackupShare,
    private val theme: ThemePreferences,
    private val updates: AppUpdateClient,
    private val icons: LauncherIcons,
    private val currentVersionCode: Int,
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState(themeMode = theme.mode.value, launcherIcon = icons.current()))
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    fun setLauncherIcon(icon: LauncherIcon) {
        val actual = icons.select(icon)
        _state.update { it.copy(launcherIcon = actual, iconChangeFailed = actual != icon) }
    }

    private val lock = SubmitLock(viewModelScope) { busy -> _state.update { it.copy(busy = busy) } }
    private val updateBusy = AtomicBoolean(false)
    private val shareBusy = AtomicBoolean(false)
    private var shareToken = 0L

    init {
        viewModelScope.launch { theme.mode.collect { mode -> _state.update { it.copy(themeMode = mode) } } }
    }

    val haptics = theme.haptics

    fun setHaptic(event: HapticEvent, enabled: Boolean) = theme.setHaptic(event, enabled)

    fun setColoredFoodIcons(enabled: Boolean) = theme.setColoredFoodIcons(enabled)

    fun setAccentPosition(position: AccentPosition) = theme.setAccentPosition(position)

    val widgetTransparency = theme.widgetTransparency
    fun setWidgetTransparency(percent: Int) = theme.setWidgetTransparency(percent)

    val portionTotals = theme.portionTotals
    fun setPortionTotals(enabled: Boolean) = theme.setPortionTotals(enabled)

    val goalSigns = theme.goalSigns
    fun setGoalSigns(enabled: Boolean) = theme.setGoalSigns(enabled)

    val goalLines = theme.goalLines
    fun setGoalLines(enabled: Boolean) = theme.setGoalLines(enabled)

    fun setColoredFoodLabels(enabled: Boolean) = theme.setColoredFoodLabels(enabled)

    val showFoodLabels = theme.showFoodLabels
    fun setShowFoodLabels(enabled: Boolean) = theme.setShowFoodLabels(enabled)

    val goalGradient = theme.goalGradient
    fun setGoalGradient(enabled: Boolean) = theme.setGoalGradient(enabled)

    val compactCards = theme.compactCards
    fun setCompactCards(compact: Boolean) = theme.setCompactCards(compact)

    fun setThemeMode(mode: ThemeMode) = theme.set(mode)

    /** Собирает тот же JSON, что [export], и кладёт его в кэш для листа отправки. Базу не меняет. */
    fun share() {
        if (!shareBusy.compareAndSet(false, true)) return
        _state.update { it.copy(shareMessage = null) }
        viewModelScope.launch {
            try {
                attempt {
                    shares.write(Backup.filename(DateKeys.today()), Backup.toJson(service.exportBackup()))
                }.onSuccess { file ->
                    shareToken += 1
                    _state.update { it.copy(pendingShare = PendingShare(file, shareToken), shareMessage = null) }
                }.onFailure {
                    _state.update { it.copy(shareMessage = R.string.share_failed, pendingShare = null) }
                }
            } finally {
                shareBusy.set(false)
            }
        }
    }

    fun shareIntent(context: Context, file: File): Intent = shares.intent(context, file)

    fun onShareOpened() {
        _state.update { it.copy(pendingShare = null, shareMessage = null) }
    }

    fun noteShareFailed() {
        _state.update { it.copy(pendingShare = null, shareMessage = R.string.share_failed) }
    }

    suspend fun deviceSummary(): Result<BackupSummary> = withContext(Dispatchers.IO) {
        attempt { Backup.summarize(service.exportBackup()) }
    }

    /** [uri] — документ, созданный пользователем в системном диалоге. */
    fun export(uri: Uri) {
        _state.update { it.copy(exportMessage = null) }
        viewModelScope.launch {
            attempt { files.write(uri, Backup.toJson(service.exportBackup())) }
                .onSuccess { _state.update { it.copy(exportMessage = R.string.export_done) } }
                .onFailure { _state.update { it.copy(exportMessage = R.string.export_failed) } }
        }
    }

    /** Читает и проверяет весь файл. Базу не трогает. */
    fun readBackup(uri: Uri) {
        _state.update { it.copy(restore = RestoreState.Idle, exportMessage = null) }
        viewModelScope.launch {
            val next = attempt { files.read(uri) }.fold(
                onSuccess = { read ->
                    when (read) {
                        FileReadResult.TooLarge -> RestoreState.Error(R.string.restore_too_big)
                        is FileReadResult.Text -> when (val parsed = Backup.parse(read.value)) {
                            is BackupReadResult.Ok -> RestoreState.Confirm(parsed.data, Backup.summarize(parsed.data))
                            is BackupReadResult.Failed -> RestoreState.Error(R.string.restore_failed, parsed.detail)
                        }
                    }
                },
                onFailure = { RestoreState.Error(R.string.restore_unreadable) },
            )
            _state.update { it.copy(restore = next) }
        }
    }

    fun cancelRestore() = _state.update { if (it.busy) it else it.copy(restore = RestoreState.Idle) }

    fun confirmRestore() {
        val confirm = _state.value.restore as? RestoreState.Confirm ?: return
        _state.update { it.copy(exportMessage = null) }
        lock.run {
            attempt { service.importBackup(confirm.data) }
                .onSuccess { _state.update { it.copy(restore = RestoreState.Done) } }
                .onFailure { _state.update { it.copy(restore = RestoreState.Error(R.string.restore_apply_failed)) } }
        }
    }

    fun checkForUpdate() {
        if (!updateBusy.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                _state.update { it.copy(update = UpdateState.Checking) }
                val next = attempt { updates.fetchManifest() }.fold(
                    onSuccess = ::manifestState,
                    onFailure = { error ->
                        val message = if (error is UpdateHttpException && error.code == 404) {
                            R.string.update_not_published
                        } else {
                            R.string.update_failed
                        }
                        UpdateState.Failed(message)
                    },
                )
                if (next is UpdateState.UpToDate) updates.deleteDownload()
                _state.update { it.copy(update = next) }
            } finally {
                updateBusy.set(false)
            }
        }
    }

    fun downloadUpdate() {
        val available = _state.value.update as? UpdateState.Available ?: return
        if (!updateBusy.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                _state.update { it.copy(update = UpdateState.Downloading(null)) }
                val downloaded = attempt {
                    updates.downloadApk(available.release) { percent ->
                        _state.update { state -> state.copy(update = UpdateState.Downloading(percent)) }
                    }
                }
                _state.update { state ->
                    state.copy(
                        update = downloaded.fold(
                            onSuccess = {
                                UpdateState.Ready(available.release.versionName, promptInstall = true, permissionHint = false)
                            },
                            onFailure = { error ->
                                UpdateState.Failed(
                                    if (error is InvalidUpdateException) R.string.update_unverified
                                    else R.string.update_download_failed,
                                )
                            },
                        ),
                    )
                }
            } finally {
                updateBusy.set(false)
            }
        }
    }

    fun downloadedApk(): File? = updates.downloadedApk()

    fun onInstallOpened() {
        _state.update { state ->
            val ready = state.update as? UpdateState.Ready ?: return@update state
            state.copy(update = ready.copy(promptInstall = false, permissionHint = false))
        }
    }

    fun noteInstallPermissionNeeded() {
        _state.update { state ->
            val ready = state.update as? UpdateState.Ready ?: return@update state
            state.copy(update = ready.copy(promptInstall = false, permissionHint = true))
        }
    }

    fun noteInstallFailed() {
        _state.update { it.copy(update = UpdateState.Failed(R.string.update_install_failed)) }
    }

    private fun manifestState(body: String): UpdateState = when (val parsed = AppUpdate.parse(body)) {
        ManifestRead.Invalid -> UpdateState.Failed(R.string.update_invalid)
        is ManifestRead.Ok -> when (val decision = AppUpdate.decide(currentVersionCode, parsed.release)) {
            UpdateDecision.UpToDate -> UpdateState.UpToDate
            is UpdateDecision.Available -> UpdateState.Available(decision.release)
        }
    }
}
