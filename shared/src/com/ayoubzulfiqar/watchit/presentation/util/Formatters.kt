package com.ayoubzulfiqar.watchit.presentation.util

import com.ayoubzulfiqar.watchit.data.local.PlatformStorage

/** Locale-independent human formatting helpers shared by all screens and the Android service. */
object Formatters {

    private fun oneDecimal(value: Double): String {
        val scaled = (value * 10.0 + 0.5).toLong()
        val whole = scaled / 10
        val frac = scaled % 10
        return "$whole.$frac"
    }

    fun bytes(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> "${oneDecimal(gb)} GB"
            mb >= 1.0 -> "${oneDecimal(mb)} MB"
            kb >= 1.0 -> "${(kb + 0.5).toLong()} KB"
            else -> "$bytes B"
        }
    }

    fun speed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0) return "0 KB/s"
        val kb = bytesPerSec / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> "${oneDecimal(mb)} MB/s"
            else -> "${kb.toLong()} KB/s"
        }
    }

    /** "1h 05m", "4m 20s", "35s". Returns an empty string for unknown values. */
    fun eta(seconds: Long): String {
        if (seconds < 0) return ""
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return when {
            h > 0 -> "${h}h ${m.toString().padStart(2, '0')}m"
            m > 0 -> "${m}m ${s.toString().padStart(2, '0')}s"
            else -> "${s}s"
        }
    }

    /** "Just now", "5m ago", "3h ago", "2d ago", "3w ago". */
    fun relativeTime(timestampMillis: Long, nowMillis: Long = PlatformStorage.currentTimeMillis()): String {
        if (timestampMillis <= 0L) return "Never"
        val diff = kotlin.math.max(0L, nowMillis - timestampMillis)
        val seconds = diff / 1000
        val minutes = seconds / 60
        val hours = minutes / 60
        val days = hours / 24
        return when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            hours < 24 -> "${hours}h ago"
            days < 7 -> "${days}d ago"
            days < 30 -> "${days / 7}w ago"
            else -> "${days / 30}mo ago"
        }
    }

    /** Coarse age bucket used for history grouping without needing time-zone APIs. */
    fun ageBucket(timestampMillis: Long, nowMillis: Long = PlatformStorage.currentTimeMillis()): String {
        val diff = kotlin.math.max(0L, nowMillis - timestampMillis)
        val hours = diff / 3_600_000L
        return when {
            hours < 24 -> "Last 24 hours"
            hours < 24 * 7 -> "This week"
            hours < 24 * 30 -> "This month"
            else -> "Older"
        }
    }

    /** Shortens a URL for display: strips scheme and `www.` and truncates the tail. */
    fun shortUrl(url: String, maxLength: Int = 60): String {
        var s = url.trim()
        val idx = s.indexOf("://")
        if (idx != -1) s = s.substring(idx + 3)
        s = s.removePrefix("www.")
        return if (s.length > maxLength) s.take(maxLength - 1) + "…" else s
    }

    /** Builds a safe, bounded file name (no path separators / reserved chars). */
    fun safeFileName(raw: String, maxLength: Int = 80): String {
        val cleaned = raw.trim()
            .replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim('.', ' ', '_')
        val bounded = if (cleaned.length > maxLength) cleaned.take(maxLength) else cleaned
        return bounded.ifBlank { "download" }
    }
}
