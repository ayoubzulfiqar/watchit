package com.ayoubzulfiqar.watchit.domain.shield

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HostBlocklistTest {

    @Test
    fun parsesHostsAdblockAndPlainFormats() {
        val text = """
            # hosts file section
            127.0.0.1 localhost
            0.0.0.0 ads.example.com   # inline comment
            0.0.0.0 tracker.example.net
            ::1 localhost
            ! AdBlock section
            ||popunder.example.org^
            ||cdn.ads.example.org^${'$'}third-party
            @@||allowed.example.org^
            ||path.example.org/banner.js
            example.org##.ad-banner
            /ads/*
            plain-domain.example.io
            www.Prefixed.Example.IO
            192.168.1.1
            notadomain
        """.trimIndent()
        val domains = HostBlocklist.parseDomains(text)
        assertEquals(
            setOf("ads.example.com", "tracker.example.net", "popunder.example.org", "cdn.ads.example.org", "plain-domain.example.io", "prefixed.example.io"),
            domains
        )
    }

    @Test
    fun matchesHostAndParentDomainsButNeverTld() {
        val list = HostBlocklist.fromDomains(listOf("example.com", "ads.other.net"))
        assertEquals(2, list.size)
        assertTrue(list.matches("example.com"))
        assertTrue(list.matches("www.example.com"))
        assertTrue(list.matches("a.b.c.example.com"))
        assertTrue(list.matches("cdn.ads.other.net"))
        assertFalse(list.matches("other.net"))
        assertFalse(list.matches("com"))
        assertFalse(list.matches("notexample.com"))
        assertFalse(list.matches(""))
        assertFalse(HostBlocklist.EMPTY.matches("example.com"))
    }

    @Test
    fun deduplicatesAndNormalizes() {
        val list = HostBlocklist.fromDomains(listOf("Example.com", "example.com.", "www.example.com", "bad host", "10.0.0.1"))
        assertEquals(1, list.size)
        assertTrue(list.containsExact("example.com"))
        assertNull(HostBlocklist.normalizeHost("localhost"))
        assertNull(HostBlocklist.normalizeHost("1.2.3.4"))
        assertEquals("sub.example.com", HostBlocklist.normalizeHost("  WWW.Sub.Example.com. "))
    }

    @Test
    fun hashIsStableAcrossCalls() {
        assertEquals(HostBlocklist.fnv1a64("example.com"), HostBlocklist.fnv1a64("example.com"))
        assertTrue(HostBlocklist.fnv1a64("example.com") != HostBlocklist.fnv1a64("example.org"))
    }

    @Test
    fun scalesToLargeLists() {
        val domains = (1..60_000).map { "host$it.example$it.com" }
        val list = HostBlocklist.fromDomains(domains)
        assertEquals(60_000, list.size)
        assertTrue(list.matches("cdn.host123.example123.com"))
        assertFalse(list.matches("host123.example124.com"))
    }
}
