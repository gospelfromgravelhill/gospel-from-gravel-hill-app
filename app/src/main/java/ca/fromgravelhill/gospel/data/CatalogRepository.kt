package ca.fromgravelhill.gospel.data

import android.content.Context
import android.util.Log
import ca.fromgravelhill.gospel.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Request
import java.io.File

/**
 * Keeps the content list. It starts from the copy built into the app (so the app works
 * offline from the first launch), then uses a newer saved copy, then checks online.
 */
class CatalogRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }
    private val savedFile = File(context.filesDir, "catalog.json")
    private val lock = Mutex()

    private val _catalog = MutableStateFlow<Catalog?>(null)
    val catalog: StateFlow<Catalog?> = _catalog.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) {
        lock.withLock {
            if (_catalog.value != null) return@withLock
            val bundled = runCatching {
                context.assets.open("catalog.json").use { json.decodeFromString<Catalog>(it.reader().readText()) }
            }.onFailure { Log.w(TAG, "Built-in content list could not be read", it) }.getOrNull()
            val saved = runCatching {
                if (savedFile.exists()) json.decodeFromString<Catalog>(savedFile.readText()) else null
            }.getOrNull()
            _catalog.value = newest(bundled, saved) ?: Catalog()
        }
    }

    /** Downloads the latest content list. Returns true when something new arrived. */
    suspend fun refresh(force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val url = BuildConfig.CATALOG_URL
        if (url.isBlank()) return@withContext false
        val prefs = context.getSharedPreferences("catalog", Context.MODE_PRIVATE)
        val last = prefs.getLong("lastCheck", 0L)
        if (!force && System.currentTimeMillis() - last < CHECK_EVERY_MS) return@withContext false
        if (_refreshing.value) return@withContext false
        _refreshing.value = true
        try {
            val request = Request.Builder().url(url).header("Cache-Control", "no-cache").build()
            Http.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext false
                val text = response.body?.string() ?: return@withContext false
                val fresh = json.decodeFromString<Catalog>(text)
                prefs.edit().putLong("lastCheck", System.currentTimeMillis()).apply()
                if (fresh.tracts.isEmpty() && fresh.audioSessions.isEmpty()) return@withContext false
                val current = _catalog.value
                if (current != null && current.generated >= fresh.generated) return@withContext false
                val tmp = File(savedFile.parentFile, "catalog.json.tmp")
                tmp.writeText(text)
                tmp.renameTo(savedFile)
                _catalog.value = fresh
                true
            }
        } catch (e: Exception) {
            Log.i(TAG, "Content check skipped: ${e.message}")
            false
        } finally {
            _refreshing.value = false
        }
    }

    fun lastChecked(): Long =
        context.getSharedPreferences("catalog", Context.MODE_PRIVATE).getLong("lastCheck", 0L)

    private fun newest(a: Catalog?, b: Catalog?): Catalog? = when {
        a == null -> b
        b == null -> a
        b.generated > a.generated -> b
        else -> a
    }

    companion object {
        private const val TAG = "Catalog"
        private const val CHECK_EVERY_MS = 6L * 60 * 60 * 1000
    }
}
