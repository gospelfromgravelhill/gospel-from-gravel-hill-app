package ca.fromgravelhill.gospel.ui.components

import ca.fromgravelhill.gospel.data.nowMillis
import kotlin.math.round

// Plain text formatting used across the screens (no screen code here, so it can be tested on its own).

fun formatTime(ms: Long): String {
    if (ms <= 0) return "0:00"
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "$h:${two(m)}:${two(s)}" else "$m:${two(s)}"
}

private fun two(n: Long): String = n.toString().padStart(2, '0')

/** One digit after the point, as in "4.2". */
fun oneDecimal(value: Double): String {
    val tenths = round(value * 10).toLong()
    return "${tenths / 10}.${tenths % 10}"
}

fun formatBytes(bytes: Long): String = when {
    bytes >= 1L shl 30 -> oneDecimal(bytes / (1L shl 30).toDouble()) + " GB"
    bytes >= 1L shl 20 -> oneDecimal(bytes / (1L shl 20).toDouble()) + " MB"
    bytes >= 1L shl 10 -> "${bytes / (1L shl 10)} KB"
    else -> "$bytes bytes"
}

/** "2025-08-09" -> "Aug 9, 2025" */
fun formatDate(iso: String): String {
    val parts = iso.split("-")
    if (parts.size < 3) return iso
    val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    val m = parts[1].toIntOrNull() ?: return iso
    val d = parts[2].take(2).toIntOrNull() ?: return iso
    return "${months.getOrElse(m - 1) { "" }} $d, ${parts[0]}"
}

/** "just now", "5 minutes ago", "3 hours ago", "2 days ago". */
fun relativeTime(millis: Long, now: Long = nowMillis()): String {
    val minutes = (now - millis).coerceAtLeast(0) / 60_000
    return when {
        minutes < 1 -> "just now"
        minutes == 1L -> "1 minute ago"
        minutes < 60 -> "$minutes minutes ago"
        minutes < 120 -> "1 hour ago"
        minutes < 24 * 60 -> "${minutes / 60} hours ago"
        minutes < 48 * 60 -> "yesterday"
        else -> "${minutes / (24 * 60)} days ago"
    }
}
