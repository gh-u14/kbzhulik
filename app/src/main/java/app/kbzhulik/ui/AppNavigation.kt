package app.kbzhulik.ui

import android.net.Uri
import androidx.activity.BackEventCompat
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.DefaultNavTransitions
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.kbzhulik.BuildConfig
import app.kbzhulik.R
import app.kbzhulik.appContainer
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.ui.dictionary.ArchiveScreen
import app.kbzhulik.ui.dictionary.ArchiveViewModel
import app.kbzhulik.ui.dictionary.DictionaryScreen
import app.kbzhulik.ui.dictionary.FoodEditorResult
import app.kbzhulik.ui.dictionary.FoodEditorScreen
import app.kbzhulik.ui.dictionary.FoodEditorViewModel
import app.kbzhulik.ui.diary.DiaryRoute
import app.kbzhulik.ui.diary.DiaryViewModel
import app.kbzhulik.ui.food.EntryEditorScreen
import app.kbzhulik.ui.food.EntryEditorViewModel
import app.kbzhulik.ui.food.FoodListViewModel
import app.kbzhulik.ui.food.FoodPickerScreen
import app.kbzhulik.ui.food.PortionScreen
import app.kbzhulik.ui.food.PortionViewModel
import app.kbzhulik.ui.settings.SettingsScreen
import app.kbzhulik.ui.settings.SettingsViewModel
import app.kbzhulik.ui.theme.LocalKbzhulikDarkTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

private object Routes {
    const val DIARY = "diary"
    const val DICTIONARY = "dictionary"
    const val ARCHIVE = "archive"
    const val SETTINGS = "settings"
    const val ADD = "add/{date}"
    const val PORTION = "portion/{date}/{kind}/{id}"
    const val ENTRY = "entry/{entryId}"
    const val PICK = "pick"
    const val EDITOR = "editor/{kind}?id={id}&name={name}&date={date}&forEntry={forEntry}"

    fun add(date: String) = "add/$date"
    fun portion(date: String, kind: FoodKind, id: String) = "portion/$date/${kind.json}/${Uri.encode(id)}"
    fun entry(id: String) = "entry/${Uri.encode(id)}"

    fun editor(kind: FoodKind, id: String? = null, name: String? = null, date: String? = null, forEntry: Boolean = false): String {
        val query = buildList {
            if (id != null) add("id=${Uri.encode(id)}")
            if (!name.isNullOrEmpty()) add("name=${Uri.encode(name)}")
            if (date != null) add("date=$date")
            if (forEntry) add("forEntry=true")
        }
        return "editor/${kind.json}" + if (query.isEmpty()) "" else "?" + query.joinToString("&")
    }
}

private class TopLevel(val route: String, val labelRes: Int, val icon: ImageVector)

private val topLevel = listOf(
    TopLevel(Routes.DIARY, R.string.nav_diary, Icons.Filled.Home),
    TopLevel(Routes.DICTIONARY, R.string.nav_dictionary, Icons.AutoMirrored.Filled.List),
    TopLevel(Routes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings),
)

/**
 * Нижний запас прокрутки дневника, словаря и настроек: высота капсулы, зазор 8 dp,
 * inset системной панели и ещё [CapsuleListGap], чтобы последний элемент не упирался в капсулу.
 * Ноль на маршрутах без капсулы. Это не обрезка списка.
 */
internal val LocalNavigationScrollSpare = compositionLocalOf { 0.dp }

@Composable
internal fun topLevelContentPadding(): PaddingValues {
    val spare = LocalNavigationScrollSpare.current
    return PaddingValues(
        start = 16.dp,
        top = 16.dp,
        end = 16.dp,
        bottom = if (spare > 0.dp) spare else 16.dp,
    )
}

@Composable
fun AppRoot() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val showBar = destination?.hierarchy?.any { node -> topLevel.any { it.route == node.route } } == true
    val hazeState = rememberHazeState()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val barSpace = if (showBar) navigationBarSpace(maxWidth) else null
        CompositionLocalProvider(LocalNavigationScrollSpare provides (barSpace?.scrollSpare ?: 0.dp)) {
            Scaffold(
                contentWindowInsets = if (showBar) {
                    WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
                } else {
                    WindowInsets.systemBars
                },
            ) { inner ->
                AppNavHost(
                    navController,
                    Modifier
                        .padding(inner)
                        .consumeWindowInsets(inner)
                        .imePadding()
                        .then(if (showBar) Modifier.hazeSource(hazeState) else Modifier),
                )
            }
            if (barSpace != null) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(barSpace.scrimHeight)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                1f to MaterialTheme.colorScheme.scrim.copy(alpha = BarScrimAlpha),
                            ),
                        ),
                )
                FloatingNavigationBar(
                    destination = destination,
                    hazeState = hazeState,
                    onSelect = { route -> navController.navigateTopLevel(route) },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

/**
 * Капсула поверх списка. Слот [Scaffold] её не резервирует.
 * Заливка прозрачная: стекло рисует [hazeEffect]
 * (светлая тема — `surfaceContainerLowest`, тёмная — `surfaceContainerHigh`, альфа [CapsuleAlpha]).
 * На API 31+ размывается фон под капсулой, не значки. Ниже — та же заливка без размытия.
 * Снизу капсула стоит на 8 dp выше клавиатуры или системной панели, что больше.
 */
@Composable
private fun FloatingNavigationBar(
    destination: NavDestination?,
    hazeState: HazeState,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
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
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(NavigationBarDefaults.windowInsets.union(WindowInsets.ime))
            .padding(start = CapsuleSideMargin, end = CapsuleSideMargin, bottom = CapsuleBottomGap),
        shape = RoundedCornerShape(percent = 50),
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = CapsuleShadow,
    ) {
        BoxWithConstraints {
            NavigationBar(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(navigationCapsuleHeight(maxWidth))
                    .hazeEffect(state = hazeState, style = hazeStyle),
                containerColor = Color.Transparent,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0, 0, 0, 0),
            ) {
                topLevel.forEach { item ->
                    val selected = destination?.hierarchy?.any { it.route == item.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = { onSelect(item.route) },
                        icon = { Icon(item.icon, contentDescription = null) },
                        label = { Text(stringResource(item.labelRes)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
            }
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
    val imeBottom = with(density) { WindowInsets.ime.getBottom(this).toDp() }
    val bottomLift = maxOf(navBottom, imeBottom)
    val capsule = navigationCapsuleHeight(navigationCapsuleWidth(screenWidth))
    val listInset = (bottomLift - imeBottom).coerceAtLeast(0.dp)
    return BarSpace(
        scrimHeight = capsule + CapsuleBottomGap + bottomLift,
        scrollSpare = capsule + CapsuleBottomGap + listInset + CapsuleListGap,
    )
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
private val CapsuleSideMargin = 16.dp
private val CapsuleBottomGap = 8.dp
private val CapsuleShadow = 3.dp
private val CapsuleBlurRadius = 20.dp
private val CapsuleListGap = 16.dp
private const val CapsuleAlpha = 0.75f
private const val BarScrimAlpha = 0.6f
private val NavItemSpacing = 8.dp
private val NavIconSize = 24.dp
private val NavIndicatorHeight = 32.dp
private val NavIndicatorToLabel = 4.dp

private fun NavController.navigateTopLevel(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun AppNavHost(controller: NavHostController, modifier: Modifier) {
    val container = LocalContext.current.appContainer
    val service = container.service

    // Предпросмотр жеста читает predictive* у NavHost. composable() в 2.10.2 их не задаёт,
    // поэтому масштаб выключается здесь и только для словаря и настроек.
    NavHost(
        controller,
        startDestination = Routes.DIARY,
        modifier = modifier,
        predictivePopExitTransition = { swipeEdge ->
            if (initialState.destination.returnsToDiaryBySlide()) {
                slideOffDiary(swipeEdge)
            } else {
                DefaultNavTransitions.predictivePopExitTransition(this, swipeEdge)
            }
        },
        predictivePopEnterTransition = { swipeEdge ->
            if (initialState.destination.returnsToDiaryBySlide()) {
                EnterTransition.None
            } else {
                DefaultNavTransitions.predictivePopEnterTransition(this, swipeEdge)
            }
        },
    ) {
        screen(
            Routes.DIARY,
            enterTransition = { diaryUnderReturningSlide() },
            popEnterTransition = { diaryUnderReturningSlide() },
        ) {
            val vm: DiaryViewModel = viewModel(
                factory = viewModelFactory { initializer { DiaryViewModel(service, createSavedStateHandle()) } },
            )
            DiaryRoute(
                viewModel = vm,
                onAdd = { date -> controller.navigate(Routes.add(date)) },
                onEdit = { id -> controller.navigate(Routes.entry(id)) },
            )
        }
        screen(
            Routes.DICTIONARY,
            exitTransition = { if (targetState.destination.route == Routes.DIARY) slideOffDiary() else null },
            popExitTransition = { slideOffDiary() },
        ) {
            val vm: FoodListViewModel = viewModel(factory = viewModelFactory { initializer { FoodListViewModel(service) } })
            DictionaryScreen(
                viewModel = vm,
                onNew = { kind -> controller.navigate(Routes.editor(kind)) },
                onOpen = { food -> controller.navigate(Routes.editor(food.kind, id = food.id)) },
                onOpenArchive = { controller.navigate(Routes.ARCHIVE) },
            )
        }
        screen(Routes.ARCHIVE) {
            val vm: ArchiveViewModel = viewModel(factory = viewModelFactory { initializer { ArchiveViewModel(service) } })
            ArchiveScreen(viewModel = vm, onBack = { controller.popBackStack() })
        }
        screen(
            Routes.SETTINGS,
            exitTransition = { if (targetState.destination.route == Routes.DIARY) slideOffDiary() else null },
            popExitTransition = { slideOffDiary() },
        ) {
            val vm: SettingsViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        SettingsViewModel(
                            service,
                            container.backupFiles,
                            container.backupShare,
                            container.themePreferences,
                            container.appUpdateClient,
                            BuildConfig.VERSION_CODE,
                        )
                    }
                },
            )
            SettingsScreen(vm)
        }
        screen(Routes.ADD, arguments = listOf(navArgument("date") { type = NavType.StringType })) { entry ->
            val date = requireNotNull(entry.arguments?.getString("date"))
            val vm: FoodListViewModel = viewModel(factory = viewModelFactory { initializer { FoodListViewModel(service) } })
            FoodPickerScreen(
                viewModel = vm,
                title = stringResource(R.string.add_title),
                date = date,
                onBack = { controller.popBackStack() },
                onSelect = { food -> controller.navigate(Routes.portion(date, food.kind, food.id)) },
                onCreate = { query -> controller.navigate(Routes.editor(FoodKind.Product, name = query, date = date)) },
            )
        }
        screen(
            Routes.PORTION,
            arguments = listOf(
                navArgument("date") { type = NavType.StringType },
                navArgument("kind") { type = NavType.StringType },
                navArgument("id") { type = NavType.StringType },
            ),
        ) {
            val vm: PortionViewModel = viewModel(
                factory = viewModelFactory { initializer { PortionViewModel(service, createSavedStateHandle()) } },
            )
            PortionScreen(
                viewModel = vm,
                onBack = { controller.popBackStack() },
                onDone = { controller.popBackStack(Routes.DIARY, inclusive = false) },
            )
        }
        screen(Routes.ENTRY, arguments = listOf(navArgument("entryId") { type = NavType.StringType })) {
            val vm: EntryEditorViewModel = viewModel(
                factory = viewModelFactory { initializer { EntryEditorViewModel(service, createSavedStateHandle()) } },
            )
            EntryEditorScreen(
                viewModel = vm,
                onBack = { controller.popBackStack() },
                onDone = { controller.popBackStack() },
                onPickOther = { controller.navigate(Routes.PICK) },
            )
        }
        screen(Routes.PICK) {
            val vm: FoodListViewModel = viewModel(factory = viewModelFactory { initializer { FoodListViewModel(service) } })
            FoodPickerScreen(
                viewModel = vm,
                title = stringResource(R.string.entry_pick_title),
                date = null,
                onBack = { controller.popBackStack() },
                onSelect = { food ->
                    controller.previousBackStackEntry?.savedStateHandle?.set(EntryEditorViewModel.KEY_PICKED, "${food.kind.json}:${food.id}")
                    controller.popBackStack()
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
                onBack = { controller.popBackStack() },
                onResult = { result -> controller.finishEditor(result, date, forEntry) },
            )
        }
    }
}

/**
 * Лист назначения. Цвет `surface` на слое, который уменьшается при переходе:
 * поле между карточками не остаётся прозрачным. `Scaffold` позади того же цвета.
 */
private fun NavGraphBuilder.screen(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    enterTransition: (AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition?)? = null,
    exitTransition: (AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition?)? = null,
    popEnterTransition: (AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition?)? = null,
    popExitTransition: (AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition?)? = null,
    content: @Composable (NavBackStackEntry) -> Unit,
) {
    composable(
        route = route,
        arguments = arguments,
        enterTransition = enterTransition,
        exitTransition = exitTransition,
        popEnterTransition = popEnterTransition,
        popExitTransition = popExitTransition,
    ) { entry ->
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            content(entry)
        }
    }
}

/** Словарь и настройки лежат на дневнике: возврат — сдвиг, не масштаб. */
private fun NavDestination.returnsToDiaryBySlide(): Boolean =
    route == Routes.DICTIONARY || route == Routes.SETTINGS

private const val DiaryReturnSlideMillis = 300

/**
 * Уходящий экран едет за пальцем на всю ширину, без scale.
 * Жест слева и системная «Назад» — вправо, жест справа — влево.
 */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.slideOffDiary(
    swipeEdge: Int = BackEventCompat.EDGE_NONE,
): ExitTransition = slideOutOfContainer(
    towards = if (swipeEdge == BackEventCompat.EDGE_RIGHT) {
        AnimatedContentTransitionScope.SlideDirection.Left
    } else {
        AnimatedContentTransitionScope.SlideDirection.Right
    },
    animationSpec = tween(durationMillis = DiaryReturnSlideMillis, easing = LinearEasing),
)

/** Дневник уже под листом и не растворяется. null — переход библиотеки. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.diaryUnderReturningSlide(): EnterTransition? =
    if (initialState.destination.returnsToDiaryBySlide()) EnterTransition.None else null

/** Что делать после сохранения или архивирования: зависит от того, откуда открыт редактор. */
private fun NavController.finishEditor(result: FoodEditorResult, date: String?, forEntry: Boolean) {
    when {
        result is FoodEditorResult.Saved && date != null -> navigate(Routes.portion(date, result.kind, result.id)) {
            popUpTo(Routes.EDITOR) { inclusive = true }
        }
        result is FoodEditorResult.Saved && forEntry -> {
            getBackStackEntry(Routes.ENTRY).savedStateHandle[EntryEditorViewModel.KEY_PICKED] = "${result.kind.json}:${result.id}"
            popBackStack(Routes.ENTRY, inclusive = false)
        }
        else -> popBackStack()
    }
}
