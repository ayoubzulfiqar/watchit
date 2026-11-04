package com.ayoubzulfiqar.watchit.domain.shield

/**
 * Memory-efficient host blocklist: every domain is stored as a sorted 64-bit FNV-1a hash
 * (8 bytes per entry), so a 100k-entry list costs under 1 MB and a lookup is a handful of
 * binary searches (one per parent domain of the host).
 */
class HostBlocklist private constructor(private val hashes: LongArray) {

    val size: Int
        get() = hashes.size

    val isEmpty: Boolean
        get() = hashes.isEmpty()

    fun containsExact(domain: String): Boolean {
        if (hashes.isEmpty()) return false
        return hashes.binarySearch(fnv1a64(domain)) >= 0
    }

    /**
     * True when [host] or any of its parent domains (down to the registrable level, never a bare
     * TLD) is on the list. `ads.cdn.example.com` matches an entry for `example.com`.
     */
    fun matches(host: String): Boolean {
        if (hashes.isEmpty()) return false
        val clean = normalizeHost(host) ?: return false
        var start = 0
        while (true) {
            val candidate = if (start == 0) clean else clean.substring(start)
            if (candidate.indexOf('.') == -1) return false
            if (containsExact(candidate)) return true
            val dot = clean.indexOf('.', start)
            if (dot == -1) return false
            start = dot + 1
        }
    }

    companion object {
        val EMPTY = HostBlocklist(LongArray(0))

        private val ignoredHosts = setOf(
            "localhost", "localhost.localdomain", "local", "broadcasthost", "ip6-localhost", "ip6-loopback",
            "ip6-localnet", "ip6-mcastprefix", "ip6-allnodes", "ip6-allrouters", "ip6-allhosts", "0.0.0.0"
        )

        fun normalizeHost(raw: String): String? {
            var h = raw.trim().lowercase()
            if (h.isEmpty()) return null
            h = h.removePrefix("www.").trim('.')
            if (h.isEmpty() || h in ignoredHosts) return null
            if (h.any { !(it.isLetterOrDigit() || it == '.' || it == '-' || it == '_') }) return null
            if (h.indexOf('.') == -1) return null
            if (h.all { it.isDigit() || it == '.' }) return null // raw IPs are not domains
            return h
        }

        fun fromDomains(domains: Collection<String>): HostBlocklist {
            if (domains.isEmpty()) return EMPTY
            val arr = LongArray(domains.size)
            var n = 0
            for (d in domains) {
                val clean = normalizeHost(d) ?: continue
                arr[n++] = fnv1a64(clean)
            }
            if (n == 0) return EMPTY
            val trimmed = arr.copyOf(n)
            trimmed.sort()
            // Deduplicate in place
            var write = 1
            for (i in 1 until trimmed.size) {
                if (trimmed[i] != trimmed[write - 1]) {
                    trimmed[write++] = trimmed[i]
                }
            }
            return HostBlocklist(if (write == trimmed.size) trimmed else trimmed.copyOf(write))
        }

        /**
         * Extracts domains from a hosts file (`0.0.0.0 example.com`), an AdBlock-style list
         * (`||example.com^`), or a plain one-domain-per-line file. Exceptions, element-hiding and
         * path rules are ignored because they cannot be expressed as a host block.
         */
        fun parseDomains(text: String): Set<String> {
            val out = LinkedHashSet<String>()
            for (rawLine in text.lineSequence()) {
                var line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("!") || line.startsWith("[")) continue
                // Element-hiding / scriptlet rules carry no host information.
                if (line.contains("##") || line.contains("#@#") || line.contains("#?#") || line.contains("#$#") || line.contains("#%#")) continue
                val hashIdx = line.indexOf('#')
                if (hashIdx > 0 && !line.startsWith("||")) line = line.substring(0, hashIdx).trim()
                if (line.isEmpty()) continue

                val domain: String? = when {
                    line.startsWith("@@") -> null
                    line.contains("##") || line.contains("#@#") || line.contains("#?#") -> null
                    line.startsWith("||") -> {
                        val body = line.substring(2)
                        val end = body.indexOfFirst { it == '^' || it == '/' || it == '$' || it == '|' || it == '*' }
                        val hostPart = if (end == -1) body else body.substring(0, end)
                        val rest = if (end == -1) "" else body.substring(end)
                        // Only pure host rules: "||host^" optionally followed by modifiers.
                        if (rest.isEmpty() || rest.startsWith("^")) {
                            val tail = rest.removePrefix("^")
                            if (tail.isEmpty() || tail.startsWith("$")) hostPart else null
                        } else null
                    }
                    line.startsWith("|") || line.startsWith("/") || line.contains('*') -> null
                    else -> {
                        val parts = line.split(' ', '\t').filter { it.isNotBlank() }
                        when {
                            parts.isEmpty() -> null
                            parts.size >= 2 && (parts[0] == "0.0.0.0" || parts[0] == "127.0.0.1" || parts[0] == "::1" || parts[0] == "::") -> parts[1]
                            parts.size == 1 -> parts[0]
                            else -> null
                        }
                    }
                }
                val clean = domain?.let { normalizeHost(it) } ?: continue
                out.add(clean)
            }
            return out
        }

        fun fnv1a64(s: String): Long {
            var hash = -3750763034362895579L // 0xcbf29ce484222325
            for (ch in s) {
                hash = hash xor ch.code.toLong()
                hash *= 1099511628211L // 0x100000001b3
            }
            return hash
        }
    }
}
