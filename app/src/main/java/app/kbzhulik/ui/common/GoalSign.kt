package app.kbzhulik.ui.common

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.kbzhulik.R
import app.kbzhulik.domain.GoalStatus
import app.kbzhulik.ui.theme.LocalKbzhulikDarkTheme

internal val GoalStatus.descriptionRes: Int?
    get() = when (this) {
        GoalStatus.Unrated -> null
        GoalStatus.Met -> R.string.goal_met
        GoalStatus.FarBelow -> R.string.goal_far_below
        GoalStatus.Below -> R.string.goal_below
        GoalStatus.Above -> R.string.goal_above
        GoalStatus.FarAbove -> R.string.goal_far_above
    }

// Описание читает подпись рядом со знаком, включая название показателя.
@Composable
internal fun GoalSign(status: GoalStatus, modifier: Modifier) {
    val dark = LocalKbzhulikDarkTheme.current
    val amber = if (dark) Color(0xFFFFCA70) else Color(0xFF935800)
    val red = if (dark) Color(0xFFF6A3A3) else Color(0xFFA13F46)
    val (icon, tint) = when (status) {
        GoalStatus.Unrated -> return
        GoalStatus.Met -> AppIcons.GoalMet to if (dark) Color(0xFF85DDA5) else Color(0xFF196B42)
        GoalStatus.Below -> AppIcons.GoalBelow to amber
        GoalStatus.Above -> AppIcons.GoalAbove to amber
        GoalStatus.FarAbove -> AppIcons.GoalFarAbove to red
        GoalStatus.FarBelow -> AppIcons.GoalFarBelow to red
    }
    Icon(icon, contentDescription = null, modifier = modifier, tint = tint)
}
