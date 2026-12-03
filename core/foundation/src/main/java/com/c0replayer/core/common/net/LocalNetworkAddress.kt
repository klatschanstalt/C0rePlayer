package com.c0replayer.core.common.net

/**
 * Erkennt Ziele im lokalen Netz (Android 17: ACCESS_LOCAL_NETWORK noetig). Reine Funktionen ohne DNS-Aufloesung.
 * Loopback (127/8, ::1, localhost) gilt nicht als lokal; CGNAT (100.64/10) ebenfalls nicht.
 */
object LocalNetworkAddress {
    private val IPV4 = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")
    private val LOCAL_SUFFIXES = listOf(".local", ".lan", ".home.arpa")

    fun isLocal(host: String): Boolean {
        var h = host.trim().lowercase()
        if (h.startsWith("[") && h.endsWith("]")) h = h.substring(1, h.length - 1)
        h = h.substringBefore('%').trimEnd('.')
        if (h.isEmpty() || h == "localhost") return false
        if (h.contains(':')) return isLocalIpv6(h)
        IPV4.matchEntire(h)?.let { m ->
            val o = m.groupValues.drop(1).map { it.toInt() }
            if (o.any { it > 255 }) return false
            return isLocalIpv4(o[0], o[1])
        }
        if (h == "home.arpa" || LOCAL_SUFFIXES.any { h.endsWith(it) }) return true
        return !h.contains('.') // Einzelname wie "nas"
    }

    /** Extrahiert den Host aus einer URL (mit/ohne Schema, Userinfo, Port, IPv6-Klammern) und prueft ihn. */
    fun isLocalUrl(url: String): Boolean = hostOf(url)?.let(::isLocal) ?: false

    fun hostOf(url: String): String? {
        var rest = url.trim()
        rest = if (rest.contains("://")) rest.substringAfter("://") else rest.removePrefix("//")
        rest = rest.substringBefore('/').substringBefore('?').substringBefore('#').substringAfterLast('@')
        if (rest.isEmpty()) return null
        val host = if (rest.startsWith("[")) rest.substringBefore(']').removePrefix("[") else rest.substringBefore(':')
        return host.ifEmpty { null }
    }

    private fun isLocalIpv4(a: Int, b: Int): Boolean = when {
        a == 10 -> true
        a == 172 && b in 16..31 -> true
        a == 192 && b == 168 -> true
        a == 169 && b == 254 -> true
        a in 224..239 -> true
        else -> false
    }

    private fun isLocalIpv6(h: String): Boolean {
        if (h.startsWith("::ffff:") && h.substringAfterLast(':').contains('.')) return isLocal(h.substringAfterLast(':'))
        val first = h.substringBefore(':')
        if (first.isEmpty()) return false // ::1, ::
        val v = first.toIntOrNull(16) ?: return false
        return (v and 0xfe00) == 0xfc00 || (v and 0xffc0) == 0xfe80 || (v and 0xff00) == 0xff00
    }
}
