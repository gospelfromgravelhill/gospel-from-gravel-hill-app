package ca.fromgravelhill.gospel

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.fromgravelhill.gospel.data.Settings
import ca.fromgravelhill.gospel.data.ThemeMode
import ca.fromgravelhill.gospel.ui.AppRoot
import ca.fromgravelhill.gospel.ui.theme.GospelTheme
import kotlinx.coroutines.flow.MutableStateFlow

/** Lets the Home screen ask for light status bar icons while its photo is behind them. */
object SystemBars {
    val lightIcons = MutableStateFlow(false)
}

class MainActivity : ComponentActivity() {

    private val openPlayer = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = gospelApp
        splash.setKeepOnScreenCondition { app.catalog.catalog.value == null }
        app.player.connect()
        handle(intent)

        setContent {
            val settings by app.prefs.settings.collectAsStateWithLifecycle(initialValue = Settings())
            val heroUnderStatusBar by SystemBars.lightIcons.collectAsStateWithLifecycle()
            val dark = when (settings.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            DisposableEffect(dark, heroUnderStatusBar) {
                enableEdgeToEdge(
                    statusBarStyle = if (heroUnderStatusBar) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { dark }
                    },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
                )
                onDispose { }
            }
            GospelTheme(mode = settings.theme, dynamicColor = settings.dynamicColor) {
                AppRoot(openPlayerRequest = openPlayer)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        if (intent?.action == ACTION_OPEN_PLAYER) openPlayer.value = true
    }

    companion object {
        private val LIGHT_SCRIM = AndroidColor.argb(0xe6, 0xFF, 0xFF, 0xFF)
        private val DARK_SCRIM = AndroidColor.argb(0x80, 0x1b, 0x1b, 0x1b)
        const val ACTION_OPEN_PLAYER = "ca.fromgravelhill.gospel.OPEN_PLAYER"
    }
}
