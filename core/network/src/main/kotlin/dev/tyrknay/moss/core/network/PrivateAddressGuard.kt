package dev.tyrknay.moss.core.network

import okhttp3.HttpUrl

/**
 * Cleartext HTTP is only acceptable for private / LAN servers.
 * Android's network security config cannot express private IP ranges, so the
 * policy is enforced here before any request is made.
 */
object PrivateAddressGuard {

    fun isPrivateHost(host: String): Boolean {
        val h = host.lowercase().trim().trim('[', ']').trimEnd('.')
        if (h.isEmpty()) return false
        if (h == "localhost" || h == "127.0.0.1" || h == "::1") return true
        if (h.endsWith(".local") || h.endsWith(".lan") || h.endsWith(".internal")) return true
        if (h.contains(':')) return isPrivateIpv6(h)
        return isPrivateIpv4(h)
    }

    private fun isPrivateIpv4(host: String): Boolean {
        val parts = host.split('.')
        if (parts.size != 4) return false
        val octets = parts.map { it.toIntOrNull() ?: return false }
        if (octets.any { it !in 0..255 }) return false
        val a = octets[0]
        val b = octets[1]
        return a == 10 ||
            a == 127 ||
            (a == 172 && b in 16..31) ||
            (a == 192 && b == 168) ||
            (a == 169 && b == 254) ||
            (a == 100 && b in 64..127) ||
            (a == 192 && b == 0 && octets[2] == 0)
    }

    private fun isPrivateIpv6(host: String): Boolean {
        val h = host.substringBefore('%')
        if (h == "::1") return true
        val first = h.substringBefore(':').lowercase()
        if (first.length < 2) return false
        val value = first.toIntOrNull(16) ?: return false
        // fc00::/7 unique local, fe80::/10 link local.
        return (value and 0xfe00) == 0xfc00 || (value and 0xffc0) == 0xfe80
    }

    fun validate(url: HttpUrl): String? {
        if (url.scheme == "https") return null
        if (url.scheme != "http") return "Unsupported scheme: ${url.scheme}"
        return if (isPrivateHost(url.host)) null else "Cleartext HTTP is only allowed for private/LAN addresses"
    }
}
