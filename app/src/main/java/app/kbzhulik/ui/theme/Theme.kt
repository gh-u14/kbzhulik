package app.kbzhulik.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kbzhulik.domain.AccentPosition
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.ThemePalette

/**
 * Светлая тема — «Хвоя и тёплый песок»: хвойно-зелёный акцент на тёплом светлом фоне.
 * Роли из задания: primary, onPrimary, primaryContainer, onPrimaryContainer, surface, surfaceContainer,
 * onSurface, onSurfaceVariant. Остальные роли подобраны в той же палитре (песочные secondary/tertiary).
 * Ошибка — стандартные красные значения Material 3.
 */
internal val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF23694F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFAFF1CD),
    onPrimaryContainer = Color(0xFF073B29),
    secondary = Color(0xFF5F5B3F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE6DFC2),
    onSecondaryContainer = Color(0xFF1E1B08),
    tertiary = Color(0xFF6B5D2E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF4E2A8),
    onTertiaryContainer = Color(0xFF221B00),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFFCFAF3),
    onBackground = Color(0xFF1C1D18),
    surface = Color(0xFFFCFAF3),
    onSurface = Color(0xFF1C1D18),
    surfaceVariant = Color(0xFFE2E4D6),
    onSurfaceVariant = Color(0xFF464A41),
    surfaceTint = Color(0xFF23694F),
    inverseSurface = Color(0xFF31312B),
    inverseOnSurface = Color(0xFFF4F1E9),
    inversePrimary = Color(0xFF94D5B2),
    outline = Color(0xFF767A6F),
    outlineVariant = Color(0xFFC7CABB),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFCFAF3),
    surfaceDim = Color(0xFFDCDAD3),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F5EC),
    surfaceContainer = Color(0xFFF1EFE6),
    surfaceContainerHigh = Color(0xFFEBE9E0),
    surfaceContainerHighest = Color(0xFFE5E3DA),
)

/**
 * Тёмная тема — «Нейтральный графит»: все роли, кроме ошибки, ахроматические (R = G = B).
 * Выбранная вкладка: индикатор — secondaryContainer, значок — onSecondaryContainer.
 * Ошибка — стандартные значения Material 3 для тёмной темы.
 */
internal val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFFD0D0D0),
    onPrimary = Color(0xFF202020),
    primaryContainer = Color(0xFF383838),
    onPrimaryContainer = Color(0xFFF0F0F0),
    secondary = Color(0xFFC0C0C0),
    onSecondary = Color(0xFF202020),
    secondaryContainer = Color(0xFF444444),
    onSecondaryContainer = Color(0xFFE8E8E8),
    tertiary = Color(0xFFB0B0B0),
    onTertiary = Color(0xFF202020),
    tertiaryContainer = Color(0xFF303030),
    onTertiaryContainer = Color(0xFFE0E0E0),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    background = Color(0xFF141414),
    onBackground = Color(0xFFE8E8E8),
    surface = Color(0xFF141414),
    onSurface = Color(0xFFE8E8E8),
    surfaceVariant = Color(0xFF3A3A3A),
    onSurfaceVariant = Color(0xFFB8B8B8),
    surfaceTint = Color(0xFFD0D0D0),
    inverseSurface = Color(0xFFE8E8E8),
    inverseOnSurface = Color(0xFF2A2A2A),
    inversePrimary = Color(0xFF5A5A5A),
    outline = Color(0xFF8A8A8A),
    outlineVariant = Color(0xFF444444),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF3A3A3A),
    surfaceDim = Color(0xFF141414),
    surfaceContainerLowest = Color(0xFF0E0E0E),
    surfaceContainerLow = Color(0xFF1A1A1A),
    surfaceContainer = Color(0xFF202020),
    surfaceContainerHigh = Color(0xFF292929),
    surfaceContainerHighest = Color(0xFF333333),
)

internal val AmoledColors = DarkColors.copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0D0D0D),
    surfaceContainer = Color(0xFF121212),
    surfaceContainerHigh = Color(0xFF191919),
    surfaceContainerHighest = Color(0xFF232323),
    surfaceVariant = Color(0xFF222222),
    surfaceBright = Color(0xFF292929),
    primaryContainer = Color(0xFF303030),
    secondaryContainer = Color(0xFF282828),
    tertiaryContainer = Color(0xFF242424),
    outlineVariant = Color(0xFF393939),
)

internal val ThemePalette.colors: ColorScheme
    get() = when (this) {
        ThemePalette.Light -> LightColors
        ThemePalette.Dark -> DarkColors
        ThemePalette.Amoled -> AmoledColors
    }

/** Схема, которую сейчас рисует `KbzhulikTheme`. Ресурсы `values-night` сами за ней не следуют. */
val LocalKbzhulikDarkTheme = staticCompositionLocalOf { false }

internal object AppSpacing {
    val related = 4.dp
    val group = 8.dp
    val cards = 12.dp
    val pinnedHeaderGap = cards / 2
    val section = 24.dp
    val screen = 16.dp
    val cardPadding = 16.dp
    val compactHorizontal = 12.dp
    val compactVertical = 8.dp
}

internal val CapsuleShape = RoundedCornerShape(percent = 50)

// Сохраняем системный шрифт и метрики M3 для основного текста, кнопок и навигации.
private val AppTypography = with(Typography()) {
    val screen = titleLarge.copy(fontWeight = FontWeight.Medium)
    val itemName = titleMedium
    Typography(
        headlineSmall = screen,
        titleLarge = screen,
        titleMedium = titleMedium.copy(fontSize = 18.sp),
        titleSmall = itemName,
        labelSmall = labelSmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.sp),
    )
}

// Табличные цифры применяются только к значениям, если шрифт поддерживает tnum.
internal val Typography.totalValue
    get() = titleLarge.copy(fontSize = 20.sp, lineHeight = 24.sp, letterSpacing = 0.sp, fontFeatureSettings = "tnum")

internal val Typography.entryValue
    get() = labelLarge.copy(letterSpacing = 0.sp, fontFeatureSettings = "tnum")

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), // Метки и «Сегодня»
    small = RoundedCornerShape(12.dp), // КБЖУ и масса
    medium = RoundedCornerShape(14.dp), // Поля
    large = RoundedCornerShape(20.dp), // Карточки и внешние углы сегментов
    extraLarge = RoundedCornerShape(28.dp), // Диалоги и верх листа веса
)

internal val LocalAccentPosition = compositionLocalOf { AccentPosition.Default }

internal val LocalColoredFoodLabels = compositionLocalOf { true }
internal val LocalColoredFoodIcons = compositionLocalOf { true }

@Composable
internal fun foodIconTint(kind: FoodKind): Color {
    if (!LocalColoredFoodIcons.current) return MaterialTheme.colorScheme.onSurfaceVariant
    val dark = LocalKbzhulikDarkTheme.current
    return when (kind) {
        FoodKind.Product -> if (dark) Color(0xFF8DBBA1) else Color(0xFF53856B)
        FoodKind.Recipe -> if (dark) Color(0xFFD2AE78) else Color(0xFFA47C45)
    }
}

@Composable
internal fun highCalorieTint() = if (LocalKbzhulikDarkTheme.current) Color(0xFFE6A38C) else Color(0xFFA34F38)

internal enum class NutrientAccent(private val light: Color, private val dark: Color) {
    Calories(Color(0xFF23694F), Color(0xFF94D5B2)),
    Protein(Color(0xFF5682A3), Color(0xFF91B4D0)),
    Fat(Color(0xFFB58A42), Color(0xFFD6B579)),
    Carbs(Color(0xFF8971A4), Color(0xFFB8A3D0));

    @Composable
    fun color() = color(LocalKbzhulikDarkTheme.current)

    fun color(isDark: Boolean) = if (isDark) dark else light
}

@Composable
fun KbzhulikTheme(
    palette: ThemePalette = if (isSystemInDarkTheme()) ThemePalette.Dark else ThemePalette.Light,
    accentPosition: AccentPosition = AccentPosition.Default,
    coloredFoodIcons: Boolean = true,
    coloredFoodLabels: Boolean = true,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalKbzhulikDarkTheme provides palette.isDark,
        LocalAccentPosition provides accentPosition,
        LocalColoredFoodLabels provides coloredFoodLabels,
        LocalColoredFoodIcons provides coloredFoodIcons,
    ) {
        MaterialTheme(
            colorScheme = palette.colors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
