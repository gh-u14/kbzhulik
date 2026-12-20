package app.kbzhulik.ui.common

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.kbzhulik.R
import app.kbzhulik.ui.theme.CapsuleShape

private val TouchHeight = 48.dp
private val CapsuleInset = (TouchHeight - CapsuleButtonHeight) / 2

@Composable
internal fun SearchCapsule(
    label: String,
    query: String,
    onQueryChange: (String) -> Unit,
    focus: FocusRequester = remember { FocusRequester() },
    interactions: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focused by interactions.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyLarge
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = label },
        singleLine = true,
        interactionSource = interactions,
        textStyle = style.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    ) { input ->
        Box {
            Box(
                Modifier.matchParentSize().padding(vertical = CapsuleInset)
                    .border(if (focused) 2.dp else 1.dp, if (focused) colors.primary else colors.outline, CapsuleShape),
            )
            Row(
                Modifier.fillMaxWidth().heightIn(min = TouchHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(TouchHeight), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Search, contentDescription = null, tint = colors.onSurfaceVariant)
                }
                Box(Modifier.weight(1f).padding(vertical = 10.dp)) {
                    if (query.isEmpty()) {
                        Text(label, Modifier.clearAndSetSemantics {}, style = style, color = colors.onSurfaceVariant)
                    }
                    input()
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        modifier = Modifier.size(TouchHeight),
                        onClick = {
                            onQueryChange("")
                            focus.requestFocus()
                            keyboard?.show()
                        },
                    ) {
                        Icon(AppIcons.X, contentDescription = stringResource(R.string.clear_search))
                    }
                }
            }
        }
    }
}
