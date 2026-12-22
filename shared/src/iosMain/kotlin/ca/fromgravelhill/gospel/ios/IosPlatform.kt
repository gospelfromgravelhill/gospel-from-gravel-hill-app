package ca.fromgravelhill.gospel.ios

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import ca.fromgravelhill.gospel.AppMessages
import ca.fromgravelhill.gospel.AppServices
import ca.fromgravelhill.gospel.Platform
import ca.fromgravelhill.gospel.audio.AudioPlayer
import ca.fromgravelhill.gospel.audio.QueuePlayer
import ca.fromgravelhill.gospel.data.DownloadScheduler
import ca.fromgravelhill.gospel.data.InAppDownloads
import ca.fromgravelhill.gospel.data.KeyValueStore
import ca.fromgravelhill.gospel.ui.reader.PdfDocument
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import platform.Foundation.NSTimeZone
import platform.Foundation.NSUserDefaults
import platform.Foundation.localTimeZone
import platform.Foundation.secondsFromGMT

/** The iPhone side of the shared app. Most of the work is done in Swift through [IosBridge]. */
class IosPlatform(private val bridge: IosBridge) : Platform {

    override val isAndroid = false

    override fun localDayNumber(): Long {
        val offsetMillis = NSTimeZone.localTimeZone.secondsFromGMT.toLong() * 1000L
        return (ca.fromgravelhill.gospel.data.nowMillis() + offsetMillis) / 86_400_000L
    }
    override val versionName: String = bridge.appVersion()
    override val userAgent = "GospelFromGravelHill-iOS/${bridge.appVersion()}"
    override val filesDir: String = bridge.filesDirectory()
    override val cacheDir: String = bridge.cacheDirectory()

    override fun store(name: String): KeyValueStore = UserDefaultsStore(name)

    override val supportsDynamicColor = false

    @Composable
    override fun dynamicColorScheme(dark: Boolean): ColorScheme? = null

    override fun openWeb(url: String) {
        if (url.isNotBlank()) bridge.openWeb(url)
    }

    override fun shareLink(title: String, url: String) = bridge.shareText(title, "$title\n$url")

    override fun shareFile(path: String, mimeType: String, title: String, text: String) =
        bridge.shareFile(path, title, text)

    override fun openInOtherApp(path: String, mimeType: String, fallbackUrl: String) {
        if (!bridge.openInOtherApp(path)) openWeb(fallbackUrl)
    }

    override fun sendEmail(to: String, subject: String) {
        if (!bridge.openMail(to, subject)) showMessage("No email app is set up. You can write to $to")
    }

    override fun showMessage(text: String) {
        AppMessages.messages.tryEmit(text)
    }

    override fun openPdf(path: String): PdfDocument? = IosPdfDocument.open(bridge, path)

    override fun createDownloadScheduler(app: AppServices): DownloadScheduler = InAppDownloads(app)

    override fun createPlayer(app: AppServices): AudioPlayer = QueuePlayer(app, bridge.audioEngine())

    override fun setContentChecks(on: Boolean) = bridge.setBackgroundChecks(on)

    override fun canNotify(): Boolean = bridge.canNotify()

    override fun postNotification(title: String, text: String) = bridge.postNotification(title, text)

    @Composable
    override fun rememberNotificationPermission(onResult: (Boolean) -> Unit): () -> Unit = {
        bridge.requestNotifications(object : IosBoolCallback {
            override fun done(value: Boolean) {
                // The answer comes back on another thread; the screens expect the main thread.
                CoroutineScope(Dispatchers.Main).launch { onResult(value) }
            }
        })
    }

    override fun setStatusBarLightIcons(light: Boolean) = bridge.setStatusBarLightIcons(light)
}

/** Small settings in UserDefaults, kept apart by name ("catalog.lastCheck" and so on). */
private class UserDefaultsStore(private val name: String) : KeyValueStore {
    private val defaults = NSUserDefaults.standardUserDefaults
    private fun k(key: String) = "$name.$key"

    override fun getLong(key: String, default: Long): Long =
        if (defaults.objectForKey(k(key)) == null) default else defaults.integerForKey(k(key))

    override fun putLong(key: String, value: Long) = defaults.setInteger(value, forKey = k(key))

    override fun getBoolean(key: String, default: Boolean): Boolean =
        if (defaults.objectForKey(k(key)) == null) default else defaults.boolForKey(k(key))

    override fun putBoolean(key: String, value: Boolean) = defaults.setBool(value, forKey = k(key))

    override fun getStringSet(key: String): Set<String>? =
        defaults.stringArrayForKey(k(key))?.mapNotNull { it as? String }?.toSet()

    override fun putStringSet(key: String, value: Set<String>) = defaults.setObject(value.toList(), forKey = k(key))
}
