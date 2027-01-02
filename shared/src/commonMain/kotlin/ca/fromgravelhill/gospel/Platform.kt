package ca.fromgravelhill.gospel

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import ca.fromgravelhill.gospel.audio.AudioPlayer
import ca.fromgravelhill.gospel.data.DownloadScheduler
import ca.fromgravelhill.gospel.data.KeyValueStore
import ca.fromgravelhill.gospel.ui.reader.PdfDocument

/**
 * Everything the shared app needs from the phone it runs on.
 * The Android app (app/) and the iPhone app (shared/src/iosMain + iosApp/) each provide one.
 *
 * Built and maintained by From Gravel Hill Enterprises - https://fromgravelhill.ca/
 */
interface Platform {
    /** True on Android, false on iPhone. Used where the two need different wording or features. */
    val isAndroid: Boolean

    /** Today's date on the phone, as a day count, so the tract of the day changes at local midnight. */
    fun localDayNumber(): Long = ca.fromgravelhill.gospel.data.nowMillis() / 86_400_000L

    /** The app version shown in About, such as 0.0.1. */
    val versionName: String

    /** Sent with every web request, such as "GospelFromGravelHill-iOS/0.0.1". */
    val userAgent: String

    /** A folder kept until the app is removed (saved items, settings, the latest content list). */
    val filesDir: String

    /** A folder the phone may clear when space runs low (PDFs opened without saving). */
    val cacheDir: String

    /** Small settings that are read straight away (alerts, last content check). */
    fun store(name: String): KeyValueStore

    /** Android 12 and later can take colours from the wallpaper. */
    val supportsDynamicColor: Boolean

    @Composable
    fun dynamicColorScheme(dark: Boolean): ColorScheme?

    fun openWeb(url: String)
    fun shareLink(title: String, url: String)

    /** Opens the share sheet for a file already on the phone. */
    fun shareFile(path: String, mimeType: String, title: String, text: String)

    /** Offers the file to other apps (for a PDF: Books, Files, Acrobat and so on). */
    fun openInOtherApp(path: String, mimeType: String, fallbackUrl: String)

    fun sendEmail(to: String, subject: String)

    /** A short message at the bottom of the screen. */
    fun showMessage(text: String)

    /** Opens a PDF, or a picture as a single page. */
    fun openPdf(path: String): PdfDocument?

    /** Downloads that keep going in the background where the phone allows it. */
    fun createDownloadScheduler(app: AppServices): DownloadScheduler

    /** The background player with lock screen and headphone controls. */
    fun createPlayer(app: AppServices): AudioPlayer

    /** Starts or stops the twice-daily check for new content. */
    fun setContentChecks(on: Boolean)

    fun canNotify(): Boolean
    fun postNotification(title: String, text: String)

    /** Returns a function that asks for permission to show notices, then reports the answer. */
    @Composable
    fun rememberNotificationPermission(onResult: (Boolean) -> Unit): () -> Unit

    /** Light status bar icons while a dark photo is behind them (handled by the Android activity itself). */
    fun setStatusBarLightIcons(light: Boolean)
}
