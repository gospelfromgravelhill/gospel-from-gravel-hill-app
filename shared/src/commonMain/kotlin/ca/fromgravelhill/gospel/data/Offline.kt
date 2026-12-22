package ca.fromgravelhill.gospel.data

import ca.fromgravelhill.gospel.AppServices
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.contentLength
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.IO
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM
import okio.buffer
import okio.use
import okio.ByteString.Companion.encodeUtf8

/**
 * Files kept on the phone. Saved items live in files/offline (kept until removed);
 * PDFs opened without saving go to cache/reading (the phone may clear them).
 */
class Offline(private val app: AppServices) {

    private val fs = FileSystem.SYSTEM
    private val scheduler: DownloadScheduler by lazy { app.platform.createDownloadScheduler(app) }

    private val _progress = MutableStateFlow<Map<String, Float>>(emptyMap())
    /** Download progress (0..1) for files being saved, by web address. */
    val progress: StateFlow<Map<String, Float>> = _progress.asStateFlow()

    private val _changes = MutableStateFlow(0)
    /** Goes up whenever a saved file is added or removed. */
    val changes: StateFlow<Int> = _changes.asStateFlow()

    val offlineDir: Path get() = (app.platform.filesDir.toPath() / "offline").also { fs.createDirectories(it) }
    val readingDir: Path get() = (app.platform.cacheDir.toPath() / "reading").also { fs.createDirectories(it) }
    val shareDir: Path get() = (app.platform.cacheDir.toPath() / "share").also { fs.createDirectories(it) }

    fun savedFile(url: String): Path = offlineDir / (hash(url) + "." + extension(url))
    fun cachedFile(url: String): Path = readingDir / (hash(url) + "." + extension(url))

    fun isSaved(url: String) = fs.exists(savedFile(url))

    /** The best local copy of a file, if there is one. */
    fun localCopy(url: String): Path? {
        val saved = savedFile(url)
        if (fs.exists(saved)) return saved
        val cached = cachedFile(url)
        return if (fs.exists(cached)) cached else null
    }

    fun save(url: String) {
        if (isSaved(url)) return
        _progress.update { it + (url to 0f) }
        scheduler.enqueue(url)
    }

    fun remove(url: String) {
        scheduler.cancel(url)
        _progress.update { it - url }
        val file = savedFile(url)
        fs.delete(file, mustExist = false)
        fs.delete(file.parent!! / (file.name + ".part"), mustExist = false)
        _changes.update { it + 1 }
    }

    fun removeAll() {
        scheduler.cancelAll()
        _progress.value = emptyMap()
        fs.list(offlineDir).forEach { fs.delete(it, mustExist = false) }
        _changes.update { it + 1 }
    }

    fun clearReadingCache() {
        fs.list(readingDir).forEach { fs.delete(it, mustExist = false) }
    }

    fun offlineBytes(): Long = folderBytes(offlineDir)
    fun cacheBytes(): Long = folderBytes(readingDir)

    fun isInReadingCache(path: Path): Boolean = path.parent == readingDir

    fun delete(path: Path) = fs.delete(path, mustExist = false)

    private fun folderBytes(dir: Path): Long =
        fs.list(dir).sumOf { fs.metadataOrNull(it)?.size ?: 0L }

    fun setProgress(url: String, value: Float?) {
        _progress.update { if (value == null) it - url else it + (url to value) }
    }

    fun notifyChanged() = _changes.update { it + 1 }

    /**
     * Downloads [url] into [target], continuing a half-finished download when it can.
     * [onProgress] gets 0..1, or -1 when the size is not known.
     */
    suspend fun download(url: String, target: Path, onProgress: (Float) -> Unit = {}): Unit = withContext(Dispatchers.IO) {
        val part = target.parent!! / (target.name + ".part")
        var existing = fs.metadataOrNull(part)?.size ?: 0L
        app.http.client.prepareGet(url) {
            if (existing > 0) header(HttpHeaders.Range, "bytes=$existing-")
        }.execute { response ->
            val code = response.status.value
            if (code == 416) {
                // The part file is already complete.
                fs.atomicMove(part, target)
                return@execute
            }
            if (code !in 200..299) throw IOException("HTTP $code")
            val append = code == 206 && existing > 0
            if (!append) existing = 0L
            val length = response.contentLength() ?: -1L
            val total = if (length > 0) length + existing else -1L
            val channel = response.bodyAsChannel()
            val sink = if (append) fs.appendingSink(part) else fs.sink(part)
            sink.buffer().use { out ->
                val buffer = ByteArray(64 * 1024)
                var done = existing
                var lastReport = 0L
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = channel.readAvailable(buffer, 0, buffer.size)
                    if (n < 0) break
                    if (n == 0) {
                        if (channel.isClosedForRead) break
                        continue
                    }
                    out.write(buffer, 0, n)
                    done += n
                    val now = nowMillis()
                    if (now - lastReport > 250) {
                        lastReport = now
                        onProgress(if (total > 0) done.toFloat() / total else -1f)
                    }
                }
            }
            val written = fs.metadataOrNull(part)?.size ?: 0L
            if (total > 0 && written < total) throw IOException("Download was cut short")
            fs.delete(target, mustExist = false)
            fs.atomicMove(part, target)
            onProgress(1f)
        }
    }

    companion object {
        fun hash(url: String): String = url.encodeUtf8().sha1().hex()

        fun extension(url: String): String {
            val name = url.substringBefore('?').substringAfterLast('/')
            val ext = name.substringAfterLast('.', "").lowercase()
            return if (ext.length in 2..4) ext else "bin"
        }
    }
}

/**
 * Saves files while the app is open, a few at a time, trying again when the connection drops.
 * Used on iPhone, where long downloads can't be handed to the system the way Android's WorkManager does.
 */
class InAppDownloads(private val app: AppServices) : DownloadScheduler {

    // Only touched from the screen's own thread (enqueue and cancel are called from button taps).
    private val jobs = HashMap<String, Job>()
    private val slots = Semaphore(3)

    override fun enqueue(url: String) {
        if (jobs[url]?.isActive == true) return
        jobs[url] = app.scope.launch(Dispatchers.IO) {
            slots.withPermit {
                val offline = app.offline
                val target = offline.savedFile(url)
                var attempt = 0
                while (true) {
                    try {
                        offline.download(url, target) { p -> offline.setProgress(url, if (p < 0) 0f else p) }
                        offline.setProgress(url, null)
                        offline.notifyChanged()
                        break
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        attempt++
                        if (attempt >= 5) {
                            offline.setProgress(url, null)
                            break
                        }
                        delay(attempt * 5_000L)
                    }
                }
            }
        }
    }

    override fun cancel(url: String) {
        jobs.remove(url)?.cancel()
    }

    override fun cancelAll() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
    }

}
