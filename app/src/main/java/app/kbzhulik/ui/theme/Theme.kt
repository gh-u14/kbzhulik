package app.kbzhulik.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Светлая тема — «Хвоя и тёплый песок»: хвойно-зелёный акцент на тёплом светлом фоне.
 * Роли из задания: primary, onPrimary, primaryContainer, onPrimaryContainer, surface, surfaceContainer,
 * onSurface, onSurfaceVariant. Остальные роли подобраны в той же палитре (песочные secondary/tertiary).
 * Ошибка — стандартные красные значения Material 3.
 */
private val LightColors: ColorScheme = lightColorScheme(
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
private val DarkColors: ColorScheme = darkColorScheme(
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

/** Схема, которую сейчас рисует `KbzhulikTheme`. Ресурсы `values-night` сами за ней не следуют. */
val LocalKbzhulikDarkTheme = staticCompositionLocalOf { false }

/** Плашки КБЖУ, бейдж типа, подсветка колёс веса. */
private val CornerSmall = RoundedCornerShape(8.dp)

/** Поля, карточки, кнопки, внешние углы сегментов, диалоги. */
private val CornerLarge = RoundedCornerShape(20.dp)

/**
 * Два радиуса на всю шкалу. Публичный конструктор из пяти аргументов оставляет
 * `largeIncreased` / `extraLargeIncreased` / `extraExtraLarge` на 20 / 32 / 48 dp библиотеки.
 */
@Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")
private val AppShapes = Shapes(
    extraSmall = CornerSmall,
    small = CornerSmall,
    medium = CornerLarge,
    large = CornerLarge,
    extraLarge = CornerLarge,
    largeIncreased = CornerLarge,
    extraLargeIncreased = CornerLarge,
    extraExtraLarge = CornerLarge,
)

/** Светлая или тёмная схема по `darkTheme`. Dynamic color не используется. */
@Composable
fun KbzhulikTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalKbzhulikDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            shapes = AppShapes,
            content = content,
        )
    }
}
