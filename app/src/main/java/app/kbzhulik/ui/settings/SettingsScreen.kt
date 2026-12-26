package app.kbzhulik.ui.settings

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import app.kbzhulik.BuildConfig
import app.kbzhulik.R
import app.kbzhulik.data.ApkInstall
import app.kbzhulik.data.HapticEvent
import app.kbzhulik.data.LauncherIcon
import app.kbzhulik.domain.AccentPosition
import app.kbzhulik.domain.Backup
import app.kbzhulik.domain.BackupSummary
import app.kbzhulik.appContainer
import app.kbzhulik.data.BackupIssue
import java.text.DateFormat
import java.util.Date
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.FoodLabel
import app.kbzhulik.domain.GoalAssessment
import app.kbzhulik.domain.GoalCondition
import app.kbzhulik.domain.GoalMode
import app.kbzhulik.domain.NutrientMetric
import app.kbzhulik.domain.Nutrients
import app.kbzhulik.domain.Nutrition
import app.kbzhulik.domain.ThemeMode
import app.kbzhulik.ui.theme.colors
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import app.kbzhulik.domain.foodLabels
import app.kbzhulik.ui.common.AppCard
import app.kbzhulik.ui.common.AppIcons
import app.kbzhulik.ui.common.ConfirmDialog
import app.kbzhulik.ui.common.FoodLabelLegend
import app.kbzhulik.ui.common.FoodRow
import app.kbzhulik.ui.common.KbzhulikLogo
import app.kbzhulik.ui.common.NutrientTotals
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.SecondaryButton
import app.kbzhulik.ui.common.descriptionRes
import app.kbzhulik.ui.common.pinnedHeaderGlass
import app.kbzhulik.ui.diary.DaySummary
import app.kbzhulik.ui.diary.EntryCard
import app.kbzhulik.ui.diary.GoalLinePreview
import app.kbzhulik.ui.diary.diaryHeaderBlurIntensity
import app.kbzhulik.ui.theme.AppSpacing
import app.kbzhulik.ui.theme.LocalAccentPosition
import app.kbzhulik.ui.theme.LocalColoredFoodIcons
import app.kbzhulik.ui.theme.LocalColoredFoodLabels
import app.kbzhulik.ui.topLevelContentPadding
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsPage(
    title: String,
    onBack: (() -> Unit)? = null,
    scroll: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val haze = rememberHazeState()
    val density = LocalDensity.current
    var headerHeight by remember { mutableIntStateOf(0) }
    val spacing = if (onBack == null) AppSpacing.cards else AppSpacing.group
    val bottom = if (onBack == null) topLevelContentPadding().calculateBottomPadding() else AppSpacing.group

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().hazeSource(haze).verticalScroll(scroll)
                .padding(top = with(density) { headerHeight.toDp() }, bottom = bottom)
                .padding(horizontal = AppSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content,
        )
        Column(
            Modifier.fillMaxWidth().onSizeChanged { headerHeight = it.height }
                .pointerInput(Unit) {} // Не передавать нажатия строкам под шапкой.
                .pinnedHeaderGlass(haze) {
                    diaryHeaderBlurIntensity(scroll.maxValue > 0, 0, scroll.value / density.density)
                }
                .padding(bottom = spacing),
        ) {
            if (onBack == null) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
                        .padding(horizontal = AppSpacing.screen).padding(top = AppSpacing.screen)
                        .semantics { heading() },
                )
            } else {
                TopAppBar(
                    title = { Text(title, Modifier.semantics { heading() }) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(AppIcons.ArrowLeft, contentDescription = stringResource(R.string.back))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                )
            }
        }
    }
}

@Composable
fun SettingsScreen(
    onDiarySettings: () -> Unit,
    onStatistics: () -> Unit,
    onAppearance: () -> Unit,
    onFoodIcons: () -> Unit,
    onHaptics: () -> Unit,
    onBackup: () -> Unit,
    onAbout: () -> Unit,
) {
    val divider = Modifier.padding(horizontal = AppSpacing.cardPadding)
    SettingsPage(stringResource(R.string.settings_title)) {
        SettingsHeading(R.string.settings_tracking, first = true)
        AppCard(Modifier.fillMaxWidth()) {
            SettingsRow(AppIcons.NotebookPen, stringResource(R.string.nav_diary), onDiarySettings)
            HorizontalDivider(divider)
            SettingsRow(AppIcons.ChartColumn, stringResource(R.string.diary_statistics), onStatistics)
        }
        SettingsHeading(R.string.settings_general)
        AppCard(Modifier.fillMaxWidth()) {
            SettingsRow(AppIcons.Palette, stringResource(R.string.appearance_title), onAppearance)
            HorizontalDivider(divider)
            SettingsRow(AppIcons.Apple, stringResource(R.string.food_icons_title), onFoodIcons)
            HorizontalDivider(divider)
            SettingsRow(AppIcons.Vibrate, stringResource(R.string.haptics_title), onHaptics)
        }
        SettingsHeading(R.string.settings_data)
        AppCard(Modifier.fillMaxWidth()) {
            SettingsRow(AppIcons.DatabaseBackup, stringResource(R.string.backup_title), onBackup)
            HorizontalDivider(divider)
            SettingsRow(
                AppIcons.BookOpen, stringResource(R.string.about_title), onAbout,
                stringResource(R.string.app_version, BuildConfig.VERSION_NAME),
            )
        }
    }
}

@Composable
private fun SettingsHeading(
    @androidx.annotation.StringRes label: Int,
    modifier: Modifier = Modifier,
    first: Boolean = false,
) {
    Text(
        stringResource(label),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(top = if (first) 0.dp else AppSpacing.cards).semantics { heading() },
    )
}

@Composable
fun AboutScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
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
    LaunchedEffect(state.update, lifecycleState) {
        if (lifecycleState != Lifecycle.State.RESUMED) return@LaunchedEffect
        val ready = state.update as? UpdateState.Ready ?: return@LaunchedEffect
        if (!ready.promptInstall) return@LaunchedEffect
        if (ApkInstall.canRequest(context)) {
            launchInstall()
        } else {
            viewModel.noteInstallPermissionNeeded()
            permissionLauncher.launch(ApkInstall.permissionIntent(context))
        }
    }

    SettingsPage(stringResource(R.string.about_title), onBack) {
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
}

@Composable
private fun SettingsRow(
    icon: ImageVector?,
    title: String,
    onClick: () -> Unit,
    summary: String? = null,
) {
    val action = Modifier.clickable(role = Role.Button, onClick = onClick)
    Row(
        modifier = Modifier.fillMaxWidth().then(action).padding(AppSpacing.cardPadding),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.cards),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (summary != null) {
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(
            AppIcons.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(AppIcons.Auxiliary),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ThemeChoices(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val systemDark = isSystemInDarkTheme()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 304.dp * LocalDensity.current.fontScale) 2 else 1
        Column(Modifier.selectableGroup()) {
            themeOptions.chunked(columns).forEach { choices ->
                Row(Modifier.fillMaxWidth()) {
                    choices.forEach { (mode, label) ->
                        Row(
                            Modifier.weight(1f).heightIn(min = 48.dp)
                                .selectable(selected == mode, role = Role.RadioButton, onClick = { onSelect(mode) }),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.group),
                        ) {
                            RadioButton(selected == mode, onClick = null)
                            val scheme = mode.palette(systemDark).colors
                            Canvas(Modifier.size(24.dp, 32.dp)) {
                                val radius = CornerRadius(5.dp.toPx())
                                drawRoundRect(scheme.surface, cornerRadius = radius)
                                drawRoundRect(scheme.outline, cornerRadius = radius, style = Stroke(1.dp.toPx()))
                                for (y in listOf(5f, 17f)) {
                                    drawRoundRect(
                                        scheme.surfaceContainerHigh,
                                        Offset(4.dp.toPx(), y.dp.toPx()),
                                        Size(16.dp.toPx(), 10.dp.toPx()),
                                        CornerRadius(2.dp.toPx()),
                                    )
                                }
                            }
                            Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

private val themeOptions = listOf(
    ThemeMode.System to R.string.theme_system,
    ThemeMode.Light to R.string.theme_light,
    ThemeMode.Dark to R.string.theme_dark,
    ThemeMode.Amoled to R.string.theme_amoled,
)

private val accentOptions = listOf(
    AccentPosition.Top to R.string.accent_top,
    AccentPosition.Center to R.string.accent_center,
    AccentPosition.Bottom to R.string.accent_bottom,
    AccentPosition.None to R.string.accent_none,
)

private fun cardsLabel(compact: Boolean) =
    if (compact) R.string.entry_cards_compact else R.string.entry_cards_detailed

@Composable
fun StatisticsSettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val gradient by viewModel.goalGradient.collectAsStateWithLifecycle()
    SettingsPage(stringResource(R.string.diary_statistics), onBack) {
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(AppSpacing.cardPadding), verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
                Text(stringResource(R.string.stats_goal_style), style = MaterialTheme.typography.titleMedium)
                GoalLinePreview(gradient)
                SettingsChoice(
                    gradient, viewModel::setGoalGradient,
                    listOf(false to R.string.stats_goal_dashed, true to R.string.stats_goal_gradient),
                    segmentedWidth = 408,
                )
            }
        }
    }
}

@Composable
fun FoodIconsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val showLabels by viewModel.showFoodLabels.collectAsStateWithLifecycle()
    val compact by viewModel.compactCards.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf(FoodLabel.Protein) }
    val example = remember(selected) { selected.example() }
    val productLabels = if (showLabels) foodLabels(example.productPer100) else emptySet()
    val recipeLabels = if (showLabels) foodLabels(example.recipePer100) else emptySet()
    SettingsPage(stringResource(R.string.food_icons_title), onBack) {
        SettingsHeading(R.string.food_labels, first = true)
        AppCard(Modifier.fillMaxWidth()) {
            SettingsSwitch(R.string.show_food_labels, showLabels, viewModel::setShowFoodLabels)
            HorizontalDivider(Modifier.padding(horizontal = AppSpacing.cardPadding))
            SettingsSwitch(R.string.colored_food_labels, LocalColoredFoodLabels.current, viewModel::setColoredFoodLabels)
            Text(
                stringResource(if (showLabels) R.string.food_example_hint else R.string.food_labels_hidden),
                Modifier.padding(horizontal = AppSpacing.cardPadding),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FoodLabelLegend(selected) { selected = it }
        }
        Text(stringResource(R.string.nav_diary), style = MaterialTheme.typography.titleSmall)
        EntryCard(
            name = stringResource(example.product),
            grams = 100.0,
            nutrients = example.productPer100,
            compact = compact,
            labels = productLabels,
        )
        Text(stringResource(R.string.nav_dictionary), style = MaterialTheme.typography.titleSmall)
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(AppSpacing.cardPadding), verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
                FoodRow(FoodKind.Product, stringResource(example.product), per100 = example.productPer100, labels = productLabels)
                HorizontalDivider()
                FoodRow(FoodKind.Recipe, stringResource(example.recipe), per100 = example.recipePer100, labels = recipeLabels)
            }
        }
        SettingsHeading(R.string.food_kind_icons)
        AppCard(Modifier.fillMaxWidth()) {
            SettingsSwitch(R.string.colored_food_icons, LocalColoredFoodIcons.current, viewModel::setColoredFoodIcons)
        }
    }
}

private fun iconLabel(icon: LauncherIcon) = when (icon) {
    LauncherIcon.Green -> R.string.app_icon_green
    LauncherIcon.Dark -> R.string.app_icon_dark
}

@Composable
private fun SampleEntry(compact: Boolean, showLabels: Boolean) {
    val samplePer100 = Nutrients(154.0, 9.8, 3.5, 20.8)
    val sampleGrams = 250.0
    EntryCard(
        name = stringResource(R.string.entry_sample),
        grams = sampleGrams,
        nutrients = Nutrition.portion(samplePer100, sampleGrams),
        labels = if (showLabels) foodLabels(samplePer100) else emptySet(),
        compact = compact,
    )
}

@Composable
fun AppearanceScreen(viewModel: SettingsViewModel, openAccents: Boolean, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scroll = rememberScrollState()
    val showLabels by viewModel.showFoodLabels.collectAsStateWithLifecycle()
    val goalLines by viewModel.goalLines.collectAsStateWithLifecycle()
    val position = LocalAccentPosition.current
    var accentOffset by rememberSaveable { mutableIntStateOf(if (openAccents) -1 else 0) }
    LaunchedEffect(accentOffset) {
        if (accentOffset > 0) {
            scroll.scrollTo(accentOffset)
            accentOffset = 0
        }
    }
    SettingsPage(stringResource(R.string.appearance_title), onBack, scroll) {
        SettingsHeading(R.string.theme_title, first = true)
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(AppSpacing.cardPadding), verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
                ThemeChoices(state.themeMode, viewModel::setThemeMode)
                if (state.themeMode == ThemeMode.System) {
                    Text(
                        stringResource(if (isSystemInDarkTheme()) R.string.theme_device_dark else R.string.theme_device_light),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        SettingsHeading(R.string.color_accents, Modifier.onPlaced {
            if (accentOffset < 0) accentOffset = it.positionInParent().y.toInt()
        })
        DaySummary(CompletedDayExample.totals, weightKg = 72.5, goals = CompletedDayExample.goals(goalLines))
        SampleEntry(compact = false, showLabels = showLabels)
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(AppSpacing.cardPadding), verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
                SettingsChoice(position, viewModel::setAccentPosition, accentOptions, segmentedWidth = 520)
                if (position == AccentPosition.None) {
                    Text(
                        stringResource(R.string.hidden_goal_lines),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        SettingsHeading(R.string.widget_title)
        WidgetTransparencyCard(viewModel)
        SettingsHeading(R.string.app_icon_title)
        Text(stringResource(R.string.app_icon_action), style = MaterialTheme.typography.bodyMedium)
        AppCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().selectableGroup()) {
                for (icon in LauncherIcon.entries) {
                    val selected = state.launcherIcon == icon
                    val preview = remember(context, icon) {
                        val id = if (icon == LauncherIcon.Green) R.mipmap.ic_kbzhulik else R.mipmap.ic_kbzhulik_dark
                        checkNotNull(context.getDrawable(id)).toBitmap().asImageBitmap()
                    }
                    Column(
                        Modifier.weight(1f)
                            .selectable(selected, role = Role.RadioButton, onClick = { viewModel.setLauncherIcon(icon) })
                            .padding(vertical = AppSpacing.cards),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.group),
                    ) {
                        Image(preview, contentDescription = stringResource(iconLabel(icon)), modifier = Modifier.size(56.dp))
                        Box(Modifier.size(AppIcons.Auxiliary)) {
                            if (selected) {
                                Icon(AppIcons.GoalMet, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
        if (state.launcherIcon == null || state.iconChangeFailed) {
            val error = if (state.launcherIcon == null) R.string.app_icon_unknown else R.string.app_icon_error
            Text(stringResource(error), color = MaterialTheme.colorScheme.error)
        }
        Text(stringResource(R.string.app_icon_hint), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DiaryCards(viewModel: SettingsViewModel) {
    val compactCards by viewModel.compactCards.collectAsStateWithLifecycle()
    val showLabels by viewModel.showFoodLabels.collectAsStateWithLifecycle()
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(AppSpacing.cards)) {
        for (compact in listOf(false, true)) {
            val selected = compactCards == compact
            Column(
                Modifier.fillMaxWidth()
                    .selectable(selected, role = Role.RadioButton, onClick = { viewModel.setCompactCards(compact) }),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.group),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.group),
                ) {
                    RadioButton(selected, onClick = null)
                    Text(stringResource(cardsLabel(compact)))
                }
                SampleEntry(compact, showLabels)
            }
        }
    }
}

internal object PortionExample {
    private val per100 = Nutrients(150.0, 12.0, 6.0, 12.0)
    private val before = Nutrients(1200.0, 75.0, 40.0, 135.0)

    fun portion(grams: Int) = Nutrition.portion(per100, grams.toDouble())
    fun dayBase(showTotals: Boolean) = if (showTotals) before else null
}

@Composable
private fun PortionPreview(showTotals: Boolean) {
    var grams by rememberSaveable { mutableIntStateOf(100) }
    Column(
        Modifier.padding(AppSpacing.cardPadding),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.group),
    ) {
        Text(
            stringResource(if (showTotals) R.string.portion_example_day else R.string.portion_example),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SettingsChoice(
            selected = grams,
            onSelect = { grams = it },
            options = listOf(100 to R.string.portion_example_100, 200 to R.string.portion_example_200),
            segmentedWidth = 216,
        )
        NutrientTotals(PortionExample.portion(grams), dayBase = PortionExample.dayBase(showTotals))
    }
}

internal object CompletedDayExample {
    val totals = Nutrients(1500.0, 105.0, 60.0, 135.0)
    private val goals = mapOf(
        NutrientMetric.Calories to GoalCondition(GoalMode.Minimum, lower = 2000.0),
        NutrientMetric.Protein to GoalCondition(GoalMode.Minimum, lower = 100.0),
        NutrientMetric.Fat to GoalCondition(GoalMode.Maximum, upper = 50.0),
    )
    private val statuses = goals.mapValues { (metric, goal) ->
        GoalAssessment.status(goal, metric.valueIn(totals), hasFood = true, isCompletedDay = true)
    }

    fun goals(showLines: Boolean) = if (showLines) goals else emptyMap()
    fun statuses(showSigns: Boolean) = statuses.takeIf { showSigns }
}

@Composable
private fun DailyTotalsExample(lines: Boolean, signs: Boolean) {
    var selected by rememberSaveable { mutableStateOf<NutrientMetric?>(null) }
    Column(
        Modifier.padding(AppSpacing.cardPadding),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.group),
    ) {
        Text(
            stringResource(if (signs) R.string.day_example_signs else R.string.day_example),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        NutrientTotals(
            CompletedDayExample.totals,
            goals = CompletedDayExample.goals(lines),
            statuses = CompletedDayExample.statuses(signs),
            onGoalClick = { selected = it },
        )
    }
    val metric = selected ?: return
    val explanation = when (metric) {
        NutrientMetric.Calories -> R.string.example_calories
        NutrientMetric.Protein -> R.string.example_protein
        NutrientMetric.Fat -> R.string.example_fat
        NutrientMetric.Carbs -> return
    }
    val title = CompletedDayExample.statuses(signs)?.get(metric)?.descriptionRes ?: return
    AlertDialog(
        onDismissRequest = { selected = null },
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(explanation)) },
        confirmButton = {
            TextButton(onClick = { selected = null }) { Text(stringResource(android.R.string.ok)) }
        },
    )
}

@Composable
fun DiarySettingsScreen(viewModel: SettingsViewModel, onGoals: () -> Unit, onAccents: () -> Unit, onBack: () -> Unit) {
    val totals by viewModel.portionTotals.collectAsStateWithLifecycle()
    val signs by viewModel.goalSigns.collectAsStateWithLifecycle()
    val enabled by viewModel.goalLines.collectAsStateWithLifecycle()
    SettingsPage(stringResource(R.string.nav_diary), onBack) {
        SettingsHeading(R.string.daily_totals_title, first = true)
        AppCard(Modifier.fillMaxWidth()) {
            DailyTotalsExample(enabled, signs)
            if (LocalAccentPosition.current == AccentPosition.None) {
                SettingsRow(null, stringResource(R.string.choose_accents), onAccents, stringResource(R.string.hidden_goal_lines))
            } else {
                SettingsSwitch(R.string.diary_goal_lines, enabled, viewModel::setGoalLines)
            }
            SettingsSwitch(R.string.diary_goal_signs, signs, viewModel::setGoalSigns)
        }
        SettingsHeading(R.string.entry_cards_title)
        DiaryCards(viewModel)
        SettingsHeading(R.string.portion_settings_title)
        AppCard(Modifier.fillMaxWidth()) {
            PortionPreview(totals)
            SettingsSwitch(R.string.diary_portion_totals, totals, viewModel::setPortionTotals)
        }
        AppCard(Modifier.fillMaxWidth()) {
            SettingsRow(null, stringResource(R.string.edit_today_goals), onGoals)
        }
    }
}

@Composable
private fun SettingsSwitch(@androidx.annotation.StringRes label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = AppSpacing.cardPadding, vertical = AppSpacing.group)
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.group),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Switch(checked = checked, onCheckedChange = null)
    }
}

private val hapticOptions = listOf(
    HapticEvent.Day to R.string.haptics_day,
    HapticEvent.Weight to R.string.haptics_weight,
    HapticEvent.Food to R.string.haptics_food,
    HapticEvent.Goal to R.string.haptics_goal,
    HapticEvent.Period to R.string.haptics_period,
)

@Composable
fun HapticsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val enabled by viewModel.haptics.collectAsStateWithLifecycle()
    SettingsPage(stringResource(R.string.haptics_title), onBack) {
        Text(
            stringResource(R.string.haptics_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        hapticOptions.forEach { (event, label) ->
            AppCard(Modifier.fillMaxWidth()) {
                SettingsSwitch(label, event in enabled) { viewModel.setHaptic(event, it) }
                HapticExample(event)
            }
        }
    }
}

@Composable
fun BackupScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    var retry by remember { mutableIntStateOf(0) }
    val device by produceState<Result<BackupSummary>?>(null, viewModel, retry, state.restore == RestoreState.Done) {
        value = null
        value = viewModel.deviceSummary()
    }
    val summary = device?.getOrNull()
    // Системные диалоги «Файлы». Отмена возвращает null и не считается ошибкой.
    val createDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.export(uri)
    }
    val openDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.readBackup(uri)
    }
    val context = LocalContext.current
    LaunchedEffect(state.pendingShare?.token, lifecycleState) {
        if (lifecycleState != Lifecycle.State.RESUMED) return@LaunchedEffect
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

    SettingsPage(stringResource(R.string.backup_title), onBack) {
        SettingsHeading(R.string.create_backup_title, first = true)
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(AppSpacing.cardPadding), verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
                when {
                    summary != null -> BackupTable(summary)
                    device == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    else -> {
                        Text(stringResource(R.string.backup_summary_error), color = MaterialTheme.colorScheme.error)
                        SecondaryButton(stringResource(R.string.retry), { retry++ })
                    }
                }
                PrimaryButton(
                    stringResource(R.string.save_to_device),
                    { createDocument.launch(Backup.filename(DateKeys.today())) },
                )
                state.exportMessage?.let { Text(stringResource(it)) }
                SecondaryButton(
                    stringResource(R.string.share_backup),
                    viewModel::share,
                    Modifier.fillMaxWidth(),
                )
                state.shareMessage?.let {
                    Text(stringResource(it), color = MaterialTheme.colorScheme.error)
                }
            }
        }
        AutoBackupCard()
        SettingsHeading(R.string.restore_title)
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(AppSpacing.cardPadding), verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
                SecondaryButton(
                    stringResource(R.string.restore_from_file),
                    { openDocument.launch(arrayOf("*/*")) },
                    Modifier.fillMaxWidth(),
                    enabled = summary != null && !state.busy,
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
    }

    val confirm = state.restore as? RestoreState.Confirm
    if (confirm != null && summary != null) {
        ConfirmDialog(
            title = stringResource(R.string.restore_confirm_title),
            confirmLabel = stringResource(if (state.busy) R.string.restore_replacing else R.string.restore_replace),
            danger = true,
            busy = state.busy,
            onConfirm = viewModel::confirmRestore,
            onDismiss = viewModel::cancelRestore,
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.group),
            ) {
                BackupTable(summary, confirm.summary)
                Text(stringResource(R.string.restore_confirm_message))
                if (confirm.summary.goalChanges == 0) {
                    Text(stringResource(R.string.restore_clear_goals), color = MaterialTheme.colorScheme.error)
                }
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
        is UpdateState.Available -> Text(stringResource(R.string.update_available, update.release.versionName))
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
private fun BackupTable(device: BackupSummary, file: BackupSummary? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.related)) {
        if (file != null) {
            BackupRow("", stringResource(R.string.backup_device), stringResource(R.string.backup_file))
            HorizontalDivider()
        }
        BackupRow(stringResource(R.string.backup_products), device.products.toString(), file?.products?.toString())
        BackupRow(stringResource(R.string.backup_recipes), device.recipes.toString(), file?.recipes?.toString())
        BackupRow(stringResource(R.string.backup_archived), device.archived.toString(), file?.archived?.toString())
        HorizontalDivider()
        BackupRow(stringResource(R.string.backup_entries), device.entries.toString(), file?.entries?.toString())
        BackupRow(stringResource(R.string.backup_weights), device.weights.toString(), file?.weights?.toString())
        BackupRow(stringResource(R.string.backup_goals), device.goalChanges.toString(), file?.goalChanges?.toString())
    }
}

@Composable
private fun BackupRow(label: String, device: String, file: String?) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.related),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1.6f), style = MaterialTheme.typography.bodyMedium)
        Text(device, Modifier.weight(1f), textAlign = TextAlign.End, style = MaterialTheme.typography.labelLarge)
        if (file != null) {
            Text(file, Modifier.weight(1f), textAlign = TextAlign.End, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun <T> SettingsChoice(
    selected: T,
    onSelect: (T) -> Unit,
    options: List<Pair<T, Int>>,
    segmentedWidth: Int,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < segmentedWidth.dp * LocalDensity.current.fontScale) {
            Column(Modifier.selectableGroup()) {
                options.forEach { (mode, label) ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .selectable(selected == mode, role = Role.RadioButton, onClick = { onSelect(mode) }),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.cards),
                    ) {
                        RadioButton(selected == mode, onClick = null)
                        Text(stringResource(label))
                    }
                }
            }
        } else {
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
    }
}

@Composable
private fun AutoBackupCard() {
    val backups = LocalContext.current.appContainer.autoBackups
    val state by backups.state.collectAsStateWithLifecycle()
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    LaunchedEffect(lifecycleState) {
        if (lifecycleState == Lifecycle.State.RESUMED) backups.checkAccess()
    }
    val choose = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) backups.configure(enabled = true, folder = uri)
    }
    SettingsHeading(R.string.auto_title)
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(AppSpacing.cardPadding), verticalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
            SettingsSwitch(R.string.auto_enable, state.enabled) { enabled ->
                if (enabled && state.folder.isEmpty()) choose.launch(null) else backups.configure(enabled = enabled)
            }
            if (state.enabled) {
                Text(android.net.Uri.parse(state.folder).lastPathSegment.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                SecondaryButton(
                    stringResource(if (state.issue == BackupIssue.ACCESS) R.string.auto_reselect else R.string.auto_change),
                    { choose.launch(null) }, Modifier.fillMaxWidth(), enabled = !state.running,
                )
                Text(stringResource(R.string.auto_days), style = MaterialTheme.typography.titleSmall)
                SettingsChoice(
                    state.days, { backups.configure(days = it) },
                    listOf(1 to R.string.auto_daily, 3 to R.string.auto_three, 7 to R.string.auto_week), 360,
                )
                val context = LocalContext.current
                val hour = state.minute / 60
                val minute = state.minute % 60
                SecondaryButton(
                    stringResource(R.string.auto_time, hour, minute),
                    {
                        android.app.TimePickerDialog(
                            context, { _, h, m -> backups.configure(minute = h * 60 + m) }, hour, minute, true,
                        ).show()
                    },
                    Modifier.fillMaxWidth(),
                )
                if (state.nextAt > 0) {
                    val planned = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(state.nextAt))
                    Text(stringResource(R.string.auto_next, planned), style = MaterialTheme.typography.bodyMedium)
                }
                Text(stringResource(R.string.auto_limit), style = MaterialTheme.typography.titleSmall)
                SettingsChoice(
                    state.limit, { backups.configure(limit = it) },
                    listOf(3 to R.string.auto_3, 7 to R.string.auto_7, 14 to R.string.auto_14, 30 to R.string.auto_30), 220,
                )
                if (state.running) LinearProgressIndicator(Modifier.fillMaxWidth())
                SecondaryButton(
                    stringResource(R.string.auto_now), { backups.runNow() }, Modifier.fillMaxWidth(), enabled = !state.running,
                )
            }
            if (state.last > 0) {
                Text(stringResource(R.string.auto_last, DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(state.last))))
            }
            state.issue?.let {
                val message = when (it) {
                    BackupIssue.ACCESS -> R.string.auto_access
                    BackupIssue.INVALID -> R.string.auto_invalid
                    BackupIssue.WRITE -> R.string.auto_error
                    BackupIssue.CLEANUP -> R.string.auto_cleanup
                    BackupIssue.SCHEDULE -> R.string.auto_schedule
                }
                Text(stringResource(message), color = MaterialTheme.colorScheme.error)
            }
            Text(stringResource(R.string.auto_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
