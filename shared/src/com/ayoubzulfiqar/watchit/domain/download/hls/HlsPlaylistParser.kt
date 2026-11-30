package com.ayoubzulfiqar.watchit.domain.download.hls

/** One rendition advertised by a master playlist. */
data class HlsVariant(
    val url: String,
    val bandwidth: Long,
    val resolution: String? = null,
    val codecs: String? = null
) {
    /** Pixel height parsed from `WIDTHxHEIGHT`, or 0 when unknown. */
    val height: Int
        get() = resolution?.substringAfter('x', "")?.toIntOrNull() ?: 0
}

/** Encryption directive that applies to one or more segments. */
data class HlsKey(
    val method: String,
    val uri: String? = null,
    val iv: String? = null
) {
    val isNone: Boolean get() = method.equals("NONE", ignoreCase = true)
    val isAes128: Boolean get() = method.equals("AES-128", ignoreCase = true)
}

data class HlsSegment(
    val url: String,
    val durationSec: Double,
    val sequence: Long,
    val key: HlsKey? = null,
    val byteRangeLength: Long? = null,
    val byteRangeOffset: Long? = null
)

data class HlsMediaPlaylist(
    val segments: List<HlsSegment>,
    val initSegmentUrl: String? = null,
    val targetDurationSec: Double = 0.0,
    val isLive: Boolean = false,
    val mediaSequence: Long = 0L,
    val initSegmentByteRangeLength: Long? = null,
    val initSegmentByteRangeOffset: Long? = null
) {
    val totalDurationSec: Double get() = segments.sumOf { it.durationSec }
    val isFragmentedMp4: Boolean
        get() = initSegmentUrl != null || segments.firstOrNull()?.url?.lowercase()?.substringBefore('?')?.let {
            it.endsWith(".mp4") || it.endsWith(".m4s") || it.endsWith(".m4v")
        } == true
    val hasUnsupportedEncryption: Boolean
        get() = segments.any { seg -> seg.key != null && !seg.key.isNone && !seg.key.isAes128 }
}

/**
 * Minimal, dependency-free HLS (RFC 8216) playlist parser shared by all platforms.
 */
object HlsPlaylistParser {

    fun isPlaylist(text: String): Boolean = text.trimStart().startsWith("#EXTM3U")

    fun isMasterPlaylist(text: String): Boolean = text.contains("#EXT-X-STREAM-INF")

    fun parseMaster(text: String, baseUrl: String): List<HlsVariant> {
        val variants = mutableListOf<HlsVariant>()
        val lines = text.lines().map { it.trim() }
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            if (line.startsWith("#EXT-X-STREAM-INF:")) {
                val attrs = parseAttributes(line.substringAfter(':'))
                // The URI is the next non-blank, non-comment line.
                var j = i + 1
                while (j < lines.size && (lines[j].isBlank() || lines[j].startsWith("#"))) j++
                if (j < lines.size) {
                    variants.add(
                        HlsVariant(
                            url = resolveUrl(baseUrl, lines[j]),
                            bandwidth = attrs["BANDWIDTH"]?.toLongOrNull() ?: attrs["AVERAGE-BANDWIDTH"]?.toLongOrNull() ?: 0L,
                            resolution = attrs["RESOLUTION"],
                            codecs = attrs["CODECS"]
                        )
                    )
                    i = j
                }
            }
            i++
        }
        return variants
    }

    /** Highest bandwidth rendition (ties broken by resolution height). */
    fun pickBestVariant(variants: List<HlsVariant>): HlsVariant? {
        return variants.maxWithOrNull(compareBy<HlsVariant> { it.bandwidth }.thenBy { it.height })
    }

    fun parseMedia(text: String, baseUrl: String): HlsMediaPlaylist {
        val segments = mutableListOf<HlsSegment>()
        var currentKey: HlsKey? = null
        var pendingDuration = 0.0
        var pendingByteRange: Pair<Long, Long?>? = null
        var byteRangeEnd = 0L
        var initSegment: String? = null
        var initSegmentByteRangeLength: Long? = null
        var initSegmentByteRangeOffset: Long? = null
        var targetDuration = 0.0
        var mediaSequence = 0L
        var hasEndList = false
        var sequence = 0L
        var sequenceInitialised = false

        for (raw in text.lines()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            when {
                line.startsWith("#EXT-X-TARGETDURATION:") -> targetDuration = line.substringAfter(':').toDoubleOrNull() ?: 0.0
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:") -> {
                    mediaSequence = line.substringAfter(':').toLongOrNull() ?: 0L
                    if (!sequenceInitialised) {
                        sequence = mediaSequence
                        sequenceInitialised = true
                    }
                }
                line.startsWith("#EXT-X-KEY:") -> {
                    val attrs = parseAttributes(line.substringAfter(':'))
                    val method = attrs["METHOD"] ?: "NONE"
                    currentKey = HlsKey(
                        method = method,
                        uri = attrs["URI"]?.let { resolveUrl(baseUrl, it) },
                        iv = attrs["IV"]
                    )
                }
                line.startsWith("#EXT-X-MAP:") -> {
                    val attrs = parseAttributes(line.substringAfter(':'))
                    attrs["URI"]?.let { initSegment = resolveUrl(baseUrl, it) }
                    val mapRange = attrs["BYTERANGE"]?.let(::parseByteRange) ?: pendingByteRange
                    initSegmentByteRangeLength = mapRange?.first
                    initSegmentByteRangeOffset = mapRange?.let { it.second ?: 0L }
                    pendingByteRange = null
                    byteRangeEnd = 0L
                }
                line.startsWith("#EXTINF:") -> {
                    pendingDuration = line.substringAfter(':').substringBefore(',').trim().toDoubleOrNull() ?: 0.0
                }
                line.startsWith("#EXT-X-BYTERANGE:") -> {
                    val range = parseByteRange(line.substringAfter(':'))
                    if (range != null) {
                        val offset = range.second ?: byteRangeEnd
                        pendingByteRange = Pair(range.first, offset)
                        byteRangeEnd = offset + range.first
                    }
                }
                line == "#EXT-X-DISCONTINUITY" -> {
                    pendingByteRange = null
                    byteRangeEnd = 0L
                }
                line.startsWith("#EXT-X-ENDLIST") -> hasEndList = true
                line.startsWith("#") -> { /* other tags ignored */ }
                else -> {
                    segments.add(
                        HlsSegment(
                            url = resolveUrl(baseUrl, line),
                            durationSec = pendingDuration,
                            sequence = sequence,
                            key = currentKey?.takeIf { !it.isNone },
                            byteRangeLength = pendingByteRange?.first,
                            byteRangeOffset = pendingByteRange?.second
                        )
                    )
                    sequence++
                    pendingDuration = 0.0
                    pendingByteRange = null
                }
            }
        }

        return HlsMediaPlaylist(
            segments = segments,
            initSegmentUrl = initSegment,
            targetDurationSec = targetDuration,
            isLive = !hasEndList,
            mediaSequence = mediaSequence,
            initSegmentByteRangeLength = initSegmentByteRangeLength,
            initSegmentByteRangeOffset = initSegmentByteRangeOffset
        )
    }

    private fun parseByteRange(spec: String): Pair<Long, Long?>? {
        val length = spec.substringBefore('@').trim().toLongOrNull() ?: return null
        val offset = if ('@' in spec) spec.substringAfter('@').trim().toLongOrNull() else null
        return Pair(length, offset)
    }

    /**
     * Parses an attribute list such as `BANDWIDTH=1280000,CODECS="avc1.4d401f,mp4a.40.2",RESOLUTION=640x360`.
     * Quoted values may contain commas.
     */
    fun parseAttributes(input: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        var i = 0
        val s = input.trim()
        while (i < s.length) {
            val eq = s.indexOf('=', i)
            if (eq == -1) break
            val key = s.substring(i, eq).trim().uppercase()
            var j = eq + 1
            val value: String
            if (j < s.length && s[j] == '"') {
                val close = s.indexOf('"', j + 1)
                if (close == -1) {
                    value = s.substring(j + 1)
                    j = s.length
                } else {
                    value = s.substring(j + 1, close)
                    j = close + 1
                }
                // skip to next comma
                val comma = s.indexOf(',', j)
                j = if (comma == -1) s.length else comma + 1
            } else {
                val comma = s.indexOf(',', j)
                value = if (comma == -1) s.substring(j) else s.substring(j, comma)
                j = if (comma == -1) s.length else comma + 1
            }
            if (key.isNotBlank()) result[key] = value.trim()
            i = j
        }
        return result
    }

    /**
     * Resolves [reference] against [baseUrl] supporting absolute, protocol-relative, root-relative
     * and document-relative references, including `.` / `..` path segments.
     */
    fun resolveUrl(baseUrl: String, reference: String): String {
        val ref = reference.trim()
        if (ref.isEmpty()) return baseUrl
        if (ref.contains("://")) return ref
        val schemeEnd = baseUrl.indexOf("://")
        if (schemeEnd == -1) return ref
        val scheme = baseUrl.substring(0, schemeEnd)
        val afterScheme = baseUrl.substring(schemeEnd + 3)
        val authorityEnd = afterScheme.indexOfFirst { it == '/' || it == '?' || it == '#' }.let { if (it == -1) afterScheme.length else it }
        val authority = afterScheme.substring(0, authorityEnd)
        val basePath = afterScheme.substring(authorityEnd).substringBefore('?').substringBefore('#')

        if (ref.startsWith("//")) return "$scheme:$ref"
        if (ref.startsWith("/")) return "$scheme://$authority${normalizePath(ref)}"
        if (ref.startsWith("?")) return "$scheme://$authority$basePath$ref"

        val dir = if (basePath.isEmpty()) "/" else basePath.substring(0, basePath.lastIndexOf('/') + 1).ifEmpty { "/" }
        return "$scheme://$authority${normalizePath(dir + ref)}"
    }

    private fun normalizePath(path: String): String {
        val query = path.substringAfter('?', "")
        val pure = path.substringBefore('?')
        val out = ArrayList<String>()
        for (seg in pure.split('/')) {
            when (seg) {
                "", "." -> if (out.isEmpty()) out.add("") else { /* skip */ }
                ".." -> if (out.size > 1) out.removeAt(out.size - 1)
                else -> out.add(seg)
            }
        }
        var result = out.joinToString("/")
        if (!result.startsWith("/")) result = "/$result"
        if (pure.endsWith("/") && !result.endsWith("/")) result += "/"
        return if (query.isNotEmpty()) "$result?$query" else result
    }
}
