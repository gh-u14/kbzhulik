package app.kbzhulik

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.kbzhulik.ui.AppRoot
import app.kbzhulik.ui.theme.KbzhulikTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            KbzhulikTheme { AppRoot() }
        }
    }
}
