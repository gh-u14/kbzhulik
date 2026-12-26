package app.kbzhulik.ui

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.lerp
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.kbzhulik.BuildConfig
import app.kbzhulik.R
import app.kbzhulik.appContainer
import app.kbzhulik.domain.BodyWeight
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.ui.common.AppIcons
import app.kbzhulik.ui.common.bottomScrim
import app.kbzhulik.ui.diary.GoalsScreen
import app.kbzhulik.ui.diary.GoalStatisticsScreen
import app.kbzhulik.ui.diary.FoodStatisticsScreen
import app.kbzhulik.ui.diary.StatisticsScreen
import kotlinx.coroutines.Dispatchers
import app.kbzhulik.ui.diary.WeightPickerSheet
import app.kbzhulik.ui.diary.DiaryRoute
import app.kbzhulik.ui.diary.DiaryViewModel
import app.kbzhulik.ui.dictionary.ArchiveScreen
import app.kbzhulik.ui.dictionary.ArchiveViewModel
import app.kbzhulik.ui.dictionary.DictionaryScreen
import app.kbzhulik.ui.dictionary.FoodEditorResult
import app.kbzhulik.ui.dictionary.FoodEditorScreen
import app.kbzhulik.ui.dictionary.FoodEditorViewModel
import app.kbzhulik.ui.food.AddFoodScreen
import app.kbzhulik.ui.food.ManualMealScreen
import app.kbzhulik.ui.food.EntryEditorScreen
import app.kbzhulik.ui.food.EntryEditorViewModel
import app.kbzhulik.ui.food.FoodListViewModel
import app.kbzhulik.ui.food.FoodPickerScreen
import app.kbzhulik.ui.food.RepeatScreen
import app.kbzhulik.ui.food.RepeatViewModel
import app.kbzhulik.ui.food.PortionScreen
import app.kbzhulik.ui.food.PortionViewModel
import app.kbzhulik.ui.settings.AboutScreen
import app.kbzhulik.ui.settings.FoodIconsScreen
import app.kbzhulik.ui.settings.StatisticsSettingsScreen
import app.kbzhulik.ui.settings.AppearanceScreen
import app.kbzhulik.ui.settings.BackupScreen
import app.kbzhulik.ui.settings.DiarySettingsScreen
import app.kbzhulik.ui.settings.HapticsScreen
import app.kbzhulik.ui.settings.SettingsScreen
import app.kbzhulik.ui.settings.SettingsViewModel
import app.kbzhulik.ui.theme.AppSpacing
import app.kbzhulik.ui.theme.CapsuleShape
import app.kbzhulik.ui.theme.LocalKbzhulikDarkTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

private object Routes {
    const val DIARY = "diary"
    const val APPEARANCE = "settings/appearance"
    const val FOOD_ICONS = "settings/food-icons"
    const val STATISTICS_SETTINGS = "settings/statistics"
    const val ABOUT = "settings/about"
    const val DIARY_SETTINGS = "settings/diary"
    const val HAPTICS = "settings/haptics"
    const val BACKUP = "settings/backup"
    const val ARCHIVE = "archive"
    const val GOAL_STATS = "goalStatistics"
    const val FOOD_STATS = "foodStatistics/{kind}/{id}"
    fun foodStats(kind: FoodKind, id: String) = "foodStatistics/${kind.json}/${Uri.encode(id)}"
    const val STATISTICS = "statistics/{date}"
    fun statistics(date: String) = "statistics/$date"
    const val GOALS = "goals/{date}"
    fun goals(date: String) = "goals/$date"
    const val MANUAL = "manual/{date}"
    const val ADD = "add/{date}"
    const val PORTION = "portion/{date}/{kind}/{id}"
    const val REPEAT = "repeat?ids={ids}"
    const val ENTRY = "entry/{entryId}"
    const val PICK = "pick"
    const val EDITOR = "editor/{kind}?id={id}&copyFrom={copyFrom}&name={name}&date={date}&forEntry={forEntry}"

    fun manual(date: String) = "manual/$date"
    fun add(date: String) = "add/$date"
    fun portion(date: String, kind: FoodKind, id: String) = "portion/$date/${kind.json}/${Uri.encode(id)}"
    fun repeat(ids: List<String>) = ids.joinToString("&", prefix = "repeat?") { "ids=${Uri.encode(it)}" }
    fun entry(id: String) = "entry/${Uri.encode(id)}"

    fun editor(kind: FoodKind, id: String? = null, name: String? = null, date: String? = null, forEntry: Boolean = false, copyFrom: String? = null): String {
        val query = buildList {
            if (copyFrom != null) add("copyFrom=${Uri.encode(copyFrom)}")
            if (id != null) add("id=${Uri.encode(id)}")
            if (!name.isNullOrEmpty()) add("name=${Uri.encode(name)}")
            if (date != null) add("date=$date")
            if (forEntry) add("forEntry=true")
        }
        return "editor/${kind.json}" + if (query.isEmpty()) "" else "?" + query.joinToString("&")
    }
}

private class TopLevel(val labelRes: Int, val icon: ImageVector)

private val topLevel = listOf(
    TopLevel(R.string.nav_diary, AppIcons.NotebookPen),
    TopLevel(R.string.nav_dictionary, AppIcons.BookOpen),
    TopLevel(R.string.nav_settings, AppIcons.Settings),
)

/**
 * Нижний запас прокрутки дневника, словаря и настроек: высота капсулы, зазор 8 dp,
 * inset системной панели и ещё [CapsuleListGap], чтобы последний элемент не упирался в капсулу.
 * Ноль при открытой клавиатуре и на маршрутах без капсулы. Это не обрезка списка.
 */
internal val LocalNavigationScrollSpare = compositionLocalOf { 0.dp }

@Composable
internal fun topLevelContentPadding(): PaddingValues {
    val spare = LocalNavigationScrollSpare.current
    return PaddingValues(
        start = AppSpacing.screen,
        top = AppSpacing.screen,
        end = AppSpacing.screen,
        bottom = if (spare > 0.dp) spare else AppSpacing.screen,
    )
}

@Composable
fun AppRoot(diary: DiaryViewModel, shortcut: String? = null) {
    val controller = rememberNavController()
    AppNavHost(controller, diary, Modifier.fillMaxSize())

    var weightDate by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(shortcut) {
        val today = diary.state.value.date // При новом запуске дневник уже создан на сегодня.
        when (shortcut) {
            "app.kbzhulik.shortcut.add" -> controller.navigate(Routes.add(today))
            "app.kbzhulik.shortcut.manual" -> controller.navigate(Routes.manual(today))
            "app.kbzhulik.shortcut.statistics" -> controller.navigate(Routes.statistics(today))
            "app.kbzhulik.shortcut.weight" -> weightDate = today
        }
    }
    weightDate?.let { date ->
        val state by diary.state.collectAsStateWithLifecycle()
        val page = state.pages[date]
        if (state.date != date || page?.loadFailed == true) {
            LaunchedEffect(date) { weightDate = null }
        } else if (page != null) {
            WeightPickerSheet(
                initial = page.storedWeightKg?.let(BodyWeight::partsOf) ?: BodyWeight.default,
                onDismiss = { weightDate = null },
                onConfirm = {
                    weightDate = null
                    diary.pickWeight(it)
                },
            )
        }
    }
}

/** Капсула и градиент принадлежат корневой странице и перекрываются вместе с ней. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MainSections(slider: SectionSlider, active: Boolean, content: @Composable (Int) -> Unit) {
    val focus = LocalFocusManager.current
    val hazeState = rememberHazeState()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val barSpace = navigationBarSpace(maxWidth)
        val imeVisible = WindowInsets.isImeVisible
        val scrollSpare = if (imeVisible) 0.dp else barSpace.scrollSpare
        CompositionLocalProvider(LocalNavigationScrollSpare provides scrollSpare) {
            Box(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
                    .imePadding()
                    .hazeSource(hazeState),
            ) {
                // Все три шапки учитывают верхний системный отступ внутри размытия.
                SectionPages(slider, active, content)
            }
        }
        AnimatedVisibility(
            visible = !imeVisible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(tween(ShortMotionMillis)),
            exit = fadeOut(tween(ShortMotionMillis)),
        ) {
            Box(
                Modifier.fillMaxWidth().height(barSpace.scrimHeight).bottomScrim(),
                contentAlignment = Alignment.BottomCenter,
            ) {
                FloatingNavigationBar(
                    slider = slider,
                    hazeState = hazeState,
                    onSelect = { section ->
                        if (!imeVisible && active && !slider.busy && section != slider.current) {
                            focus.clearFocus()
                            slider.select(section)
                        }
                    },
                )
            }
        }
    }
}

/**
 * Капсула поверх списка в пределах основного экрана.
 * Заливка прозрачная: стекло рисует [hazeEffect]
 * (светлая тема — `surfaceContainerLowest`, тёмная — `surfaceContainerHigh`, альфа [CapsuleAlpha]).
 * На API 31+ размывается фон под капсулой, не значки. Ниже — та же заливка без размытия.
 * Снизу капсула стоит на 8 dp выше системной панели независимо от высоты клавиатуры.
 */
@Composable
private fun FloatingNavigationBar(
    slider: SectionSlider,
    hazeState: HazeState,
    onSelect: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val capsule = if (LocalKbzhulikDarkTheme.current) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest
    val glass = capsule.copy(alpha = CapsuleAlpha)
    val hazeStyle = HazeStyle(
        backgroundColor = Color.Transparent,
        tints = listOf(HazeTint(glass)),
        blurRadius = CapsuleBlurRadius,
        noiseFactor = 0f,
        fallbackTint = HazeTint(glass),
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(NavigationBarDefaults.windowInsets)
            .padding(start = CapsuleSideMargin, end = CapsuleSideMargin, bottom = CapsuleBottomGap),
        shape = CapsuleShape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = CapsuleShadow,
    ) {
        BoxWithConstraints {
            val indicatorColor = scheme.primaryContainer
            val labelHeight = with(LocalDensity.current) { MaterialTheme.typography.labelMedium.lineHeight.toDp() }
            NavigationBar(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(navigationCapsuleHeight(maxWidth))
                    .hazeEffect(state = hazeState, style = hazeStyle)
                    .drawBehind {
                        val step = (size.width + NavItemSpacing.toPx()) / topLevel.size
                        val center = step * (slider.position + 0.5f) - NavItemSpacing.toPx() / 2
                        val width = 56.dp.toPx()
                        val height = NavIndicatorHeight.toPx()
                        val top = (size.height - height - NavIndicatorToLabel.toPx() - labelHeight.toPx()) / 2
                        drawRoundRect(
                            indicatorColor, Offset(center - width / 2, top),
                            Size(width, height), CornerRadius(height / 2),
                        )
                    },
                containerColor = Color.Transparent,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0, 0, 0, 0),
            ) {
                topLevel.forEachIndexed { index, item ->
                    val interactions = remember { MutableInteractionSource() }
                    NavigationBarItem(
                        selected = slider.current == index,
                        onClick = { onSelect(index) },
                        interactionSource = interactions,
                        icon = { NavigationIcon(item.icon, interactions) { slider.selectionFraction(index) } },
                        label = {
                            val fraction = slider.selectionFraction(index)
                            Text(
                                text = stringResource(item.labelRes),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = lerp(FontWeight.Normal, FontWeight.Medium, fraction),
                                color = lerp(scheme.onSurfaceVariant, scheme.onSurface, fraction),
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent),
                    )
                }
            }
        }
    }
}

@Composable
private fun NavigationIcon(
    icon: ImageVector,
    interactions: MutableInteractionSource,
    selection: () -> Float,
) {
    val pressed by interactions.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = tween(IconPressMillis),
        label = "Navigation icon press",
    )
    val scheme = MaterialTheme.colorScheme
    // В каждом векторе AppIcons один контур. Разбираем его один раз на иконку.
    val vector = remember(icon) { icon.root[0] as VectorPath }
    val path = remember(icon) { PathParser().addPathNodes(vector.pathData).toPath() }
    Canvas(
        Modifier.size(NavIconSize).graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        },
    ) {
        val fraction = selection()
        scale(size.width / icon.viewportWidth, pivot = Offset.Zero) {
            drawPath(
                path = path,
                color = lerp(scheme.onSurfaceVariant, scheme.onPrimaryContainer, fraction),
                style = Stroke(
                    width = vector.strokeLineWidth + 0.5f * fraction,
                    cap = vector.strokeLineCap,
                    join = vector.strokeLineJoin,
                ),
            )
        }
    }
}

@Composable
private fun navigationCapsuleWidth(screenWidth: Dp): Dp {
    val layoutDirection = LocalLayoutDirection.current
    val insets = NavigationBarDefaults.windowInsets.asPaddingValues()
    val horizontal = insets.calculateLeftPadding(layoutDirection) + insets.calculateRightPadding(layoutDirection)
    return (screenWidth - horizontal - CapsuleSideMargin * 2).coerceAtLeast(0.dp)
}

private class BarSpace(val scrimHeight: Dp, val scrollSpare: Dp)

/** Капсула, зазор под ней и лёгкое затемнение до края экрана. В запас прокрутки добавлен [CapsuleListGap]. */
@Composable
private fun navigationBarSpace(screenWidth: Dp): BarSpace {
    val density = LocalDensity.current
    val navBottom = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val capsule = navigationCapsuleHeight(navigationCapsuleWidth(screenWidth))
    val scrimHeight = capsule + CapsuleBottomGap + navBottom
    return BarSpace(scrimHeight = scrimHeight, scrollSpare = scrimHeight + CapsuleListGap)
}

@Composable
private fun navigationCapsuleHeight(barWidth: Dp): Dp {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelMedium
    val itemWidth = (barWidth - NavItemSpacing * (topLevel.size - 1)) / topLevel.size
    val itemWidthPx = with(density) { itemWidth.roundToPx() }
    if (itemWidthPx <= 0) return CapsuleMinHeight
    var labelPx = 0
    for (item in topLevel) {
        val measured = textMeasurer.measure(
            text = stringResource(item.labelRes),
            style = labelStyle,
            constraints = Constraints(maxWidth = itemWidthPx),
        ).size.height
        if (measured > labelPx) labelPx = measured
    }
    val labelHeight = with(density) { labelPx.toDp() }
    val indicatorPad = (NavIndicatorHeight - NavIconSize) / 2
    val content = NavIconSize + indicatorPad + NavIndicatorToLabel + labelHeight
    val padded = content + indicatorPad * 2
    return if (padded <= CapsuleMinHeight) CapsuleMinHeight else padded + 1.dp
}

private val CapsuleMinHeight = 64.dp
private val CapsuleSideMargin = AppSpacing.screen
private val CapsuleBottomGap = AppSpacing.group
private val CapsuleShadow = 3.dp
private val CapsuleBlurRadius = 20.dp
private val CapsuleListGap = AppSpacing.screen
private const val CapsuleAlpha = 0.75f
private val NavItemSpacing = AppSpacing.group
private val NavIconSize = 24.dp
private val NavIndicatorHeight = 32.dp
private val NavIndicatorToLabel = AppSpacing.related

// Все три экрана используют запись diary, чтобы операции продолжались при смене маршрута.
@Composable
private fun settingsViewModel(owner: NavBackStackEntry): SettingsViewModel {
    val container = LocalContext.current.appContainer
    return viewModel(
        viewModelStoreOwner = owner,
        factory = viewModelFactory {
            initializer {
                SettingsViewModel(
                    container.service,
                    container.backupFiles,
                    container.backupShare,
                    container.themePreferences,
                    container.appUpdateClient,
                    container.launcherIcons,
                    BuildConfig.VERSION_CODE,
                )
            }
        },
    )
}

@Composable
private fun AppNavHost(
    controller: NavHostController,
    rootDiary: DiaryViewModel,
    modifier: Modifier,
) {
    val container = LocalContext.current.appContainer
    val service = container.service
    NavHost(
        navController = controller,
        startDestination = Routes.DIARY,
        modifier = modifier,
        enterTransition = { slideInVertically(tween(StandardMotionMillis)) { height -> height } },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = {
            slideOutVertically(tween(initialState.savedStateHandle.popMillis())) { height -> height }
        },
        // NavHost сам ведёт и завершает один переход по доле системного жеста с любого края.
        predictivePopEnterTransition = { _ -> EnterTransition.None },
        predictivePopExitTransition = { _ ->
            slideOutVertically(tween(StandardMotionMillis, easing = LinearEasing)) { height -> height }
        },
    ) {
        screen(Routes.DIARY) { entry ->
            val slider = rememberSectionSlider()
            // History opens a separate diary so Back preserves the original day and list.
            val diary = if (entry.savedStateHandle.get<Boolean>("historyDay") == true) {
                viewModel<DiaryViewModel>(factory = viewModelFactory {
                    initializer { DiaryViewModel(service, createSavedStateHandle(), Dispatchers.IO, startImmediately = false) }
                })
            } else rootDiary
            val currentEntry by controller.currentBackStackEntryAsState()
            MainSections(slider, active = currentEntry == entry) { section ->
                when (section) {
                    DiarySection -> {
                        LifecycleEventEffect(Lifecycle.Event.ON_START) {
                            entry.savedStateHandle.remove<String>(KEY_CHART_DATE)?.let(diary::setDate)
                            diary.onStart(entry.savedStateHandle.remove<Boolean>(KEY_ENTRY_SAVED) == true)
                        }
                        DiaryRoute(
                            viewModel = diary,
                            onStatistics = { date -> controller.from(entry) { navigate(Routes.statistics(date)) } },
                            onGoalStatistics = { controller.from(entry) { navigate(Routes.GOAL_STATS) } },
                            onGoals = { date -> controller.from(entry) { navigate(Routes.goals(date)) } },
                            onAdd = { date -> controller.navigate(Routes.add(date)) },
                            onEdit = { id -> controller.navigate(Routes.entry(id)) },
                            onRepeat = { ids -> controller.from(entry) { navigate(Routes.repeat(ids)) } },
                        )
                    }
                    DictionarySection -> {
                        val vm: FoodListViewModel = viewModel(factory = viewModelFactory { initializer { FoodListViewModel(service) } })
                        DictionaryScreen(
                            viewModel = vm,
                            onNew = { kind -> controller.navigate(Routes.editor(kind)) },
                            onStatistics = { food -> controller.from(entry) { navigate(Routes.foodStats(food.kind, food.id)) } },
                            onCopy = { food -> controller.navigate(Routes.editor(food.kind, copyFrom = food.id)) },
                            onOpen = { food -> controller.navigate(Routes.editor(food.kind, id = food.id)) },
                            onOpenArchive = { controller.navigate(Routes.ARCHIVE) },
                        )
                    }
                    SettingsSection -> SettingsScreen(
                        onStatistics = { controller.from(entry) { navigate(Routes.STATISTICS_SETTINGS) } },
                        onFoodIcons = { controller.from(entry) { navigate(Routes.FOOD_ICONS) } },
                        onAbout = { controller.from(entry) { navigate(Routes.ABOUT) } },
                        onAppearance = { controller.from(entry) { navigate(Routes.APPEARANCE) } },
                        onDiarySettings = { controller.from(entry) { navigate(Routes.DIARY_SETTINGS) } },
                        onHaptics = { controller.from(entry) { navigate(Routes.HAPTICS) } },
                        onBackup = { controller.from(entry) { navigate(Routes.BACKUP) } },
                    )
                }
            }
        }
        screen(Routes.DIARY_SETTINGS) { entry ->
            val owner = remember(entry) { controller.getBackStackEntry(Routes.DIARY) }
            DiarySettingsScreen(
                settingsViewModel(owner),
                onGoals = { controller.from(entry) { navigate(Routes.goals(DateKeys.today())) } },
                onAccents = { controller.from(entry) { navigate(Routes.APPEARANCE) } },
                onBack = { controller.from(entry) { popBackStack() } },
            )
        }
        screen(Routes.STATISTICS_SETTINGS) { entry ->
            val owner = remember(entry) { controller.getBackStackEntry(Routes.DIARY) }
            StatisticsSettingsScreen(settingsViewModel(owner), onBack = { controller.from(entry) { popBackStack() } })
        }
        screen(Routes.APPEARANCE) { entry ->
            val owner = remember(entry) { controller.getBackStackEntry(Routes.DIARY) }
            val openAccents = remember(entry) {
                controller.previousBackStackEntry?.destination?.route == Routes.DIARY_SETTINGS
            }
            AppearanceScreen(settingsViewModel(owner), openAccents, onBack = { controller.from(entry) { popBackStack() } })
        }
        screen(Routes.FOOD_ICONS) { entry ->
            val owner = remember(entry) { controller.getBackStackEntry(Routes.DIARY) }
            FoodIconsScreen(settingsViewModel(owner), onBack = { controller.from(entry) { popBackStack() } })
        }
        screen(Routes.HAPTICS) { entry ->
            val owner = remember(entry) { controller.getBackStackEntry(Routes.DIARY) }
            HapticsScreen(settingsViewModel(owner), onBack = { controller.from(entry) { popBackStack() } })
        }
        screen(Routes.BACKUP) { entry ->
            val owner = remember(entry) { controller.getBackStackEntry(Routes.DIARY) }
            BackupScreen(settingsViewModel(owner), onBack = { controller.from(entry) { popBackStack() } })
        }
        screen(Routes.ABOUT) { entry ->
            val owner = remember(entry) { controller.getBackStackEntry(Routes.DIARY) }
            AboutScreen(settingsViewModel(owner), onBack = { controller.from(entry) { popBackStack() } })
        }
        screen(Routes.ARCHIVE) { entry ->
            val vm: ArchiveViewModel = viewModel(factory = viewModelFactory { initializer { ArchiveViewModel(service) } })
            ArchiveScreen(viewModel = vm, onBack = { controller.from(entry) { popBackStack() } })
        }
        screen(Routes.GOAL_STATS) { entry ->
            GoalStatisticsScreen(
                service = service,
                onDay = { date -> controller.from(entry) { openHistoryDay(date) } },
                onBack = { controller.from(entry) { popBackStack() } },
            )
        }
        screen(Routes.FOOD_STATS) { entry ->
            FoodStatisticsScreen(
                kind = requireNotNull(FoodKind.fromJson(requireNotNull(entry.arguments?.getString("kind")))),
                id = requireNotNull(entry.arguments?.getString("id")),
                service = service,
                onDay = { date -> controller.from(entry) { openHistoryDay(date) } },
                onBack = { controller.from(entry) { popBackStack() } },
            )
        }
        screen(Routes.STATISTICS, arguments = listOf(navArgument("date") { type = NavType.StringType })) { entry ->
            StatisticsScreen(
                date = requireNotNull(entry.arguments?.getString("date")),
                service = service,
                preferences = container.themePreferences,
                onDay = { date ->
                    controller.from(entry) {
                        navigate(Routes.DIARY)
                        currentBackStackEntry?.savedStateHandle?.set(KEY_CHART_DATE, date)
                    }
                },
                onBack = { controller.from(entry) { popBackStack() } },
            )
        }
        screen(Routes.GOALS, arguments = listOf(navArgument("date") { type = NavType.StringType })) { entry ->
            GoalsScreen(
                date = requireNotNull(entry.arguments?.getString("date")),
                service = service,
                onStatistics = { controller.from(entry) { navigate(Routes.GOAL_STATS) } },
                onToday = { date -> controller.from(entry) { navigate(Routes.goals(date)) } },
                onBack = { controller.from(entry) { popBackStack() } },
            )
        }
        screen(Routes.MANUAL, arguments = listOf(navArgument("date") { type = NavType.StringType })) { entry ->
            ManualMealScreen(
                service, requireNotNull(entry.arguments?.getString("date")), null,
                onBack = { controller.from(entry) { popBackStack() } },
                onDone = { controller.from(entry, afterSave = true) { returnToDiary() } },
            )
        }
        screen(Routes.ADD, arguments = listOf(navArgument("date") { type = NavType.StringType })) { entry ->
            val date = requireNotNull(entry.arguments?.getString("date"))
            val vm: FoodListViewModel = viewModel(factory = viewModelFactory { initializer { FoodListViewModel(service) } })
            AddFoodScreen(
                onManual = { controller.from(entry) { navigate(Routes.manual(date)) } },
                viewModel = vm,
                date = date,
                onBack = { controller.from(entry) { popBackStack() } },
                onSelect = { food -> controller.navigate(Routes.portion(date, food.kind, food.id)) },
            )
        }
        screen(
            Routes.PORTION,
            arguments = listOf(
                navArgument("date") { type = NavType.StringType },
                navArgument("kind") { type = NavType.StringType },
                navArgument("id") { type = NavType.StringType },
            ),
        ) { entry ->
            val vm: PortionViewModel = viewModel(
                factory = viewModelFactory { initializer { PortionViewModel(service, createSavedStateHandle(), container.themePreferences.portionTotals.value) } },
            )
            PortionScreen(
                viewModel = vm,
                onBack = { controller.from(entry) { popBackStack() } },
                onDone = { controller.from(entry, afterSave = true) { returnToDiary() } },
            )
        }
        screen(Routes.REPEAT, arguments = listOf(navArgument("ids") { type = NavType.StringArrayType })) { entry ->
            val vm: RepeatViewModel = viewModel(
                factory = viewModelFactory { initializer {
                    RepeatViewModel(
                        service, entry.arguments?.getStringArray("ids").orEmpty().toList(),
                        showDayTotals = container.themePreferences.portionTotals.value,
                    )
                } },
            )
            RepeatScreen(
                vm,
                onBack = { controller.from(entry) { popBackStack() } },
                onDone = {
                    controller.from(entry, afterSave = true) {
                        getBackStackEntry(Routes.DIARY).savedStateHandle[KEY_CHART_DATE] = DateKeys.today()
                        returnToDiary()
                    }
                },
            )
        }
        screen(Routes.ENTRY, arguments = listOf(navArgument("entryId") { type = NavType.StringType })) { entry ->
            val vm: EntryEditorViewModel = viewModel(
                factory = viewModelFactory { initializer { EntryEditorViewModel(service, createSavedStateHandle(), container.themePreferences.portionTotals.value) } },
            )
            EntryEditorScreen(
                service = service,
                viewModel = vm,
                onBack = { controller.from(entry) { popBackStack() } },
                onDone = { controller.from(entry, afterSave = true) { returnToDiary() } },
                onFoodStatistics = { kind, id -> controller.from(entry) { navigate(Routes.foodStats(kind, id)) } },
                onPickOther = { controller.from(entry) { navigate(Routes.PICK) } },
            )
        }
        screen(Routes.PICK) { entry ->
            val vm: FoodListViewModel = viewModel(factory = viewModelFactory { initializer { FoodListViewModel(service) } })
            FoodPickerScreen(
                viewModel = vm,
                title = stringResource(R.string.entry_pick_title),
                onBack = { controller.from(entry) { popBackStack() } },
                onSelect = { food ->
                    controller.from(entry) { returnSelection(food.kind, food.id) }
                },
                onCreate = { query -> controller.navigate(Routes.editor(FoodKind.Product, name = query, forEntry = true)) },
            )
        }
        screen(
            Routes.EDITOR,
            arguments = listOf(
                navArgument("kind") { type = NavType.StringType },
                navArgument("id") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("name") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("date") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("copyFrom") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("forEntry") { type = NavType.BoolType; defaultValue = false },
            ),
        ) { entry ->
            val vm: FoodEditorViewModel = viewModel(
                factory = viewModelFactory { initializer { FoodEditorViewModel(service, createSavedStateHandle()) } },
            )
            val date = entry.arguments?.getString("date")
            val forEntry = entry.arguments?.getBoolean("forEntry") == true
            FoodEditorScreen(
                viewModel = vm,
                onBack = { controller.from(entry) { popBackStack() } },
                onResult = { result ->
                    val returnsAfterSave = result is FoodEditorResult.Saved && date == null
                    controller.from(entry, afterSave = returnsAfterSave) { finishEditor(result, date, forEntry) }
                },
            )
        }
    }
}

/** Фон движется вместе с экраном и закрывает также область под системными панелями. */
private fun NavGraphBuilder.screen(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable (NavBackStackEntry) -> Unit,
) {
    composable(route = route, arguments = arguments) { entry ->
        val insets = when (route) {
            Routes.DIARY -> Modifier
            Routes.ADD, Routes.DIARY_SETTINGS, Routes.STATISTICS_SETTINGS, Routes.APPEARANCE,
            Routes.FOOD_ICONS, Routes.HAPTICS, Routes.BACKUP, Routes.ABOUT -> Modifier
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .imePadding()
            // Форма и градиент доходят до края экрана. Нижний отступ нужен только кнопке.
            Routes.EDITOR, Routes.ENTRY, Routes.REPEAT, Routes.PORTION, Routes.MANUAL ->
                Modifier.windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
            else -> Modifier.windowInsetsPadding(WindowInsets.systemBars).imePadding()
        }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Box(Modifier.fillMaxSize().then(insets)) { content(entry) }
        }
    }
}

/** Уходящий экран ещё виден во время анимации. Повторный ответ не должен закрыть следующий. */
private inline fun NavController.from(
    source: NavBackStackEntry,
    afterSave: Boolean = false,
    action: NavController.() -> Unit,
) {
    if (currentBackStackEntry != source) return
    // Признак принадлежит только уходящей форме, в том числе при пропуске экрана выбора.
    if (afterSave) source.savedStateHandle.markSavedPop()
    action()
}

private const val KEY_CHART_DATE = "chartDate"
private const val KEY_ENTRY_SAVED = "entrySaved"

private fun NavController.returnToDiary() {
    getBackStackEntry(Routes.DIARY).savedStateHandle[KEY_ENTRY_SAVED] = true
    popBackStack(Routes.DIARY, inclusive = false)
}

private fun NavController.returnSelection(kind: FoodKind, id: String) {
    getBackStackEntry(Routes.ENTRY).savedStateHandle[EntryEditorViewModel.KEY_PICKED] = "${kind.json}:$id"
    popBackStack(Routes.ENTRY, inclusive = false)
}

/** Что делать после сохранения или архивирования: зависит от того, откуда открыт редактор. */
private fun NavController.finishEditor(result: FoodEditorResult, date: String?, forEntry: Boolean) {
    when {
        result is FoodEditorResult.Saved && date != null -> navigate(Routes.portion(date, result.kind, result.id)) {
            popUpTo(Routes.EDITOR) { inclusive = true }
        }
        result is FoodEditorResult.Saved && forEntry -> {
            returnSelection(result.kind, result.id)
        }
        else -> popBackStack()
    }
}

private fun NavController.openHistoryDay(date: String) {
    navigate(Routes.DIARY)
    currentBackStackEntry?.savedStateHandle?.apply {
        set("historyDay", true)
        set(KEY_CHART_DATE, date)
    }
}
