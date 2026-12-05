package com.c0replayer.core.model

import java.util.Locale

/**
 * Ziel eines `udp://`- bzw. `rtp://`-Streams, optional mit Quelle (Source-Specific Multicast, IGMPv3/MLDv2).
 *
 * @property group Gruppen- bzw. Zieladresse (IPv6 ohne eckige Klammern).
 * @property source Quelladresse für SSM (immer ein Adress-Literal) oder `null` für ASM/Unicast.
 */
data class MulticastTarget(
    val scheme: String,
    val group: String,
    val port: Int,
    val source: String?,
) {
    val isIpv6: Boolean get() = ':' in group
    val isSourceSpecific: Boolean get() = source != null
}

/**
 * Parser für IPTV-Multicast-URLs. Unterstützte Schreibweisen:
 * - VLC: `udp://@239.1.1.1:5000`, `udp://10.0.0.5@232.1.1.1:5000`, `rtp://[2001:db8::1]@[ff3e::8000:1]:5004`
 * - FFmpeg: `udp://232.1.1.1:5000?sources=10.0.0.5` (mehrere Quellen: nur die erste wird verwendet)
 * Quellen müssen Adress-Literale sein (keine DNS-Auflösung); eine SSM-Gruppe muss ebenfalls ein Literal sein.
 */
object MulticastUrl {
    private val schemes = setOf("udp", "rtp")
    private val ipv4 = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")
    private val ipv6 = Regex("""^[0-9A-Fa-f:.]+$""")

    /** `null` bei unbekanntem Schema, fehlendem/ungültigem Port, ungültiger Quelle oder SSM mit Nicht-Literal-Gruppe. */
    fun parse(url: String): MulticastTarget? {
        val trimmed = url.trim()
        val scheme = trimmed.substringBefore("://", "").lowercase(Locale.ROOT)
        if (scheme !in schemes) return null
        var rest = trimmed.substringAfter("://")
        rest = rest.substringBefore('#')
        val query = rest.substringAfter('?', "")
        rest = rest.substringBefore('?').substringBefore('/')
        var source: String? = null
        val at = rest.lastIndexOf('@')
        if (at >= 0) {
            val userInfo = rest.substring(0, at)
            rest = rest.substring(at + 1)
            if (userInfo.isNotEmpty()) source = parseHost(userInfo) ?: return null
        }
        val (group, port) = splitHostPort(rest) ?: return null
        if (source == null) {
            val ffmpegSources = query.split('&').firstOrNull { it.startsWith("sources=") }
                ?.substringAfter('=')?.split(',')?.firstOrNull { it.isNotBlank() }
            if (ffmpegSources != null) source = parseHost(ffmpegSources.trim()) ?: return null
        }
        if (source != null) {
            // SSM: Gruppe muss ein Literal sein, Quelle und Gruppe dieselbe Adressfamilie.
            if (!isLiteral(group) || (':' in group) != (':' in source)) return null
            if (!isMulticastLiteral(group)) return null
        }
        return MulticastTarget(scheme, group, port, source)
    }

    /**
     * Wandelt eine Quell-URL in die FFmpeg-/mpv-Schreibweise um (`udp://group:port?sources=src`); URLs ohne Quelle
     * bleiben unverändert (`udp://@239.1.1.1:1234` versteht FFmpeg bereits). Nicht-UDP-URLs und Unparsbares unverändert.
     */
    fun toFfmpegUrl(url: String): String {
        val target = parse(url) ?: return url
        val source = target.source ?: return url
        val host = if (target.isIpv6) "[${target.group}]" else target.group
        val query = url.trim().substringBefore('#').substringAfter('?', "")
            .split('&').filter { it.isNotBlank() && !it.startsWith("sources=") }
        val all = (query + "sources=$source").joinToString("&")
        return "${target.scheme}://$host:${target.port}?$all"
    }

    fun isSourceSpecific(url: String?): Boolean = url != null && parse(url)?.source != null

    private fun splitHostPort(value: String): Pair<String, Int>? {
        val host: String
        val portText: String
        if (value.startsWith("[")) {
            val end = value.indexOf(']')
            if (end < 0 || value.getOrNull(end + 1) != ':') return null
            host = value.substring(1, end)
            portText = value.substring(end + 2)
            if (!isIpv6(host)) return null
        } else {
            val colon = value.lastIndexOf(':')
            if (colon <= 0) return null
            host = value.substring(0, colon)
            portText = value.substring(colon + 1)
            if (host.isBlank() || ':' in host) return null
        }
        val port = portText.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
        return host to port
    }

    /** Literal (IPv4 oder IPv6, optional in Klammern) → ohne Klammern, sonst `null`. */
    private fun parseHost(value: String): String? {
        val bare = if (value.startsWith("[") && value.endsWith("]")) value.substring(1, value.length - 1) else value
        return bare.takeIf(::isLiteral)
    }

    private fun isLiteral(value: String): Boolean = isIpv4(value) || isIpv6(value)

    private fun isIpv4(value: String): Boolean {
        val m = ipv4.matchEntire(value) ?: return false
        return m.groupValues.drop(1).all { it.toInt() in 0..255 }
    }

    private fun isIpv6(value: String): Boolean =
        ':' in value && ipv6.matches(value) && value.count { it == ':' } in 2..7 && !value.contains(":::") &&
            value.split("::").size <= 2

    private fun isMulticastLiteral(value: String): Boolean =
        if (':' in value) value.startsWith("ff", ignoreCase = true) else value.substringBefore('.').toIntOrNull() in 224..239
}
