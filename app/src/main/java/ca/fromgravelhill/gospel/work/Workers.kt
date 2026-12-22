package ca.fromgravelhill.gospel.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ca.fromgravelhill.gospel.services
import kotlinx.coroutines.CancellationException

/** Saves one file for offline use. Runs in the background and retries when the connection drops. */
class DownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val url = inputData.getString(KEY_URL) ?: return Result.failure()
        val offline = applicationContext.services.offline
        val target = offline.savedFile(url)
        if (offline.isSaved(url)) {
            offline.setProgress(url, null)
            return Result.success()
        }
        return try {
            offline.download(url, target) { p -> offline.setProgress(url, if (p < 0) 0f else p) }
            offline.setProgress(url, null)
            offline.notifyChanged()
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (runAttemptCount < 5) {
                Result.retry()
            } else {
                offline.setProgress(url, null)
                Result.failure()
            }
        }
    }

    companion object {
        const val KEY_URL = "url"
    }
}

/** The twice-daily check for new content. Light: one small download, only on a connection. */
class NewContentWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        applicationContext.services.alerts.runCheck()
        return Result.success()
    }
}
