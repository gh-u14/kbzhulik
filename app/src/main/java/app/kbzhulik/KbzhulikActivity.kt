package app.kbzhulik

import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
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
import app.kbzhulik.ui.launchFrame
import app.kbzhulik.ui.theme.KbzhulikTheme
import kotlinx.coroutines.Dispatchers

class KbzhulikActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val fresh = savedInstanceState == null
        // Статический ярлык запускает новую задачу. Из недавних восстанавливаем обычный дневник.
        val shortcut = intent.action.takeIf {
            fresh && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0
        }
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
            val palette = mode.palette(isSystemInDarkTheme())
            val dark = palette.isDark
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
                palette = palette,
                accentPosition = accents,
                coloredFoodIcons = coloredFoodIcons,
                coloredFoodLabels = coloredFoodLabels,
            ) { AppRoot(diary, shortcut) }
        }
    }

    private var launchAnimation: ValueAnimator? = null

    private fun setupLaunchFade() {
        val decor = window.decorView as ViewGroup
        if (Build.VERSION.SDK_INT >= 31) {
            splashScreen.setOnExitAnimationListener { splash ->
                splashScreen.clearOnExitAnimationListener()
                // Продолжаем движение системного значка без замены его размера, цвета и маски.
                animateLaunch(splash, splash.iconView) { splash.remove() }
            }
        } else {
            decor.doOnPreDraw {
                val layer = FrameLayout(this).apply {
                    setBackgroundColor(getColor(R.color.background))
                    layout(0, 0, decor.width, decor.height)
                }
                decor.overlay.add(layer)
                animateLaunch(layer, null) { decor.overlay.remove(layer) }
            }
        }
    }

    private fun animateLaunch(layer: ViewGroup, systemIcon: View?, remove: () -> Unit) {
        if (isFinishing || isDestroyed || !ValueAnimator.areAnimatorsEnabled()) {
            remove()
            return
        }
        val icon = systemIcon ?: ImageView(this).apply {
            setImageResource(R.drawable.kbzhulik_logo)
            val size = drawable.intrinsicWidth
            val x = (layer.width - size) / 2
            val y = (layer.height - size) / 2
            layout(x, y, x + size, y + size)
            layer.overlay.add(this)
        }
        launchAnimation = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = LaunchFadeMillis.toLong()
            interpolator = LinearInterpolator()
            addUpdateListener {
                val frame = launchFrame(it.animatedFraction)
                icon.scaleX = frame.scale
                icon.scaleY = frame.scale
                icon.rotation = frame.rotation
                layer.alpha = frame.opacity
            }
            doOnEnd {
                launchAnimation = null
                remove()
            }
        }
        launchAnimation?.start()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) launchAnimation?.end()
        return super.dispatchTouchEvent(event)
    }

    override fun onStop() {
        launchAnimation?.end()
        super.onStop()
    }

    private companion object {
        val LIGHT_SCRIM = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1B, 0x1B, 0x1B)
    }
}
