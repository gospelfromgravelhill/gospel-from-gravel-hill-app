package ca.fromgravelhill.gospel.data

import ca.fromgravelhill.gospel.AppConfig
import ca.fromgravelhill.gospel.AppServices
import ca.fromgravelhill.gospel.resources.Res
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.SYSTEM
import org.jetbrains.compose.resources.ExperimentalResourceApi

/**
 * Keeps the content list. It starts from the copy built into the app (so the app works
 * offline from the first launch), then uses a newer saved copy, then checks online.
 */
class CatalogRepository(private val app: AppServices) {

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }
    private val fs = FileSystem.SYSTEM
    private val savedFile = app.platform.filesDir.toPath() / "catalog.json"
    private val store by lazy { app.platform.store("catalog") }
    private val lock = Mutex()

    private val _catalog = MutableStateFlow<Catalog?>(null)
    val catalog: StateFlow<Catalog?> = _catalog.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    @OptIn(ExperimentalResourceApi::class)
    suspend fun load() = withContext(Dispatchers.IO) {
        lock.withLock {
            if (_catalog.value != null) return@withLock
            val bundled = runCatching {
                parse(Res.readBytes("files/catalog.json").decodeToString())
            }.onFailure { println("Built-in content list could not be read: ${it.message}") }.getOrNull()
            val saved = runCatching {
                if (fs.exists(savedFile)) parse(fs.read(savedFile) { readUtf8() }) else null
            }.getOrNull()
            _catalog.value = newest(bundled, saved) ?: Catalog()
        }
    }

    fun parse(text: String): Catalog = json.decodeFromString(Catalog.serializer(), text)

    /** Downloads the latest content list. Returns true when something new arrived. */
    suspend fun refresh(force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val url = AppConfig.CATALOG_URL
        if (url.isBlank()) return@withContext false
        val last = store.getLong("lastCheck", 0L)
        if (!force && nowMillis() - last < CHECK_EVERY_MS) return@withContext false
        if (_refreshing.value) return@withContext false
        _refreshing.value = true
        try {
            val response = app.http.client.get(url) { header(HttpHeaders.CacheControl, "no-cache") }
            if (response.status.value !in 200..299) return@withContext false
            val text = response.bodyAsText()
            val fresh = parse(text)
            store.putLong("lastCheck", nowMillis())
            if (fresh.tracts.isEmpty() && fresh.audioSessions.isEmpty()) return@withContext false
            val current = _catalog.value
            if (current != null && current.generated >= fresh.generated) return@withContext false
            val tmp = savedFile.parent!! / "catalog.json.tmp"
            fs.write(tmp) { writeUtf8(text) }
            fs.atomicMove(tmp, savedFile)
            _catalog.value = fresh
            true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            println("Content check skipped: ${e.message}")
            false
        } finally {
            _refreshing.value = false
        }
    }

    fun lastChecked(): Long = store.getLong("lastCheck", 0L)

    private fun newest(a: Catalog?, b: Catalog?): Catalog? = when {
        a == null -> b
        b == null -> a
        b.generated > a.generated -> b
        else -> a
    }

    companion object {
        private const val CHECK_EVERY_MS = 6L * 60 * 60 * 1000
    }
}
