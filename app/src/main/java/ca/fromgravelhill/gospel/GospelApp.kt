package ca.fromgravelhill.gospel

import android.app.Application
import android.content.Context
import ca.fromgravelhill.gospel.audio.PlayerConnection
import ca.fromgravelhill.gospel.data.CatalogRepository
import ca.fromgravelhill.gospel.data.NewContentAlerts
import ca.fromgravelhill.gospel.data.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The Gospel from Gravel Hill.
 * Built and maintained by From Gravel Hill Enterprises - https://fromgravelhill.ca/
 */
class GospelApp : Application() {

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var catalog: CatalogRepository
        private set
    lateinit var prefs: Prefs
        private set
    lateinit var player: PlayerConnection
        private set

    override fun onCreate() {
        super.onCreate()
        catalog = CatalogRepository(this)
        prefs = Prefs(this)
        player = PlayerConnection(this, prefs)
        NewContentAlerts.init(this)
        scope.launch {
            catalog.load()
            catalog.refresh()
            // What the app shows now counts as seen, so alerts only announce later additions.
            if (NewContentAlerts.enabled.value) catalog.catalog.value?.let { NewContentAlerts.markSeen(this@GospelApp, it) }
        }
    }
}

val Context.gospelApp: GospelApp get() = applicationContext as GospelApp
