package app.kbzhulik

import android.animation.ValueAnimator
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.animation.doOnEnd
import androidx.core.view.doOnPreDraw
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.kbzhulik.ui.AppRoot
import app.kbzhulik.ui.LaunchFadeMillis
import app.kbzhulik.ui.diary.DiaryViewModel
import app.kbzhulik.ui.theme.KbzhulikTheme
import kotlinx.coroutines.Dispatchers

class KbzhulikActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val fresh = savedInstanceState == null
        val diary = viewModels<DiaryViewModel> {
            viewModelFactory {
                initializer {
                    DiaryViewModel(appContainer.service, createSavedStateHandle(), Dispatchers.IO, startImmediately = fresh)
                }
            }
        }.value
        if (fresh && ValueAnimator.areAnimatorsEnabled()) setupLaunchFade()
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
            ) { AppRoot(diary) }
        }
    }

    // В overlay только цвет системного окна. Он не получает касаний и не дублирует логотип.
    private fun setupLaunchFade() {
        val decor = window.decorView
        val background = ColorDrawable(getColor(R.color.background))
        fun fade() {
            if (isFinishing || isDestroyed || !ValueAnimator.areAnimatorsEnabled()) return
            background.setBounds(0, 0, decor.width, decor.height)
            decor.overlay.add(background)
            ValueAnimator.ofInt(255, 0).apply {
                duration = LaunchFadeMillis.toLong()
                addUpdateListener { background.alpha = it.animatedValue as Int }
                doOnEnd { decor.overlay.remove(background) }
                start()
            }
        }
        if (Build.VERSION.SDK_INT >= 31) {
            splashScreen.setOnExitAnimationListener { splash ->
                splashScreen.clearOnExitAnimationListener()
                fade()
                splash.remove()
            }
        } else {
            decor.doOnPreDraw { fade() }
        }
    }

    private companion object {
        val LIGHT_SCRIM = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1B, 0x1B, 0x1B)
    }
}
