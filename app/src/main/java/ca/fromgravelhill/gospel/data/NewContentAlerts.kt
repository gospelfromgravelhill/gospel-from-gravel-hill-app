package ca.fromgravelhill.gospel.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ca.fromgravelhill.gospel.MainActivity
import ca.fromgravelhill.gospel.R
import ca.fromgravelhill.gospel.gospelApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.TimeUnit

/**
 * Optional notices when new tracts, articles, books, charts or messages are added to the website.
 * Off until the person turns it on. Checks twice a day, only when there is an internet connection.
 */
object NewContentAlerts {

    private const val PREFS = "new_content_alerts"
    private const val KEY_ON = "on"
    private const val KEY_ASKED = "asked"
    private const val KEY_KNOWN = "known_ids"
    private const val WORK_NAME = "new-content-check"
    const val CHANNEL_ID = "new_content"
    private const val NOTIFICATION_ID = 1001

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _asked = MutableStateFlow(true)
    /** False until the person has answered the "get alerts?" question on Home. */
    val asked: StateFlow<Boolean> = _asked.asStateFlow()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(context: Context) {
        val p = prefs(context)
        _enabled.value = p.getBoolean(KEY_ON, false)
        _asked.value = p.getBoolean(KEY_ASKED, false)
        val channel = NotificationChannel(CHANNEL_ID, "New content", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "A notice when new tracts, articles, books, charts or messages are added"
        }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        if (_enabled.value) schedule(context)
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Turns alerts on or off. Everything already in the app counts as seen, so only later additions are announced. */
    fun setEnabled(context: Context, on: Boolean, catalog: Catalog?) {
        prefs(context).edit()
            .putBoolean(KEY_ON, on)
            .putBoolean(KEY_ASKED, true)
            .apply()
        _enabled.value = on
        _asked.value = true
        if (on) {
            catalog?.let { markSeen(context, it) }
            schedule(context)
        } else {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }

    fun dismissQuestion(context: Context) {
        prefs(context).edit().putBoolean(KEY_ASKED, true).apply()
        _asked.value = true
    }

    /** Called when the app itself shows the newest content, so it isn't announced again later. */
    fun markSeen(context: Context, catalog: Catalog) {
        prefs(context).edit().putStringSet(KEY_KNOWN, ids(catalog)).apply()
    }

    private fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<NewContentWorker>(12, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    private fun ids(catalog: Catalog): Set<String> = buildSet {
        catalog.tracts.forEach { add("t|" + it.id) }
        catalog.articles.forEach { add("a|" + it.id) }
        catalog.books.forEach { add("b|" + it.id) }
        catalog.charts.forEach { add("c|" + it.id) }
        catalog.audioSessions.forEach { add("s|" + it.id) }
    }

    /** Compares the content list with what was seen before and posts one notice for anything new. */
    internal fun check(context: Context, catalog: Catalog) {
        if (!_enabled.value && !prefs(context).getBoolean(KEY_ON, false)) return
        val known = prefs(context).getStringSet(KEY_KNOWN, null)
        if (known == null) {
            markSeen(context, catalog)
            return
        }
        val newTracts = catalog.tracts.filter { "t|${it.id}" !in known }
        val newArticles = catalog.articles.filter { "a|${it.id}" !in known }
        val newBooks = catalog.books.filter { "b|${it.id}" !in known }
        val newCharts = catalog.charts.filter { "c|${it.id}" !in known }
        val newAudio = catalog.audioSessions.filter { "s|${it.id}" !in known }
        markSeen(context, catalog)

        val parts = listOfNotNull(
            count(newTracts.size, "tract", "tracts"),
            count(newArticles.size, "article", "articles"),
            count(newBooks.size, "book", "books"),
            count(newCharts.size, "chart", "charts"),
            count(newAudio.size, "audio series", "audio series"),
        )
        if (parts.isEmpty()) return
        val titles = (newTracts.map { it.title } + newArticles.map { it.title } + newBooks.map { it.title } + newCharts.map { it.title } +
            newAudio.map { it.displayTitle }).take(3)
        val summary = joinWords(parts) + " added"
        post(context, summary, titles.joinToString(" · "))
    }

    private fun count(n: Int, one: String, many: String) = when (n) {
        0 -> null
        1 -> "1 new $one"
        else -> "$n new $many"
    }

    private fun joinWords(parts: List<String>) = when (parts.size) {
        1 -> parts[0]
        else -> parts.dropLast(1).joinToString(", ") + " and " + parts.last()
    }

    @SuppressLint("MissingPermission")
    private fun post(context: Context, title: String, text: String) {
        if (!canNotify(context)) return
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
}

/** The twice-daily check for new content. Light: one small download, only on a connection. */
class NewContentWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext.gospelApp
        app.catalog.load()
        app.catalog.refresh(force = true)
        val catalog = app.catalog.catalog.value ?: return Result.success()
        NewContentAlerts.check(applicationContext, catalog)
        return Result.success()
    }
}
