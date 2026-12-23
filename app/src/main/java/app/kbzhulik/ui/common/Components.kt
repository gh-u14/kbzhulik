package app.kbzhulik.ui.common

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kbzhulik.R
import app.kbzhulik.domain.AccentPosition
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.FoodLabel
import app.kbzhulik.domain.FoodSummary
import app.kbzhulik.domain.Format
import app.kbzhulik.domain.GoalCondition
import app.kbzhulik.domain.GoalStatus
import app.kbzhulik.domain.NutrientMetric
import app.kbzhulik.domain.Nutrients
import app.kbzhulik.domain.Nutrition
import app.kbzhulik.ui.ShortMotionMillis
import app.kbzhulik.ui.StandardMotionMillis
import app.kbzhulik.ui.theme.AppSpacing
import app.kbzhulik.ui.theme.CapsuleShape
import app.kbzhulik.ui.theme.LocalAccentPosition
import app.kbzhulik.ui.theme.LocalKbzhulikDarkTheme
import app.kbzhulik.ui.theme.NutrientAccent
import app.kbzhulik.ui.theme.entryValue
import app.kbzhulik.ui.theme.foodIconTint
import app.kbzhulik.ui.theme.totalValue

@Composable
fun nutrientLine(value: Nutrients): String = stringResource(
    R.string.nutrient_line,
    Format.kcal(value.kcal),
    Format.macro(value.protein),
    Format.macro(value.fat),
    Format.macro(value.carbs),
)

@Composable
fun kindLabel(kind: FoodKind): String = stringResource(if (kind == FoodKind.Product) R.string.kind_product else R.string.kind_recipe)

/** Заголовок списка словаря: масса упаковки продукта — через запятую после названия. */
@Composable
fun foodDisplayName(food: FoodSummary): String = when {
    food.kind != FoodKind.Product -> food.name
    food.packageGrams != null -> stringResource(
        R.string.product_name_with_package,
        food.name,
        Format.inputNumber(food.packageGrams),
    )
    else -> food.name
}

/** Без базы показываем только порцию, без порции — только базу. */
internal fun forecastTotal(base: Nutrients?, portion: Nutrients?): Nutrients? = when {
    base == null -> portion
    portion == null -> base
    else -> Nutrition.sum(listOf(base, portion))
}

/** При наличии [dayBase] показываем итог дня и вклад [nutrients] в тех же четырёх плашках. */
@Composable
fun NutrientTotals(
    nutrients: Nutrients?,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    displayed: Nutrients? = nutrients,
    goals: Map<NutrientMetric, GoalCondition> = emptyMap(),
    statuses: Map<NutrientMetric, GoalStatus>? = null,
    dayBase: Nutrients? = null,
    onGoalClick: ((NutrientMetric) -> Unit)? = null,
) {
    val total = forecastTotal(dayBase, nutrients)
    val shown = if (dayBase == null) displayed else total
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
        @Composable
        fun Cell(metric: NutrientMetric, accent: NutrientAccent, @StringRes label: Int) {
            NutrientTotalCell(
                accent, label, shown?.let(metric::valueIn), total?.let(metric::valueIn),
                containerColor, goals[metric], statuses?.getOrDefault(metric, GoalStatus.Unrated),
                onGoalClick = onGoalClick?.let { click -> { click(metric) } },
                showPortion = dayBase != null, portion = nutrients?.let(metric::valueIn),
            )
        }
        Cell(NutrientMetric.Calories, NutrientAccent.Calories, R.string.total_kcal)
        Cell(NutrientMetric.Protein, NutrientAccent.Protein, R.string.total_protein)
        Cell(NutrientMetric.Fat, NutrientAccent.Fat, R.string.total_fat)
        Cell(NutrientMetric.Carbs, NutrientAccent.Carbs, R.string.total_carbs)
    }
}

@Composable
private fun RowScope.NutrientTotalCell(
    accent: NutrientAccent,
    @StringRes labelRes: Int,
    displayed: Double?,
    target: Double?,
    containerColor: Color,
    goal: GoalCondition?,
    status: GoalStatus?,
    onGoalClick: (() -> Unit)?,
    showPortion: Boolean,
    portion: Double?,
) {
    val empty = stringResource(R.string.value_unavailable)
    fun format(number: Double?) = when {
        number == null -> empty
        accent == NutrientAccent.Calories -> Format.kcal(number)
        else -> Format.macro(number)
    }
    val value = format(displayed)
    val activeGoal = goal.takeUnless { LocalAccentPosition.current == AccentPosition.None }
    val targetFraction = activeGoal?.fraction(target)
    val contribution = when {
        !showPortion -> null
        portion == null -> empty
        else -> stringResource(R.string.portion_contribution, format(portion))
    }
    val accessibleValue = when {
        showPortion -> stringResource(R.string.portion_forecast_description, format(target), format(portion))
        targetFraction != null -> stringResource(R.string.diary_goal_fill, format(target), (targetFraction * 100).toInt())
        else -> format(target)
    }
    val action = if (onGoalClick != null && status != null && status != GoalStatus.Unrated) {
        Modifier.clip(MaterialTheme.shapes.small).clickable(
            role = Role.Button, onClickLabel = stringResource(R.string.explain_goal), onClick = onGoalClick,
        )
    } else Modifier
    Card(
        modifier = Modifier.weight(1f).then(action).semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(containerColor = containerColor),
    ) {
        SummaryCellText(labelRes, value, accent.color(), accessibleValue, activeGoal?.fraction(displayed), status, contribution)
    }
}

@Composable
internal fun SummaryCellText(
    @StringRes labelRes: Int,
    value: String,
    accent: Color,
    accessibleValue: String = value,
    fraction: Float? = null,
    status: GoalStatus? = null,
    contribution: String? = null,
    valueStyle: TextStyle = MaterialTheme.typography.totalValue,
) {
    val position = LocalAccentPosition.current
    // Все три места вместе занимают прежние 16 dp вертикальных отступов.
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        AccentSlot(position == AccentPosition.Top, accent, fraction)
        FittingText(
            value, valueStyle,
            Modifier.padding(horizontal = AppSpacing.related)
                .clearAndSetSemantics { text = AnnotatedString(accessibleValue) },
        )
        if (contribution != null) {
            FittingText(
                contribution, MaterialTheme.typography.labelMedium,
                Modifier.padding(horizontal = AppSpacing.related).clearAndSetSemantics {},
            )
        }
        AccentSlot(position == AccentPosition.Center, accent, fraction, middle = true)
        val label = stringResource(labelRes)
        if (status == null) {
            FittingText(label, MaterialTheme.typography.labelSmall, Modifier.padding(horizontal = AppSpacing.related))
        } else {
            val description = status.descriptionRes?.let { stringResource(it) }
            Crossfade(
                targetState = status,
                animationSpec = tween(StandardMotionMillis),
                modifier = Modifier.fillMaxWidth().clearAndSetSemantics {
                    text = AnnotatedString(if (description == null) label else "$label, $description")
                },
                label = "GoalSign",
            ) { visibleStatus ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = AppSpacing.related),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FittingText(label, MaterialTheme.typography.labelSmall, Modifier.weight(1f, fill = false), fillWidth = false)
                    if (visibleStatus != GoalStatus.Unrated) {
                        GoalSign(visibleStatus, Modifier.padding(start = 2.dp).size(12.dp))
                    }
                }
            }
        }
        AccentSlot(position == AccentPosition.Bottom, accent, fraction)
    }
}

@Composable
internal fun AccentSlot(visible: Boolean, color: Color, fraction: Float?, middle: Boolean = false) {
    Box(Modifier.fillMaxWidth(0.5f).height(if (middle) 4.dp else 6.dp), contentAlignment = Alignment.Center) {
        if (visible) {
            val track = if (fraction == null) color else color.copy(alpha = 0.2f)
            Box(Modifier.fillMaxWidth().height(2.dp).background(track, CapsuleShape)) {
                if (fraction != null && fraction > 0f) {
                    Spacer(Modifier.fillMaxWidth(fraction).height(2.dp).background(color, CapsuleShape))
                }
            }
        }
    }
}

/** Акценты подробной записи повторяют итоги дня без прогресса по целям. */
@Composable
internal fun EntryNutrients(nutrients: Nutrients, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
        EntryNutrientsCell(R.string.total_kcal, NutrientAccent.Calories, Format.kcal(nutrients.kcal))
        EntryNutrientsCell(R.string.total_protein, NutrientAccent.Protein, Format.macro(nutrients.protein))
        EntryNutrientsCell(R.string.total_fat, NutrientAccent.Fat, Format.macro(nutrients.fat))
        EntryNutrientsCell(R.string.total_carbs, NutrientAccent.Carbs, Format.macro(nutrients.carbs))
    }
}

@Composable
private fun RowScope.EntryNutrientsCell(@StringRes labelRes: Int, accent: NutrientAccent, value: String) {
    Surface(
        modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        SummaryCellText(labelRes, value, accent.color(), valueStyle = MaterialTheme.typography.entryValue)
    }
}

/** Текст по центру ячейки: длинная строка сжимается и не раздвигает соседние квадратики. */
@Composable
private fun FittingText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = true,
) {
    Text(
        text,
        modifier = if (fillWidth) modifier.fillMaxWidth() else modifier,
        style = style,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = style.fontSize),
    )
}

@Composable
internal fun Modifier.bottomScrim(): Modifier = background(
    Brush.verticalGradient(
        0f to Color.Transparent,
        1f to MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f),
    ),
)

/** Заголовок и прокручиваемая форма. По умолчанию кнопка скрыта при открытой клавиатуре. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FlowScreen(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    @StringRes formError: Int? = null,
    keepButtonAboveIme: Boolean = false,
    bottomBar: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(if (keepButtonAboveIme) modifier.fillMaxSize().imePadding() else modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(title, modifier = Modifier.semantics { heading() }) },
            actions = actions,
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(AppIcons.ArrowLeft, contentDescription = stringResource(R.string.back))
                }
            },
            windowInsets = WindowInsets(0, 0, 0, 0),
        )
        val scroll = rememberScrollState()
        val showButton = bottomBar != null && (keepButtonAboveIme || !WindowInsets.isImeVisible)
        var buttonHeight by remember { mutableIntStateOf(0) }
        val spare = if (showButton) with(LocalDensity.current) { buttonHeight.toDp() } else 0.dp
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(scroll)
                    .padding(bottom = spare)
                    .padding(horizontal = AppSpacing.screen, vertical = AppSpacing.group),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.group),
            ) {
                content()
                if (formError != null) {
                    Text(stringResource(formError), color = MaterialTheme.colorScheme.error)
                    LaunchedEffect(formError) {
                        // После измерения сообщения прокручиваем его выше кнопки.
                        withFrameNanos { }
                        scroll.animateScrollTo(scroll.maxValue)
                    }
                }
            }
            if (bottomBar != null) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = showButton,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = fadeIn(tween(ShortMotionMillis)),
                    exit = fadeOut(tween(ShortMotionMillis)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .bottomScrim()
                            .onSizeChanged { buttonHeight = it.height }
                            .navigationBarsPadding()
                            .padding(horizontal = AppSpacing.screen, vertical = AppSpacing.group),
                    ) { bottomBar() }
                }
            }
        }
    }
}

/** Обычная карточка: фон `surfaceContainer`, текст `onSurface`. Выделенные карточки задают цвета сами. */
@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        content = content,
    )
}

private val PrimaryButtonHeight = 52.dp
private val SecondaryButtonHeight = 48.dp

/**
 * «Добавить еду», «Новый продукт», «Новое блюдо» и дата в шапке дневника.
 */
internal val CapsuleButtonHeight = 40.dp

/**
 * Горизонталь остаётся библиотечной.
 * Вертикаль нулевая: внутреннее поле не держит прежние 52 dp компактной основной кнопки.
 * При крупном шрифте кнопку растит текст, не этот отступ.
 */
@Composable
private fun shortButtonContentPadding(): PaddingValues {
    val direction = LocalLayoutDirection.current
    val base = ButtonDefaults.ContentPadding
    return PaddingValues(
        start = base.calculateStartPadding(direction),
        top = 0.dp,
        end = base.calculateEndPadding(direction),
        bottom = 0.dp,
    )
}

/**
 * Крупная основная кнопка, не ниже 52 dp.
 * `compact` — видимые 40 dp в форме капсулы. Касание остаётся не меньше 48 dp:
 * лишние dp — пустое поле вокруг плашки, его добавляет сама кнопка Material.
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (compact) CapsuleButtonHeight else PrimaryButtonHeight),
        shape = CapsuleShape,
        contentPadding = if (compact) shortButtonContentPadding() else ButtonDefaults.ContentPadding,
    ) { ButtonLabel(text) }
}

/** Контурная кнопка не ниже 48 dp, форма капсулы. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    androidx.compose.material3.OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = SecondaryButtonHeight),
        shape = CapsuleShape,
        contentPadding = ButtonDefaults.ContentPadding,
    ) { ButtonLabel(text) }
}

@Composable
fun DangerButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    androidx.compose.material3.OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = SecondaryButtonHeight),
        shape = CapsuleShape,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
    ) { ButtonLabel(text) }
}

@Composable
private fun ButtonLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
}

@Composable
fun DangerTextButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.heightIn(min = SecondaryButtonHeight),
        shape = CapsuleShape,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
    ) { ButtonLabel(text) }
}

@Composable
fun SearchField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    @StringRes errorRes: Int? = null,
    hint: String? = null,
    imeAction: ImeAction = ImeAction.Search,
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    AppTextField(
        label = label,
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.focusRequester(focus),
        errorRes = errorRes,
        hint = hint,
        imeAction = imeAction,
        leadingIcon = { Icon(AppIcons.Search, contentDescription = null) },
        trailingIcon = if (value.isEmpty()) null else {
            {
                IconButton(onClick = {
                    onValueChange("")
                    focus.requestFocus()
                    keyboard?.show()
                }) {
                    Icon(AppIcons.X, contentDescription = stringResource(R.string.clear_search))
                }
            }
        },
    )
}

/**
 * Поле ввода с ошибкой или подсказкой под ним. Ошибка не очищает введённое значение.
 */
@Composable
fun AppTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    @StringRes errorRes: Int? = null,
    hint: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    singleLine: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val support: @Composable (() -> Unit)? = when {
        errorRes != null -> {
            { Text(stringResource(errorRes), style = MaterialTheme.typography.bodySmall) }
        }
        hint != null -> {
            { Text(hint, style = MaterialTheme.typography.bodySmall) }
        }
        else -> null
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        textStyle = MaterialTheme.typography.bodyLarge,
        label = { Text(label) },
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        isError = errorRes != null,
        supportingText = support,
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        shape = MaterialTheme.shapes.medium,
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    busy: Boolean = false,
    danger: Boolean = false,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(title) },
        text = content,
        shape = MaterialTheme.shapes.extraLarge,
        confirmButton = {
            if (danger) {
                DangerTextButton(confirmLabel, onConfirm, enabled = !busy)
            } else {
                TextButton(onClick = onConfirm, enabled = !busy) { ButtonLabel(confirmLabel) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
fun FoodCard(
    food: FoodSummary,
    name: String,
    onClick: (FoodSummary) -> Unit,
    labels: Set<FoodLabel> = emptySet(),
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
) {
    AppCard(Modifier.fillMaxWidth()) {
        FoodRow(
            kind = food.kind,
            name = name,
            per100 = food.per100,
            labels = labels,
            modifier = Modifier.heightIn(min = 56.dp)
                .combinedClickable(
                    role = Role.Button,
                    onLongClick = onLongClick,
                    onLongClickLabel = onLongClickLabel,
                    onClick = { onClick(food) },
                )
                .padding(horizontal = AppSpacing.compactHorizontal, vertical = AppSpacing.compactVertical),
        )
    }
}

@Composable
fun FoodRow(
    kind: FoodKind,
    name: String,
    modifier: Modifier = Modifier,
    per100: Nutrients? = null,
    labels: Set<FoodLabel> = emptySet(),
) {
    val type = kindLabel(kind)
    Row(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) { stateDescription = type },
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.group),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AppSpacing.related)) {
            Text(name, style = MaterialTheme.typography.titleSmall)
            per100?.let {
                val calories = stringResource(R.string.kcal_per_100, Format.kcal(it.kcal))
                FoodLabelRow(labels, calories) { value ->
                    Text(
                        value,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Icon(AppIcons.forFood(kind), contentDescription = null, tint = foodIconTint(kind))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CenteredMessage(
    text: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    icon: ImageVector? = if (isError) AppIcons.CircleAlert else null,
) {
    val compact = icon != null && WindowInsets.isImeVisible
    val color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.fillMaxWidth().padding(if (compact) AppSpacing.related else AppSpacing.screen),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) AppSpacing.related else AppSpacing.group),
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(if (compact) 48.dp else 56.dp),
                tint = color.copy(alpha = 0.7f),
            )
        }
        Text(
            text,
            color = color,
            style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Знак «тарелка-диаграмма». Секторы остаются раздельными цветами из `kbzhulik_logo`.
 * Вектор читается в конфигурации выбранной темы, а не системной ночи.
 */
@Composable
fun KbzhulikLogo(modifier: Modifier = Modifier, contentDescription: String? = null) {
    val dark = LocalKbzhulikDarkTheme.current
    val base = LocalContext.current
    val themed = remember(base, dark) {
        val config = Configuration(base.resources.configuration)
        val night = if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
        base.createConfigurationContext(config)
    }
    key(dark) {
        CompositionLocalProvider(LocalContext provides themed) {
            Image(
                painter = painterResource(R.drawable.kbzhulik_logo),
                contentDescription = contentDescription,
                modifier = modifier,
            )
        }
    }
}

@Composable
fun ErrorWithRetry(@StringRes message: Int, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CenteredMessage(stringResource(message), isError = true)
        SecondaryButton(stringResource(R.string.retry), onRetry)
    }
}
