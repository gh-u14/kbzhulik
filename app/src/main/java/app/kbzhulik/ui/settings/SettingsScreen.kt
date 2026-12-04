package app.kbzhulik.ui.settings

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.BuildConfig
import app.kbzhulik.R
import app.kbzhulik.data.ApkInstall
import app.kbzhulik.domain.Backup
import app.kbzhulik.domain.BackupSummary
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.ThemeMode
import app.kbzhulik.ui.common.AppCard
import app.kbzhulik.ui.common.ConfirmDialog
import app.kbzhulik.ui.common.KbzhulikLogo
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.SecondaryButton
import app.kbzhulik.ui.theme.AppSpacing
import app.kbzhulik.ui.topLevelContentPadding

@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Системные диалоги «Файлы». Отмена возвращает null и не считается ошибкой.
    val createDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.export(uri)
    }
    val openDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.readBackup(uri)
    }
    val context = LocalContext.current
    LaunchedEffect(state.pendingShare?.token) {
        val file = state.pendingShare?.file ?: return@LaunchedEffect
        viewModel.onShareOpened()
        try {
            context.startActivity(viewModel.shareIntent(context, file))
        } catch (_: ActivityNotFoundException) {
            viewModel.noteShareFailed()
        } catch (_: IllegalArgumentException) {
            viewModel.noteShareFailed()
        }
    }
    val installLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
    fun launchInstall() {
        val file = viewModel.downloadedApk()
        if (file == null) {
            viewModel.noteInstallFailed()
            return
        }
        viewModel.onInstallOpened()
        try {
            installLauncher.launch(ApkInstall.installIntent(context, file))
        } catch (_: ActivityNotFoundException) {
            viewModel.noteInstallFailed()
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (ApkInstall.canRequest(context)) launchInstall() else viewModel.noteInstallPermissionNeeded()
    }
    LaunchedEffect(state.update) {
        val ready = state.update as? UpdateState.Ready ?: return@LaunchedEffect
        if (!ready.promptInstall) return@LaunchedEffect
        if (ApkInstall.canRequest(context)) {
            launchInstall()
        } else {
            viewModel.noteInstallPermissionNeeded()
            permissionLauncher.launch(ApkInstall.permissionIntent(context))
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(topLevelContentPadding()),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.cards),
    ) {
        Text(
            stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(AppSpacing.cardPadding), verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
                Text(stringResource(R.string.theme_title), style = MaterialTheme.typography.titleMedium)
                ThemeChoice(state.themeMode, viewModel::setThemeMode)
            }
        }
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(AppSpacing.cardPadding), verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
                Text(stringResource(R.string.backup_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.backup_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SecondaryButton(
                    stringResource(R.string.share_backup),
                    viewModel::share,
                    Modifier.fillMaxWidth(),
                )
                state.shareMessage?.let {
                    Text(stringResource(it), color = MaterialTheme.colorScheme.error)
                }
                PrimaryButton(
                    stringResource(R.string.save_to_device),
                    { createDocument.launch(Backup.filename(DateKeys.today())) },
                )
                state.exportMessage?.let { Text(stringResource(it)) }
                SecondaryButton(
                    stringResource(R.string.restore_from_file),
                    { openDocument.launch(arrayOf("*/*")) },
                    Modifier.fillMaxWidth(),
                )
                when (val restore = state.restore) {
                    is RestoreState.Error -> {
                        val text = restore.detail?.let { stringResource(restore.messageRes, it) } ?: stringResource(restore.messageRes)
                        Text(text, color = MaterialTheme.colorScheme.error)
                    }
                    RestoreState.Done -> Text(stringResource(R.string.restore_done))
                    else -> Unit
                }
            }
        }
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(AppSpacing.cardPadding), verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
                KbzhulikLogo(
                    Modifier.size(72.dp).align(Alignment.CenterHorizontally),
                    contentDescription = stringResource(R.string.app_name),
                )
                Text(stringResource(R.string.app_version, BuildConfig.VERSION_NAME))
                Text(
                    stringResource(R.string.update_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                UpdateStatus(state.update)
                val update = state.update
                if (update is UpdateState.Downloading) DownloadProgress(update.percent)
                val buttonEnabled = update !is UpdateState.Checking && update !is UpdateState.Downloading
                SecondaryButton(
                    text = updateButtonText(update),
                    onClick = {
                        when (update) {
                            is UpdateState.Available -> viewModel.downloadUpdate()
                            is UpdateState.Ready -> if (ApkInstall.canRequest(context)) {
                                launchInstall()
                            } else {
                                viewModel.noteInstallPermissionNeeded()
                                permissionLauncher.launch(ApkInstall.permissionIntent(context))
                            }
                            else -> viewModel.checkForUpdate()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = buttonEnabled,
                )
            }
        }
    }

    (state.restore as? RestoreState.Confirm)?.let { confirm ->
        ConfirmDialog(
            title = stringResource(R.string.restore_confirm_title),
            confirmLabel = stringResource(if (state.busy) R.string.restore_replacing else R.string.restore_replace),
            danger = true,
            busy = state.busy,
            onConfirm = viewModel::confirmRestore,
            onDismiss = viewModel::cancelRestore,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
                SummaryLines(confirm.summary)
                Text(stringResource(R.string.restore_confirm_message))
            }
        }
    }
}

@Composable
private fun DownloadProgress(percent: Int?) {
    if (percent == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
    } else {
        LinearProgressIndicator(
            progress = { percent / 100f },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun updateButtonText(update: UpdateState): String = when (update) {
    UpdateState.Checking -> stringResource(R.string.update_checking)
    is UpdateState.Downloading -> update.percent?.let { stringResource(R.string.update_downloading_percent, it) }
        ?: stringResource(R.string.update_downloading)
    is UpdateState.Available -> stringResource(R.string.update_download)
    is UpdateState.Ready -> stringResource(R.string.update_install)
    else -> stringResource(R.string.update_check)
}

@Composable
private fun UpdateStatus(update: UpdateState) {
    when (update) {
        UpdateState.UpToDate -> Text(
            stringResource(R.string.update_none),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        is UpdateState.Available -> Text(stringResource(R.string.update_available, update.versionName))
        is UpdateState.Ready -> Text(
            text = if (update.permissionHint) {
                stringResource(R.string.update_allow_install)
            } else {
                stringResource(R.string.update_ready, update.versionName)
            },
            color = if (update.permissionHint) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        is UpdateState.Failed -> Text(stringResource(update.messageRes), color = MaterialTheme.colorScheme.error)
        else -> Unit
    }
}

@Composable
private fun SummaryLines(summary: BackupSummary) {
    // Приложение только на русском: формы числительных не зависят от языка системы.
    val context = LocalContext.current
    val resources = remember(context) {
        val config = android.content.res.Configuration()
        config.setLocale(java.util.Locale.forLanguageTag("ru"))
        context.createConfigurationContext(config).resources
    }
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.related)) {
        Text(resources.getQuantityString(R.plurals.restore_products, summary.products, summary.products))
        Text(resources.getQuantityString(R.plurals.restore_recipes, summary.recipes, summary.recipes))
        Text(resources.getQuantityString(R.plurals.restore_entries, summary.entries, summary.entries))
        Text(resources.getQuantityString(R.plurals.restore_weights, summary.weights, summary.weights))
        if (summary.archived > 0) Text(stringResource(R.string.restore_archived, summary.archived))
    }
}

@Composable
private fun ThemeChoice(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val options = listOf(
        ThemeMode.System to R.string.theme_system,
        ThemeMode.Light to R.string.theme_light,
        ThemeMode.Dark to R.string.theme_dark,
    )
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (mode, label) ->
            SegmentedButton(
                selected = selected == mode,
                onClick = { onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size, MaterialTheme.shapes.large),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(label)) }
        }
    }
}
