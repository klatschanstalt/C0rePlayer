package com.c0replayer.core.network.http

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Normalisierung benutzereingegebener Server-Adressen. */
object ServerUrls {

    /**
     * Ergänzt fehlendes Schema (`http://`), entfernt Userinfo, Query, Fragment und abschließende Slashes.
     * Ein vorhandener Pfad (z. B. Reverse-Proxy-Unterordner) bleibt erhalten.
     *
     * @throws IllegalArgumentException bei leerer oder ungültiger Eingabe.
     */
    fun normalize(input: String, dropLastSegments: Set<String> = emptySet()): String {
        val trimmed = input.trim()
        require(trimmed.isNotEmpty()) { "Server-URL fehlt" }
        val withScheme = if (trimmed.contains("://")) trimmed else "http://$trimmed"
        val url = withScheme.toHttpUrlOrNull() ?: throw IllegalArgumentException("Ungültige Server-URL")
        val segments = url.pathSegments.filter { it.isNotEmpty() }.toMutableList()
        if (segments.isNotEmpty() && segments[segments.lastIndex].lowercase() in dropLastSegments) {
            segments.removeAt(segments.lastIndex)
        }
        val builder = url.newBuilder()
            .username("")
            .password("")
            .query(null)
            .fragment(null)
            .encodedPath("/")
        segments.forEach { builder.addPathSegment(it) }
        return builder.build().toString().trimEnd('/')
    }

    /** Hängt Pfadsegmente sicher (URL-kodiert) an eine normalisierte Basis-URL an. */
    fun build(base: String, vararg segments: String): HttpUrl.Builder {
        val url = base.toHttpUrlOrNull() ?: throw IllegalArgumentException("Ungültige Server-URL")
        val builder = url.newBuilder()
        segments.forEach { builder.addPathSegment(it) }
        return builder
    }
}
