package ca.fromgravelhill.gospel

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import ca.fromgravelhill.gospel.audio.AudioPlayer
import ca.fromgravelhill.gospel.audio.PlayerConnection
import ca.fromgravelhill.gospel.data.DownloadScheduler
import ca.fromgravelhill.gospel.data.KeyValueStore
import ca.fromgravelhill.gospel.data.Offline
import ca.fromgravelhill.gospel.ui.reader.PdfDocument
import ca.fromgravelhill.gospel.work.DownloadWorker
import ca.fromgravelhill.gospel.work.NewContentWorker
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * The Android side of the shared app: sharing, the browser, notices, background work and PDFs.
 * Built and maintained by From Gravel Hill Enterprises - https://fromgravelhill.ca/
 */
class AndroidPlatform(private val context: Context) : Platform {

    override val isAndroid = true

    override fun localDayNumber(): Long = java.time.LocalDate.now().toEpochDay()
    override val versionName: String = BuildConfig.VERSION_NAME
    override val userAgent = "GospelFromGravelHill-Android/${BuildConfig.VERSION_NAME}"
    override val filesDir: String = context.filesDir.absolutePath
    override val cacheDir: String = context.cacheDir.absolutePath

    override fun store(name: String): KeyValueStore = SharedPrefsStore(context, name)

    override val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    @Composable
    override fun dynamicColorScheme(dark: Boolean): ColorScheme? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val ctx = LocalContext.current
        return if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    }

    override fun openWeb(url: String) {
        if (url.isBlank()) return
        try {
            val tab = CustomTabsIntent.Builder().setShowTitle(true).build()
            tab.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            tab.launchUrl(context, Uri.parse(url))
        } catch (e: Exception) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e2: ActivityNotFoundException) {
                showMessage("No web browser found")
            }
        }
    }

    override fun shareLink(title: String, url: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, "$title\n$url")
        }
        context.startActivity(Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun shareFile(path: String, mimeType: String, title: String, text: String) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", File(path))
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
            clipData = ClipData.newRawUri(title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "Send \"$title\"")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(chooser)
    }

    override fun openInOtherApp(path: String, mimeType: String, fallbackUrl: String) {
        try {
            val uri = FileProvider.getUriForFile(context, context.packageName + ".files", File(path))
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, mimeType)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(Intent.createChooser(intent, "Open with").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            openWeb(fallbackUrl)
        } catch (e: IllegalArgumentException) {
            showMessage("This file can't be shared")
        }
    }

    override fun sendEmail(to: String, subject: String) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(to))
            putExtra(Intent.EXTRA_SUBJECT, subject)
        }
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            showMessage("No email app found. You can write to $to")
        }
    }

    override fun showMessage(text: String) {
        ContextCompat.getMainExecutor(context).execute {
            Toast.makeText(context, text, if (text.length > 40) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
        }
    }

    override fun openPdf(path: String): PdfDocument? = File(path).let { AndroidPdfDocument.open(it) ?: AndroidPicture.open(it) }

    override fun createDownloadScheduler(app: AppServices): DownloadScheduler = WorkManagerDownloads(context)

    override fun createPlayer(app: AppServices): AudioPlayer = PlayerConnection(context, app)

    override fun setContentChecks(on: Boolean) {
        val work = WorkManager.getInstance(context)
        if (on) {
            ensureChannel()
            val request = PeriodicWorkRequestBuilder<NewContentWorker>(12, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            work.enqueueUniquePeriodicWork(CHECK_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
        } else {
            work.cancelUniqueWork(CHECK_WORK)
        }
    }

    override fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    override fun postNotification(title: String, text: String) {
        if (!canNotify()) return
        ensureChannel()
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    @Composable
    override fun rememberNotificationPermission(onResult: (Boolean) -> Unit): () -> Unit {
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> onResult(granted) }
        return {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                onResult(true)
            }
        }
    }

    // The activity sets the status bar itself (MainActivity).
    override fun setStatusBarLightIcons(light: Boolean) = Unit

    private fun ensureChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "New content", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "A notice when new tracts, articles, books, charts or messages are added"
        }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "new_content"
        private const val NOTIFICATION_ID = 1001
        private const val CHECK_WORK = "new-content-check"
    }
}

/** Small settings in SharedPreferences, under the same names the Android app has always used. */
private class SharedPrefsStore(context: Context, name: String) : KeyValueStore {
    private val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)
    override fun getLong(key: String, default: Long) = prefs.getLong(key, default)
    override fun putLong(key: String, value: Long) = prefs.edit().putLong(key, value).apply()
    override fun getBoolean(key: String, default: Boolean) = prefs.getBoolean(key, default)
    override fun putBoolean(key: String, value: Boolean) = prefs.edit().putBoolean(key, value).apply()
    override fun getStringSet(key: String): Set<String>? = prefs.getStringSet(key, null)?.toSet()
    override fun putStringSet(key: String, value: Set<String>) = prefs.edit().putStringSet(key, value).apply()
}

/** Saves files with WorkManager, so downloads carry on after the app is closed. */
private class WorkManagerDownloads(private val context: Context) : DownloadScheduler {
    private val work get() = WorkManager.getInstance(context)

    override fun enqueue(url: String) {
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf(DownloadWorker.KEY_URL to url))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .addTag(TAG)
            .build()
        work.enqueueUniqueWork(workName(url), ExistingWorkPolicy.KEEP, request)
    }

    override fun cancel(url: String) {
        work.cancelUniqueWork(workName(url))
    }

    override fun cancelAll() {
        work.cancelAllWorkByTag(TAG)
    }

    private fun workName(url: String) = "save-" + Offline.hash(url)

    companion object {
        const val TAG = "offline"
    }
}
