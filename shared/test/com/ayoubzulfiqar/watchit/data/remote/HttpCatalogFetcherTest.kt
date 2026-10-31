package com.ayoubzulfiqar.watchit.data.remote

import kotlin.test.Test
import kotlin.test.assertEquals

class HttpCatalogFetcherTest {

    @Test
    fun testNormalizeGitHubBlobUrl() {
        val blobUrl = "https://github.com/ayoubzulfiqar/watchit-catalog/blob/main/streaming_sites.json"
        val expected = "https://raw.githubusercontent.com/ayoubzulfiqar/watchit-catalog/main/streaming_sites.json"
        assertEquals(expected, HttpCatalogFetcher.normalizeUrl(blobUrl))
    }

    @Test
    fun testKeepRawGitHubUrl() {
        val rawUrl = "https://raw.githubusercontent.com/ayoubzulfiqar/watchit-catalog/main/sites.json"
        assertEquals(rawUrl, HttpCatalogFetcher.normalizeUrl(rawUrl))
    }

    @Test
    fun testNormalizeGoogleDriveSharingUrl() {
        val driveUrl = "https://drive.google.com/file/d/1A2B3C4D5E6F7G8H9I0J/view?usp=sharing"
        val expected = "https://drive.google.com/uc?export=download&id=1A2B3C4D5E6F7G8H9I0J"
        assertEquals(expected, HttpCatalogFetcher.normalizeUrl(driveUrl))
    }

    @Test
    fun testNormalizeDropboxUrl() {
        val dropboxUrl = "https://www.dropbox.com/s/abcdef12345/catalog.json?dl=0"
        val expected = "https://www.dropbox.com/s/abcdef12345/catalog.json?dl=1"
        assertEquals(expected, HttpCatalogFetcher.normalizeUrl(dropboxUrl))
    }

    @Test
    fun testNormalizePastebinUrl() {
        val pastebinUrl = "https://pastebin.com/k9L0mNpQ"
        val expected = "https://pastebin.com/raw/k9L0mNpQ"
        assertEquals(expected, HttpCatalogFetcher.normalizeUrl(pastebinUrl))
    }

    @Test
    fun testNormalizeGenericUrlWithProtocolMissing() {
        val genericUrl = "myserver.example.com/api/catalog.json"
        val expected = "https://myserver.example.com/api/catalog.json"
        assertEquals(expected, HttpCatalogFetcher.normalizeUrl(genericUrl))
    }
}
