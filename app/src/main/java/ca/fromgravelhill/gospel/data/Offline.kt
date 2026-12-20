package ca.fromgravelhill.gospel.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

/**
 * Files kept on the phone. Saved items live in files/offline (kept until removed);
 * PDFs opened without saving go to cache/reading (Android may clear them).
 */
object Offline {

    private val _progress = MutableStateFlow<Map<String, Float>>(emptyMap())
    /** Download progress (0..1) for files being saved, by web address. */
    val progress: StateFlow<Map<String, Float>> = _progress.asStateFlow()

    private val _changes = MutableStateFlow(0)
    /** Goes up whenever a saved file is added or removed. */
    val changes: StateFlow<Int> = _changes.asStateFlow()

    fun hash(url: String): String {
        val bytes = MessageDigest.getInstance("SHA-1").digest(url.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun extension(url: String): String {
        val name = url.substringBefore('?').substringAfterLast('/')
        val ext = name.substringAfterLast('.', "").lowercase()
        return if (ext.length in 2..4) ext else "bin"
    }

    fun offlineDir(context: Context) = File(context.filesDir, "offline").apply { mkdirs() }
    fun readingDir(context: Context) = File(context.cacheDir, "reading").apply { mkdirs() }

    fun savedFile(context: Context, url: String): File = File(offlineDir(context), hash(url) + "." + extension(url))
    fun cachedFile(context: Context, url: String): File = File(readingDir(context), hash(url) + "." + extension(url))

    fun isSaved(context: Context, url: String) = savedFile(context, url).exists()

    /** The best local copy of a file, if there is one. */
    fun localCopy(context: Context, url: String): File? {
        val saved = savedFile(context, url)
        if (saved.exists()) return saved
        val cached = cachedFile(context, url)
        return if (cached.exists()) cached else null
    }

    fun save(context: Context, url: String) {
        if (isSaved(context, url)) return
        _progress.update { it + (url to 0f) }
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf(DownloadWorker.KEY_URL to url))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .addTag(TAG)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(workName(url), ExistingWorkPolicy.KEEP, request)
    }

    fun remove(context: Context, url: String) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(url))
        _progress.update { it - url }
        savedFile(context, url).delete()
        File(offlineDir(context), savedFile(context, url).name + ".part").delete()
        _changes.update { it + 1 }
    }

    fun removeAll(context: Context) {
        WorkManager.getInstance(context).cancelAllWorkByTag(TAG)
        _progress.value = emptyMap()
        offlineDir(context).listFiles()?.forEach { it.delete() }
        _changes.update { it + 1 }
    }

    fun clearReadingCache(context: Context) {
        readingDir(context).listFiles()?.forEach { it.delete() }
    }

    fun offlineBytes(context: Context): Long = offlineDir(context).listFiles()?.sumOf { it.length() } ?: 0L
    fun cacheBytes(context: Context): Long = readingDir(context).listFiles()?.sumOf { it.length() } ?: 0L

    internal fun setProgress(url: String, value: Float?) {
        _progress.update { if (value == null) it - url else it + (url to value) }
    }

    internal fun notifyChanged() = _changes.update { it + 1 }

    private fun workName(url: String) = "save-" + hash(url)

    /**
     * Downloads [url] into [target], continuing a half-finished download when it can.
     * [onProgress] gets 0..1, or -1 when the size is not known.
     */
    suspend fun download(url: String, target: File, onProgress: (Float) -> Unit = {}): Unit = withContext(Dispatchers.IO) {
        val part = File(target.parentFile, target.name + ".part")
        var existing = if (part.exists()) part.length() else 0L
        val builder = Request.Builder().url(url)
        if (existing > 0) builder.header("Range", "bytes=$existing-")
        Http.client.newCall(builder.build()).execute().use { response ->
            if (response.code == 416) {
                // The part file is already complete.
                part.renameTo(target)
                return@withContext
            }
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty response")
            val append = response.code == 206 && existing > 0
            if (!append) existing = 0L
            val total = body.contentLength().let { if (it > 0) it + existing else -1L }
            FileOutputStream(part, append).use { out ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var done = existing
                    var lastReport = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        done += n
                        val now = System.currentTimeMillis()
                        if (now - lastReport > 250) {
                            lastReport = now
                            onProgress(if (total > 0) done.toFloat() / total else -1f)
                        }
                    }
                }
            }
            if (total > 0 && part.length() < total) throw IOException("Download was cut short")
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) throw IOException("Could not save the file")
            onProgress(1f)
        }
    }

    const val TAG = "offline"
}

/** Saves one file for offline use. Runs in the background and retries when the connection drops. */
class DownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val url = inputData.getString(KEY_URL) ?: return Result.failure()
        val target = Offline.savedFile(applicationContext, url)
        if (target.exists()) {
            Offline.setProgress(url, null)
            return Result.success()
        }
        return try {
            Offline.download(url, target) { p -> Offline.setProgress(url, if (p < 0) 0f else p) }
            Offline.setProgress(url, null)
            Offline.notifyChanged()
            Result.success()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            if (runAttemptCount < 5) {
                Result.retry()
            } else {
                Offline.setProgress(url, null)
                Result.failure()
            }
        }
    }

    companion object {
        const val KEY_URL = "url"
    }
}
