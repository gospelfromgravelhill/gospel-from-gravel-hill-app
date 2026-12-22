package ca.fromgravelhill.gospel.data

import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/** Small settings that are read straight away. Android keeps them in SharedPreferences, iPhone in UserDefaults. */
interface KeyValueStore {
    fun getLong(key: String, default: Long): Long
    fun putLong(key: String, value: Long)
    fun getBoolean(key: String, default: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun getStringSet(key: String): Set<String>?
    fun putStringSet(key: String, value: Set<String>)
}

/** Saving files for offline use. Android hands this to WorkManager; iPhone downloads while the app is open. */
interface DownloadScheduler {
    fun enqueue(url: String)
    fun cancel(url: String)
    fun cancelAll()
}

@OptIn(ExperimentalTime::class)
fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()
