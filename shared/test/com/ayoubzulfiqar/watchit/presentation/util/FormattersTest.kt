package com.ayoubzulfiqar.watchit.presentation.util

import kotlin.test.Test
import kotlin.test.assertEquals

class FormattersTest {

    @Test
    fun bytesAndSpeed() {
        assertEquals("0 B", Formatters.bytes(0))
        assertEquals("512 B", Formatters.bytes(512))
        assertEquals("1 KB", Formatters.bytes(1024))
        assertEquals("408 KB", Formatters.bytes(408L * 1024 + 300))
        assertEquals("1.5 MB", Formatters.bytes((1.5 * 1024 * 1024).toLong()))
        assertEquals("2.3 GB", Formatters.bytes((2.3 * 1024 * 1024 * 1024).toLong()))
        assertEquals("0 KB/s", Formatters.speed(0))
        assertEquals("1.2 MB/s", Formatters.speed((1.2 * 1024 * 1024).toLong()))
    }

    @Test
    fun eta() {
        assertEquals("", Formatters.eta(-1))
        assertEquals("45s", Formatters.eta(45))
        assertEquals("4m 05s", Formatters.eta(245))
        assertEquals("1h 02m", Formatters.eta(3720))
    }

    @Test
    fun relativeTimeAndBuckets() {
        val now = 1_700_000_000_000L
        assertEquals("Just now", Formatters.relativeTime(now - 30_000, now))
        assertEquals("5m ago", Formatters.relativeTime(now - 5 * 60_000, now))
        assertEquals("3h ago", Formatters.relativeTime(now - 3 * 3_600_000, now))
        assertEquals("2d ago", Formatters.relativeTime(now - 2 * 86_400_000, now))
        assertEquals("Never", Formatters.relativeTime(0, now))
        assertEquals("Last 24 hours", Formatters.ageBucket(now - 3_600_000, now))
        assertEquals("This week", Formatters.ageBucket(now - 3 * 86_400_000, now))
        assertEquals("Older", Formatters.ageBucket(now - 90L * 86_400_000, now))
    }

    @Test
    fun safeFileNameAndShortUrl() {
        assertEquals("My Video_ Episode 1", Formatters.safeFileName("  My Video: Episode 1  "))
        assertEquals("download", Formatters.safeFileName("???"))
        assertEquals("example.com/watch/ep1", Formatters.shortUrl("https://www.example.com/watch/ep1"))
    }
}
