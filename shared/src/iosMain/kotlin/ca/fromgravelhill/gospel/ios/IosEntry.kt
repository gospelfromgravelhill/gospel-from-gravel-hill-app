package ca.fromgravelhill.gospel.ios

import androidx.compose.ui.window.ComposeUIViewController
import ca.fromgravelhill.gospel.AppServices
import ca.fromgravelhill.gospel.GospelContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import platform.UIKit.UIViewController

/*
 * What the Swift app calls (iosApp/iosApp/AppDelegate.swift). From Swift these are
 * IosEntryKt.startApp(bridge:), IosEntryKt.MainViewController() and so on.
 *
 * The Gospel from Gravel Hill - built and maintained by From Gravel Hill Enterprises - https://fromgravelhill.ca/
 */

private var services: AppServices? = null
private val openPlayerRequest = MutableStateFlow(false)

/** Call once, as the app starts, before anything else. */
fun startApp(bridge: IosBridge) {
    if (services != null) return
    val app = AppServices(IosPlatform(bridge))
    services = app
    app.start()
}

/** The whole app's screens, for the window's root view controller. */
fun MainViewController(): UIViewController {
    val app = services ?: error("startApp must be called first")
    app.player.connect()
    return ComposeUIViewController {
        GospelContent(app = app, openPlayerRequest = openPlayerRequest)
    }
}

/** Opens the full player screen (used when the person taps the app's audio on the lock screen). */
fun openPlayer() {
    openPlayerRequest.value = true
}

/** The background check for new content (iOS background refresh). Calls [done] when finished. */
fun runBackgroundContentCheck(done: IosBoolCallback) {
    val app = services
    if (app == null) {
        done.done(false)
        return
    }
    CoroutineScope(Dispatchers.Main).launch {
        val ok = runCatching { app.alerts.runCheck() }.isSuccess
        done.done(ok)
    }
}

/** When the app comes back to the screen: look for new content (at most every few hours). */
fun appBecameActive() {
    val app = services ?: return
    app.scope.launch { app.catalog.refresh() }
}
