package ca.fromgravelhill.gospel

import androidx.compose.runtime.staticCompositionLocalOf
import ca.fromgravelhill.gospel.audio.AudioPlayer
import ca.fromgravelhill.gospel.data.CatalogRepository
import ca.fromgravelhill.gospel.data.Http
import ca.fromgravelhill.gospel.data.NewContentAlerts
import ca.fromgravelhill.gospel.data.Offline
import ca.fromgravelhill.gospel.data.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * The parts of the app that live for as long as the app runs: the content list, settings,
 * saved files, alerts and the player. Made once when the app starts, on Android and iPhone alike.
 *
 * The Gospel from Gravel Hill.
 * Built and maintained by From Gravel Hill Enterprises - https://fromgravelhill.ca/
 */
class AppServices(val platform: Platform) {

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val http = Http(platform.userAgent)
    val prefs = Prefs(platform.filesDir)
    val offline = Offline(this)
    val catalog = CatalogRepository(this)
    val alerts = NewContentAlerts(this)
    val player: AudioPlayer by lazy { platform.createPlayer(this) }

    private var started = false

    /** Loads the content list and checks online for anything new. Safe to call more than once. */
    fun start() {
        if (started) return
        started = true
        alerts.init()
        scope.launch {
            catalog.load()
            catalog.refresh()
            // What the app shows now counts as seen, so alerts only announce later additions.
            if (alerts.enabled.value) catalog.catalog.value?.let { alerts.markSeen(it) }
        }
    }
}

/** Gives every screen the running app's services. */
val LocalApp = staticCompositionLocalOf<AppServices> { error("The app services were not provided") }

/** Lets the Home screen ask for light status bar icons while its photo is behind them. */
object SystemBars {
    val lightIcons = MutableStateFlow(false)
}
