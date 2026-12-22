package ca.fromgravelhill.gospel

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.fromgravelhill.gospel.data.Settings
import ca.fromgravelhill.gospel.data.ThemeMode
import ca.fromgravelhill.gospel.ui.AppRoot
import ca.fromgravelhill.gospel.ui.theme.GospelTheme
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ktor3.KtorNetworkFetcherFactory
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The whole app on screen: theme, covers and every screen. The Android activity and the
 * iPhone app both show this.
 *
 * Built and maintained by From Gravel Hill Enterprises - https://fromgravelhill.ca/
 */
@Composable
fun GospelContent(app: AppServices, openPlayerRequest: MutableStateFlow<Boolean>) {
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context)
            .components { add(KtorNetworkFetcherFactory(httpClient = { app.http.client })) }
            .build()
    }
    CompositionLocalProvider(LocalApp provides app) {
        val settings by app.prefs.settings.collectAsStateWithLifecycle(initialValue = Settings())
        val heroUnderStatusBar by SystemBars.lightIcons.collectAsStateWithLifecycle()
        val catalog by app.catalog.catalog.collectAsStateWithLifecycle()
        val dark = when (settings.theme) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
        LaunchedEffect(dark, heroUnderStatusBar) {
            app.platform.setStatusBarLightIcons(dark || heroUnderStatusBar)
        }
        GospelTheme(mode = settings.theme, dynamicColor = settings.dynamicColor) {
            if (catalog == null) {
                // Only for a moment on the first start, while the built-in content list is read.
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                AppRoot(openPlayerRequest = openPlayerRequest)
            }
        }
    }
}

/** Short messages shown at the bottom of the screen on iPhone. */
object AppMessages {
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
}
