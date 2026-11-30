package com.ayoubzulfiqar.watchit.domain.download.hls

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HlsPlaylistParserTest {

    private val master = """
        #EXTM3U
        #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360,CODECS="avc1.4d401e,mp4a.40.2"
        360p/index.m3u8
        #EXT-X-STREAM-INF:BANDWIDTH=2500000,RESOLUTION=1280x720,CODECS="avc1.4d401f,mp4a.40.2"
        https://cdn.example.com/v/720p/index.m3u8
        #EXT-X-STREAM-INF:BANDWIDTH=1400000,RESOLUTION=854x480
        /abs/480p/index.m3u8
    """.trimIndent()

    private val media = """
        #EXTM3U
        #EXT-X-VERSION:3
        #EXT-X-TARGETDURATION:6
        #EXT-X-MEDIA-SEQUENCE:10
        #EXT-X-KEY:METHOD=AES-128,URI="keys/k1.key",IV=0x0000000000000000000000000000000A
        #EXTINF:5.96,
        seg10.ts
        #EXTINF:6.0,
        seg11.ts
        #EXT-X-KEY:METHOD=NONE
        #EXTINF:4.5,
        ../other/seg12.ts
        #EXT-X-ENDLIST
    """.trimIndent()

    @Test
    fun detectsPlaylistTypes() {
        assertTrue(HlsPlaylistParser.isPlaylist(master))
        assertTrue(HlsPlaylistParser.isMasterPlaylist(master))
        assertFalse(HlsPlaylistParser.isMasterPlaylist(media))
        assertFalse(HlsPlaylistParser.isPlaylist("<html>not a playlist</html>"))
    }

    @Test
    fun parsesMasterAndPicksHighestBandwidth() {
        val variants = HlsPlaylistParser.parseMaster(master, "https://host.example.com/stream/master.m3u8")
        assertEquals(3, variants.size)
        assertEquals("https://host.example.com/stream/360p/index.m3u8", variants[0].url)
        assertEquals("https://cdn.example.com/v/720p/index.m3u8", variants[1].url)
        assertEquals("https://host.example.com/abs/480p/index.m3u8", variants[2].url)
        assertEquals("avc1.4d401e,mp4a.40.2", variants[0].codecs)
        assertEquals(360, variants[0].height)

        val best = HlsPlaylistParser.pickBestVariant(variants)
        assertNotNull(best)
        assertEquals(2500000L, best.bandwidth)
        assertEquals(720, best.height)
    }

    @Test
    fun parsesMediaPlaylistWithKeysSequencesAndRelativeUrls() {
        val playlist = HlsPlaylistParser.parseMedia(media, "https://cdn.example.com/v/720p/index.m3u8")
        assertEquals(3, playlist.segments.size)
        assertFalse(playlist.isLive)
        assertEquals(6.0, playlist.targetDurationSec)
        assertEquals(10L, playlist.mediaSequence)
        assertFalse(playlist.isFragmentedMp4)
        assertFalse(playlist.hasUnsupportedEncryption)

        val first = playlist.segments[0]
        assertEquals("https://cdn.example.com/v/720p/seg10.ts", first.url)
        assertEquals(10L, first.sequence)
        assertEquals(5.96, first.durationSec)
        assertNotNull(first.key)
        assertTrue(first.key.isAes128)
        assertEquals("https://cdn.example.com/v/720p/keys/k1.key", first.key.uri)
        assertEquals("0x0000000000000000000000000000000A", first.key.iv)

        assertEquals(11L, playlist.segments[1].sequence)
        assertNotNull(playlist.segments[1].key)

        val third = playlist.segments[2]
        assertEquals("https://cdn.example.com/v/other/seg12.ts", third.url)
        assertNull(third.key)
        assertEquals(16.46, playlist.totalDurationSec, 0.001)
    }

    @Test
    fun liveAndFragmentedDetection() {
        val live = "#EXTM3U\n#EXT-X-TARGETDURATION:4\n#EXTINF:4,\na.ts\n#EXTINF:4,\nb.ts\n"
        assertTrue(HlsPlaylistParser.parseMedia(live, "https://x.com/p.m3u8").isLive)

        val fmp4 = "#EXTM3U\n#EXT-X-MAP:URI=\"init.mp4\"\n#EXTINF:4,\nseg1.m4s\n#EXT-X-ENDLIST\n"
        val parsed = HlsPlaylistParser.parseMedia(fmp4, "https://x.com/a/p.m3u8")
        assertTrue(parsed.isFragmentedMp4)
        assertEquals("https://x.com/a/init.mp4", parsed.initSegmentUrl)

        val sampleAes = "#EXTM3U\n#EXT-X-KEY:METHOD=SAMPLE-AES,URI=\"skd://x\"\n#EXTINF:4,\ns.ts\n#EXT-X-ENDLIST\n"
        assertTrue(HlsPlaylistParser.parseMedia(sampleAes, "https://x.com/p.m3u8").hasUnsupportedEncryption)
    }

    @Test
    fun parsesByteRanges() {
        val text = "#EXTM3U\n#EXTINF:4,\n#EXT-X-BYTERANGE:1000@0\nall.ts\n#EXTINF:4,\n#EXT-X-BYTERANGE:1000\nall.ts\n#EXT-X-ENDLIST\n"
        val parsed = HlsPlaylistParser.parseMedia(text, "https://x.com/p.m3u8")
        assertEquals(1000L, parsed.segments[0].byteRangeLength)
        assertEquals(0L, parsed.segments[0].byteRangeOffset)
        assertEquals(1000L, parsed.segments[1].byteRangeLength)
        assertEquals(1000L, parsed.segments[1].byteRangeOffset)
    }

    @Test
    fun implicitByteRangesFollowPreviousRangeAndResetOnDiscontinuity() {
        val text = "#EXTM3U\n" +
            "#EXT-X-BYTERANGE:100@0\n#EXTINF:4,\na.ts\n" +
            "#EXT-X-BYTERANGE:200\n#EXTINF:4,\nb.ts\n" +
            "#EXT-X-BYTERANGE:50\n#EXTINF:4,\nc.ts\n" +
            "#EXT-X-DISCONTINUITY\n" +
            "#EXT-X-BYTERANGE:300\n#EXTINF:4,\nd.ts\n" +
            "#EXT-X-BYTERANGE:400@1000\n#EXTINF:4,\ne.ts\n" +
            "#EXT-X-BYTERANGE:75\n#EXTINF:4,\nf.ts\n" +
            "#EXT-X-ENDLIST\n"
        val parsed = HlsPlaylistParser.parseMedia(text, "https://x.com/p.m3u8")
        assertEquals(listOf(100L, 200L, 50L, 300L, 400L, 75L), parsed.segments.map { it.byteRangeLength })
        assertEquals(listOf(0L, 100L, 300L, 0L, 1000L, 1400L), parsed.segments.map { it.byteRangeOffset })
    }

    @Test
    fun capturesInitSegmentByteRange() {
        val withAttribute = "#EXTM3U\n#EXT-X-MAP:URI=\"init.mp4\",BYTERANGE=\"728@16\"\n#EXTINF:4,\nseg1.m4s\n#EXT-X-ENDLIST\n"
        val parsedAttribute = HlsPlaylistParser.parseMedia(withAttribute, "https://x.com/a/p.m3u8")
        assertEquals(728L, parsedAttribute.initSegmentByteRangeLength)
        assertEquals(16L, parsedAttribute.initSegmentByteRangeOffset)

        val withTag = "#EXTM3U\n#EXT-X-BYTERANGE:64\n#EXT-X-MAP:URI=\"init.mp4\"\n#EXT-X-BYTERANGE:10\n#EXTINF:4,\nseg1.m4s\n#EXT-X-ENDLIST\n"
        val parsedTag = HlsPlaylistParser.parseMedia(withTag, "https://x.com/a/p.m3u8")
        assertEquals(64L, parsedTag.initSegmentByteRangeLength)
        assertEquals(0L, parsedTag.initSegmentByteRangeOffset)
        assertEquals(0L, parsedTag.segments[0].byteRangeOffset)

        val plain = "#EXTM3U\n#EXT-X-MAP:URI=\"init.mp4\"\n#EXTINF:4,\nseg1.m4s\n#EXT-X-ENDLIST\n"
        val parsedPlain = HlsPlaylistParser.parseMedia(plain, "https://x.com/a/p.m3u8")
        assertNull(parsedPlain.initSegmentByteRangeLength)
        assertNull(parsedPlain.initSegmentByteRangeOffset)
    }

    @Test
    fun attributeParsingHandlesQuotedCommas() {
        val attrs = HlsPlaylistParser.parseAttributes("""BANDWIDTH=1280000,CODECS="avc1.4d401f,mp4a.40.2",RESOLUTION=640x360,NAME="A, B"""")
        assertEquals("1280000", attrs["BANDWIDTH"])
        assertEquals("avc1.4d401f,mp4a.40.2", attrs["CODECS"])
        assertEquals("640x360", attrs["RESOLUTION"])
        assertEquals("A, B", attrs["NAME"])
    }

    @Test
    fun resolvesUrlsAgainstBase() {
        val base = "https://cdn.example.com/a/b/index.m3u8?token=1"
        assertEquals("https://cdn.example.com/a/b/seg.ts", HlsPlaylistParser.resolveUrl(base, "seg.ts"))
        assertEquals("https://cdn.example.com/seg.ts", HlsPlaylistParser.resolveUrl(base, "/seg.ts"))
        assertEquals("https://other.com/x.ts", HlsPlaylistParser.resolveUrl(base, "//other.com/x.ts"))
        assertEquals("https://cdn.example.com/a/c/seg.ts", HlsPlaylistParser.resolveUrl(base, "../c/seg.ts"))
        assertEquals("https://cdn.example.com/a/b/index.m3u8?q=2", HlsPlaylistParser.resolveUrl(base, "?q=2"))
        assertEquals("http://abs.com/v.ts", HlsPlaylistParser.resolveUrl(base, "http://abs.com/v.ts"))
    }
}
