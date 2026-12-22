package ca.fromgravelhill.gospel.ios

import ca.fromgravelhill.gospel.audio.AudioEngine
import platform.Foundation.NSData

/**
 * What the shared code asks of the iPhone. The Swift side (iosApp/iosApp/AppBridge.swift)
 * provides it, using Apple's own frameworks: Safari, the share sheet, notifications,
 * background refresh, PDFKit for PDF pages and AVFoundation for audio.
 *
 * Built and maintained by From Gravel Hill Enterprises - https://fromgravelhill.ca/
 */
interface IosBridge {
    /** The version from the app's Info.plist, such as 0.0.1. */
    fun appVersion(): String

    /** Application Support folder (kept, not shown in Files). */
    fun filesDirectory(): String

    /** Caches folder (iOS may clear it when space runs low). */
    fun cacheDirectory(): String

    fun openWeb(url: String)
    fun shareText(title: String, text: String)
    fun shareFile(path: String, title: String, text: String)

    /** Offers the file to other apps. Returns false when it couldn't. */
    fun openInOtherApp(path: String): Boolean

    /** Opens the Mail app with a new message. Returns false when no mail app is set up. */
    fun openMail(to: String, subject: String): Boolean

    fun canNotify(): Boolean
    fun requestNotifications(callback: IosBoolCallback)
    fun postNotification(title: String, text: String)

    /** Turns background refresh for new content alerts on or off. */
    fun setBackgroundChecks(on: Boolean)

    fun setStatusBarLightIcons(light: Boolean)

    /** Opens a PDF and returns a number for it, or -1 when it can't be read. */
    fun pdfOpen(path: String): Int
    fun pdfPageCount(handle: Int): Int

    /** Width divided by height of a page (index starts at 0), after its rotation. */
    fun pdfPageAspect(handle: Int, index: Int): Float

    /** Draws a page width x height pixels on white and returns it as a PNG picture. */
    fun pdfRenderPage(handle: Int, index: Int, width: Int, height: Int): NSData?
    fun pdfClose(handle: Int)

    /** The phone's player (AVPlayer), with lock screen and headphone controls. */
    fun audioEngine(): AudioEngine
}

/** A yes or no answer from the Swift side. */
interface IosBoolCallback {
    fun done(value: Boolean)
}
