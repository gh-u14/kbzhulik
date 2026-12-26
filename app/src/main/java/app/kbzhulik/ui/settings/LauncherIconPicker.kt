package app.kbzhulik.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.kbzhulik.R
import app.kbzhulik.data.IconBackground
import app.kbzhulik.data.IconDrawing
import app.kbzhulik.data.IconShape
import app.kbzhulik.data.LauncherIcon
import app.kbzhulik.ui.common.AppCard
import app.kbzhulik.ui.common.AppIcons
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.SecondaryButton
import app.kbzhulik.ui.theme.AppSpacing

@Composable
private fun IconPreview(icon: LauncherIcon, size: Dp) {
    val context = LocalContext.current
    val pixels = with(LocalDensity.current) { size.roundToPx() }
    val preview = remember(context, icon.mipmap, pixels) {
        checkNotNull(context.getDrawable(icon.mipmap)).toBitmap(pixels, pixels).asImageBitmap()
    }
    Image(preview, contentDescription = null, modifier = Modifier.size(size))
}

@Composable
private fun ShapeChoices(draft: LauncherIcon, select: (LauncherIcon) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 224.dp) 4 else 2
        Column(Modifier.selectableGroup()) {
            for (row in IconShape.entries.chunked(columns)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    for (shape in row) {
                        val option = LauncherIcon.find(draft.drawing, draft.background, shape)
                        val selected = option == draft
                        val label = stringResource(shape.label)
                        Box(
                            Modifier.size(56.dp)
                                .semantics { contentDescription = label }
                                .selectable(selected, role = Role.RadioButton, onClick = { select(option) })
                                .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary,
                                    MaterialTheme.shapes.medium) else Modifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            IconPreview(option, 42.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawingChoices(draft: LauncherIcon, select: (LauncherIcon) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 456.dp * LocalDensity.current.fontScale) 3 else 1
        Column(Modifier.selectableGroup()) {
            for (row in IconDrawing.entries.chunked(columns)) {
                Row(Modifier.fillMaxWidth()) {
                    for (drawing in row) {
                        val option = LauncherIcon.find(drawing, draft.background, draft.shape)
                        val selected = option == draft
                        Row(
                            Modifier.weight(1f).heightIn(min = 48.dp)
                                .selectable(selected, role = Role.RadioButton, onClick = { select(option) }),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.group),
                        ) {
                            RadioButton(selected, onClick = null)
                            IconPreview(option, 32.dp)
                            Text(stringResource(drawing.label), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
internal fun LauncherIconPicker(current: LauncherIcon?, apply: (LauncherIcon) -> Unit) {
    var draft by rememberSaveable(current) { mutableStateOf(current ?: LauncherIcon.Green) }
    val changed = current != draft
    AppCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.group),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppSpacing.cards)) {
                IconPreview(draft, 96.dp)
                Column {
                    Text(
                        stringResource(if (changed) R.string.app_icon_preview else R.string.app_icon_active),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        stringResource(
                            R.string.app_icon_pair,
                            stringResource(draft.shape.label),
                            stringResource(draft.drawing.label),
                            stringResource(draft.background.label),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(stringResource(R.string.app_icon_shape), style = MaterialTheme.typography.labelLarge)
            ShapeChoices(draft) { draft = it }
            Text(stringResource(R.string.app_icon_drawing), style = MaterialTheme.typography.labelLarge)
            DrawingChoices(draft) { draft = it }
            Text(stringResource(R.string.app_icon_background), style = MaterialTheme.typography.labelLarge)
            BackgroundPalette(draft.background) { draft = LauncherIcon.find(draft.drawing, it, draft.shape) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppSpacing.group)) {
                SecondaryButton(
                    stringResource(R.string.cancel),
                    { draft = current ?: LauncherIcon.Green },
                    Modifier.weight(1f),
                    enabled = changed && current != null,
                )
                PrimaryButton(
                    stringResource(R.string.app_icon_apply),
                    { apply(draft) },
                    Modifier.weight(1f),
                    enabled = changed,
                )
            }
        }
    }
}

@Composable
private fun BackgroundPalette(selected: IconBackground, onSelect: (IconBackground) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = when {
            maxWidth >= 288.dp -> 6
            maxWidth >= 144.dp -> 3
            else -> 2
        }
        Column(Modifier.selectableGroup()) {
            for (row in IconBackground.entries.chunked(columns)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    for (option in row) {
                        val color = colorResource(option.color)
                        val label = stringResource(option.label)
                        val checked = selected == option
                        Box(
                            Modifier.size(48.dp)
                                .semantics { contentDescription = label }
                                .selectable(checked, role = Role.RadioButton, onClick = { onSelect(option) }),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier.size(36.dp).background(color, CircleShape)
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (checked) {
                                    Icon(
                                        AppIcons.GoalMet, contentDescription = null,
                                        tint = if (color.luminance() > 0.18f) Color.Black else Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
