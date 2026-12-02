package app.kbzhulik.ui.settings

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kbzhulik.R
import app.kbzhulik.data.BackupFiles
import app.kbzhulik.data.FileReadResult
import app.kbzhulik.data.ThemePreferences
import app.kbzhulik.domain.Backup
import app.kbzhulik.domain.BackupFile
import app.kbzhulik.domain.BackupReadResult
import app.kbzhulik.domain.BackupSummary
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.ThemeMode
import app.kbzhulik.ui.common.SubmitLock
import app.kbzhulik.ui.common.attempt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface RestoreState {
    data object Idle : RestoreState
    data class Confirm(val data: BackupFile, val summary: BackupSummary) : RestoreState

    /** [detail] — причина из проверки файла; `null` — используется [messageRes]. */
    data class Error(@StringRes val messageRes: Int, val detail: String? = null) : RestoreState
    data object Done : RestoreState
}

data class SettingsUiState(
    val restore: RestoreState = RestoreState.Idle,
    @StringRes val exportMessage: Int? = null,
    val busy: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.Default,
)

class SettingsViewModel(
    private val service: DiaryService,
    private val files: BackupFiles,
    private val theme: ThemePreferences,
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState(themeMode = theme.mode.value))
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    private val lock = SubmitLock(viewModelScope) { busy -> _state.update { it.copy(busy = busy) } }

    init {
        viewModelScope.launch { theme.mode.collect { mode -> _state.update { it.copy(themeMode = mode) } } }
    }

    fun setThemeMode(mode: ThemeMode) = theme.set(mode)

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
}
