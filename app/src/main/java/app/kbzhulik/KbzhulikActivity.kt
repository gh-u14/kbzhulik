package app.kbzhulik

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.ui.AppRoot
import app.kbzhulik.ui.theme.KbzhulikTheme

class KbzhulikActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val themePreferences = appContainer.themePreferences
        setContent {
            val mode by themePreferences.mode.collectAsStateWithLifecycle()
            val coloredFoodIcons by themePreferences.coloredFoodIcons.collectAsStateWithLifecycle()
            val accents by themePreferences.accentPosition.collectAsStateWithLifecycle()
            val dark = mode.isDark(isSystemInDarkTheme())
            // Значки системных панелей следуют выбранной теме, а не только системной.
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
                )
                onDispose {}
            }
            val coloredFoodLabels by themePreferences.coloredFoodLabels.collectAsStateWithLifecycle()
            KbzhulikTheme(
                darkTheme = dark,
                accentPosition = accents,
                coloredFoodIcons = coloredFoodIcons,
                coloredFoodLabels = coloredFoodLabels,
            ) { AppRoot() }
        }
    }

    private companion object {
        val LIGHT_SCRIM = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1B, 0x1B, 0x1B)
    }
}
