package app.kbzhulik.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.LocalContext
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
import app.kbzhulik.data.LauncherIcon
import app.kbzhulik.ui.common.AppCard
import app.kbzhulik.ui.common.AppIcons
import app.kbzhulik.ui.common.PrimaryButton
import app.kbzhulik.ui.common.SecondaryButton
import app.kbzhulik.ui.theme.AppSpacing

private val drawings = listOf(
    IconDrawing.Green to R.string.app_icon_green,
    IconDrawing.Dark to R.string.app_icon_dark,
    IconDrawing.Glass to R.string.app_icon_glass,
)

@Composable
internal fun LauncherIconPicker(current: LauncherIcon?, apply: (LauncherIcon) -> Unit) {
    var draft by rememberSaveable(current) { mutableStateOf(current ?: LauncherIcon.Green) }
    val changed = current != draft
    val context = LocalContext.current
    val preview = remember(context, draft) {
        checkNotNull(context.getDrawable(draft.mipmap)).toBitmap().asImageBitmap()
    }
    AppCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.group),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppSpacing.cards)) {
                Image(preview, contentDescription = null, modifier = Modifier.size(96.dp))
                Column {
                    Text(
                        stringResource(if (changed) R.string.app_icon_preview else R.string.app_icon_active),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        stringResource(
                            R.string.app_icon_pair,
                            stringResource(drawings.first { it.first == draft.drawing }.second),
                            stringResource(draft.background.label),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(stringResource(R.string.app_icon_drawing), style = MaterialTheme.typography.labelLarge)
            SettingsChoice(draft.drawing, { draft = LauncherIcon.find(it, draft.background) }, drawings, 340)
            Text(stringResource(R.string.app_icon_background), style = MaterialTheme.typography.labelLarge)
            BackgroundPalette(draft.background) { draft = LauncherIcon.find(draft.drawing, it) }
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
            maxWidth >= 192.dp -> 4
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
