package com.c0replayer.core.network.cast

import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * Lokales Header-Relay fuer Cast. Chromecast-Empfaenger koennen keine eigenen HTTP-Header (User-Agent, Referer)
 * senden; das Relay holt den Stream stattdessen mit diesen Headern ab und reicht ihn weiter.
 *
 * - Bindet nur an die LAN-IPv4 des Geraets (nie 0.0.0.0), zufaelliger Port, nur zwischen [start] und [stop].
 * - URL-Schema `http://<lan-ip>:<port>/<token>/<id>/<datei>`; das 128-bit-Token gilt je Sitzung, falsches Token = 403.
 * - Kein offener Proxy: nur Hosts registrierter Streams (und per HLS/DASH-Umschreibung entdeckte Hosts der
 *   Sitzung) werden abgerufen, alles andere = 403.
 * - GET/HEAD/OPTIONS, Range-Weitergabe, Streaming ohne Puffern ganzer Dateien, maximal [maxConnections] parallel.
 * - HLS (`.m3u8`/mpegurl) wird zeilenweise umgeschrieben (alle URI-Zeilen und `URI="..."`-Attribute); DASH nur
 *   ueber `<BaseURL>` (absolut -> Relay, relativ funktioniert ueber den Pfadanteil der Relay-URL).
 *   Grenzen: DASH-Templates mit absoluten `SegmentTemplate@media`-URLs und andere Manifestformate werden nicht
 *   umgeschrieben.
 * - Es wird nichts geloggt; Upstream-URLs verlassen das Relay nie in Fehlertexten.
 */
class HeaderRelay(
    private val client: OkHttpClient = defaultClient(),
    private val maxConnections: Int = 16,
    private val addressProvider: () -> InetAddress? = { LanAddress.find() },
) {
    private class Stream(val base: HttpUrl, val userAgent: String?, val referrer: String?) {
        val fileName: String = base.encodedPathSegments.lastOrNull()?.takeIf { it.isNotEmpty() } ?: "stream"
    }

    private val lock = Any()
    private var server: ServerSocket? = null
    private var executor: ExecutorService? = null
    private var acceptThread: Thread? = null
    private var permits = Semaphore(maxConnections)
    private var token: String = ""
    private var origin: String = ""
    private val streams = ConcurrentHashMap<String, Stream>()
    private val allowedHosts: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private val clients: MutableSet<Socket> = Collections.newSetFromMap(ConcurrentHashMap<Socket, Boolean>())
    private val ids = AtomicInteger(0)
    private val served = AtomicInteger(0)

    /** Anzahl authentifizierter Abrufe seit [start]; 0 trotz laufender Sitzung deutet auf eine blockierende Firewall. */
    val requestCount: Int get() = served.get()

    val isRunning: Boolean get() = synchronized(lock) { server != null }

    /** Startet das Relay (idempotent). `false`, wenn kein LAN-Interface verfuegbar ist oder das Binden scheitert. */
    fun start(): Boolean = synchronized(lock) {
        if (server != null) return true
        val address = addressProvider() ?: return false
        val socket = try {
            ServerSocket(0, 50, address)
        } catch (_: IOException) {
            return false
        }
        token = randomToken()
        served.set(0)
        origin = "http://${address.hostAddress}:${socket.localPort}"
        permits = Semaphore(maxConnections)
        val pool = Executors.newCachedThreadPool { r -> Thread(r, "header-relay").apply { isDaemon = true } }
        server = socket
        executor = pool
        acceptThread = Thread({ acceptLoop(socket, pool) }, "header-relay-accept").apply {
            isDaemon = true
            start()
        }
        true
    }

    /** Beendet das Relay, schliesst Port und Verbindungen, verwirft alle Registrierungen (idempotent). */
    fun stop() {
        val socket: ServerSocket?
        val pool: ExecutorService?
        val acceptor: Thread?
        synchronized(lock) {
            socket = server
            pool = executor
            acceptor = acceptThread
            server = null
            executor = null
            acceptThread = null
            token = ""
            origin = ""
        }
        runCatching { socket?.close() }
        // Der JDK gibt einen Listen-Socket erst frei, wenn der in accept() blockierte Thread aufgewacht ist;
        // ohne Warten waere der Port nach stop() kurzzeitig noch belegt.
        if (acceptor != null && acceptor !== Thread.currentThread()) {
            runCatching { acceptor.join(ACCEPT_JOIN_TIMEOUT_MS) }
        }
        pool?.shutdownNow()
        clients.toList().forEach { runCatching { it.close() } }
        clients.clear()
        streams.clear()
        allowedHosts.clear()
    }

    /** Registriert [url] mit Headern und liefert die Relay-URL fuer den Empfaenger; `null`, wenn nicht gestartet. */
    fun register(url: String, userAgent: String?, referrer: String?): String? {
        val base = url.toHttpUrlOrNull() ?: return null
        val currentOrigin: String
        val currentToken: String
        synchronized(lock) {
            if (server == null) return null
            currentOrigin = origin
            currentToken = token
        }
        val id = ids.incrementAndGet().toString(36)
        val stream = Stream(base, userAgent?.takeIf { it.isNotBlank() }, referrer?.takeIf { it.isNotBlank() })
        streams[id] = stream
        allowedHosts += hostKey(base)
        return "$currentOrigin/$currentToken/$id/${stream.fileName}"
    }

    private fun acceptLoop(socket: ServerSocket, pool: ExecutorService) {
        while (!socket.isClosed) {
            val client = try {
                socket.accept()
            } catch (_: IOException) {
                return
            }
            if (!permits.tryAcquire()) {
                runCatching { respondSimple(client, 503, "Busy") }
                continue
            }
            clients += client
            try {
                pool.execute {
                    try {
                        handle(client)
                    } finally {
                        permits.release()
                        clients -= client
                        runCatching { client.close() }
                    }
                }
            } catch (_: Exception) {
                permits.release()
                clients -= client
                runCatching { client.close() }
                return
            }
        }
    }

    private fun handle(socket: Socket) {
        socket.soTimeout = READ_TIMEOUT_MS
        val input = BufferedInputStream(socket.getInputStream())
        val out = socket.getOutputStream()
        val request = try {
            readRequest(input) ?: return respond(out, 400, "Bad Request")
        } catch (_: SocketTimeoutException) {
            return
        } catch (_: IOException) {
            return
        }
        if (request.method == "OPTIONS") return respond(out, 204, "No Content")
        if (request.method != "GET" && request.method != "HEAD") return respond(out, 405, "Method Not Allowed")
        val route = parseTarget(request.target) ?: return respond(out, 404, "Not Found")
        val expected = synchronized(lock) { token }
        if (expected.isEmpty() || !MessageDigest.isEqual(route.token.toByteArray(), expected.toByteArray())) {
            return respond(out, 403, "Forbidden")
        }
        served.incrementAndGet()
        val stream = streams[route.id] ?: return respond(out, 404, "Not Found")
        val upstream = resolveUpstream(stream, route) ?: return respond(out, 400, "Bad Request")
        if (hostKey(upstream) !in allowedHosts) return respond(out, 403, "Forbidden")

        val builder = Request.Builder().url(upstream)
        if (request.method == "HEAD") builder.head()
        stream.userAgent?.let { builder.header("User-Agent", it) }
        stream.referrer?.let { builder.header("Referer", it) }
        request.headers["range"]?.let { builder.header("Range", it) }
        val response = try {
            client.newCall(builder.build()).execute()
        } catch (_: IOException) {
            return respond(out, 502, "Bad Gateway")
        } catch (_: RuntimeException) {
            return respond(out, 502, "Bad Gateway")
        }
        response.use { relayResponse(it, request.method == "HEAD", stream, route.id, out) }
    }

    private fun relayResponse(response: Response, head: Boolean, stream: Stream, id: String, out: OutputStream) {
        val finalUrl = response.request.url
        val contentType = response.header("Content-Type").orEmpty()
        val lowerType = contentType.lowercase()
        val isHls = "mpegurl" in lowerType || finalUrl.encodedPath.lowercase().endsWith(".m3u8")
        val isDash = "dash+xml" in lowerType || finalUrl.encodedPath.lowercase().endsWith(".mpd")
        val body = response.body
        val ok = response.code in 200..299
        val headers = LinkedHashMap<String, String>()
        headers["Access-Control-Allow-Origin"] = "*"
        headers["Access-Control-Expose-Headers"] = "Content-Length, Content-Range, Accept-Ranges"
        if (contentType.isNotEmpty()) headers["Content-Type"] = contentType
        when {
            ok && response.code != 206 && isHls && !head -> {
                headers["Content-Type"] = "application/vnd.apple.mpegurl"
                writeHead(out, response.code, headers)
                val writer = out.bufferedWriter(Charsets.UTF_8)
                body.charStream().buffered().useLines { lines ->
                    lines.forEach { line ->
                        writer.write(rewriteHlsLine(line, finalUrl, id))
                        writer.write("\n")
                    }
                }
                writer.flush()
            }
            ok && response.code != 206 && isDash && !head -> {
                val text = readLimited(body.byteStream(), MAX_MANIFEST_BYTES)
                val rewritten = rewriteDash(text, finalUrl, id).toByteArray(Charsets.UTF_8)
                headers["Content-Length"] = rewritten.size.toString()
                writeHead(out, response.code, headers)
                out.write(rewritten)
            }
            else -> {
                for (name in PASS_HEADERS) response.header(name)?.let { headers[name] = it }
                writeHead(out, response.code, headers)
                if (!head) {
                    val buffer = ByteArray(16 * 1024)
                    val src = body.byteStream()
                    while (true) {
                        val n = src.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                    }
                }
            }
        }
        out.flush()
    }

    private fun resolveUpstream(stream: Stream, route: Route): HttpUrl? {
        val query = route.query
        route.encodedUpstream?.let { encoded ->
            val decoded = runCatching { String(Base64.getUrlDecoder().decode(encoded), Charsets.UTF_8) }.getOrNull()
            return decoded?.toHttpUrlOrNull()
        }
        val rest = route.rest
        return when {
            rest.isEmpty() || (rest == stream.fileName && query == null) -> stream.base
            rest.startsWith("~/") -> {
                val parts = rest.removePrefix("~/").split('/', limit = 3)
                if (parts.size < 2) return null
                val path = parts.getOrNull(2).orEmpty()
                val raw = "${parts[0]}://${parts[1]}/$path" + (query?.let { "?$it" } ?: "")
                raw.toHttpUrlOrNull()
            }
            else -> stream.base.resolve(rest + (query?.let { "?$it" } ?: ""))
        }
    }

    private fun relayUrlFor(id: String, absolute: HttpUrl): String {
        allowedHosts += hostKey(absolute)
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(absolute.toString().toByteArray(Charsets.UTF_8))
        val name = absolute.encodedPathSegments.lastOrNull()?.takeIf { it.isNotEmpty() } ?: "x"
        return "$origin/$token/$id/$name?u=$encoded"
    }

    private fun rewriteHlsLine(line: String, base: HttpUrl, id: String): String {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return line
        if (!trimmed.startsWith("#")) {
            val abs = base.resolve(trimmed) ?: return line
            return relayUrlFor(id, abs)
        }
        if (!trimmed.contains("URI=\"")) return line
        return URI_ATTR.replace(line) { m ->
            val abs = base.resolve(m.groupValues[1])
            if (abs == null) m.value else "URI=\"${relayUrlFor(id, abs)}\""
        }
    }

    private fun rewriteDash(xml: String, base: HttpUrl, id: String): String =
        BASE_URL.replace(xml) { m ->
            val value = m.groupValues[2].trim()
            val abs = value.toHttpUrlOrNull()
            if (abs == null) {
                m.value
            } else {
                allowedHosts += hostKey(abs)
                val path = abs.encodedPath.removePrefix("/")
                val authority = if (abs.port == HttpUrl.defaultPort(abs.scheme)) abs.host else "${abs.host}:${abs.port}"
                val dir = "$origin/$token/$id/~/${abs.scheme}/$authority/$path"
                "${m.groupValues[1]}$dir${m.groupValues[3]}"
            }
        }

    private fun respond(out: OutputStream, code: Int, reason: String) {
        runCatching {
            writeHead(out, code, linkedMapOf("Access-Control-Allow-Origin" to "*", "Content-Length" to "0"), reason)
            out.flush()
        }
    }

    private fun respondSimple(socket: Socket, code: Int, reason: String) {
        socket.use { respond(it.getOutputStream(), code, reason) }
    }

    private fun writeHead(out: OutputStream, code: Int, headers: Map<String, String>, reason: String = reasonFor(code)) {
        val sb = StringBuilder("HTTP/1.1 $code $reason\r\n")
        headers.forEach { (k, v) -> sb.append(k).append(": ").append(v.replace('\r', ' ').replace('\n', ' ')).append("\r\n") }
        sb.append("Access-Control-Allow-Methods: GET, HEAD, OPTIONS\r\n")
        sb.append("Access-Control-Allow-Headers: Range, Content-Type\r\n")
        sb.append("Connection: close\r\n\r\n")
        out.write(sb.toString().toByteArray(Charsets.ISO_8859_1))
    }

    private class Req(val method: String, val target: String, val headers: Map<String, String>)

    private class Route(
        val token: String,
        val id: String,
        val rest: String,
        val query: String?,
        val encodedUpstream: String?,
    )

    private fun readRequest(input: InputStream): Req? {
        val first = readLine(input) ?: return null
        val parts = first.split(' ')
        if (parts.size < 3) return null
        val headers = HashMap<String, String>()
        var total = first.length
        while (true) {
            val line = readLine(input) ?: return null
            if (line.isEmpty()) break
            total += line.length
            if (total > MAX_HEADER_BYTES) return null
            val idx = line.indexOf(':')
            if (idx > 0) headers[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
        }
        return Req(parts[0].uppercase(), parts[1], headers)
    }

    private fun readLine(input: InputStream): String? {
        val sb = StringBuilder()
        while (sb.length <= MAX_HEADER_BYTES) {
            val c = input.read()
            if (c < 0) return null
            if (c == '\n'.code) return sb.toString().trimEnd('\r')
            sb.append(c.toChar())
        }
        return null
    }

    private fun parseTarget(target: String): Route? {
        if (!target.startsWith("/")) return null
        val path = target.substringBefore('?').substringBefore('#')
        val query = if (target.contains('?')) target.substringAfter('?').substringBefore('#') else null
        val segs = path.removePrefix("/").split('/', limit = 3)
        if (segs.size < 2 || segs[0].isEmpty() || segs[1].isEmpty()) return null
        val encodedUpstream = query?.split('&')?.firstOrNull { it.startsWith("u=") }?.removePrefix("u=")
        val cleanQuery = if (encodedUpstream != null) null else query?.takeIf { it.isNotEmpty() }
        return Route(segs[0], segs[1], segs.getOrNull(2).orEmpty(), cleanQuery, encodedUpstream)
    }

    private fun hostKey(url: HttpUrl): String = "${url.host.lowercase()}:${url.port}"

    private fun readLimited(input: InputStream, limit: Int): String {
        val buf = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        while (true) {
            val n = input.read(chunk)
            if (n < 0) break
            buf.write(chunk, 0, n)
            if (buf.size() > limit) throw IOException("Manifest zu gross")
        }
        return buf.toString(Charsets.UTF_8.name())
    }

    private fun randomToken(): String {
        val bytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun reasonFor(code: Int): String = when (code) {
        200 -> "OK"
        204 -> "No Content"
        206 -> "Partial Content"
        301 -> "Moved Permanently"
        302 -> "Found"
        304 -> "Not Modified"
        400 -> "Bad Request"
        401 -> "Unauthorized"
        403 -> "Forbidden"
        404 -> "Not Found"
        416 -> "Range Not Satisfiable"
        500 -> "Internal Server Error"
        502 -> "Bad Gateway"
        503 -> "Service Unavailable"
        else -> "Status"
    }

    companion object {
        private const val ACCEPT_JOIN_TIMEOUT_MS = 1_000L
        private const val READ_TIMEOUT_MS = 15_000
        private const val MAX_HEADER_BYTES = 16 * 1024
        private const val MAX_MANIFEST_BYTES = 8 * 1024 * 1024
        private val PASS_HEADERS = listOf("Content-Length", "Content-Range", "Accept-Ranges")
        private val URI_ATTR = Regex("URI=\"([^\"]*)\"")
        private val BASE_URL = Regex("(<BaseURL[^>]*>)([^<]*)(</BaseURL>)")

        /**
         * Relay noetig, wenn der Stream einen eigenen User-Agent oder Referrer verlangt. [defaultUserAgent] ist der
         * App-Standard (gleicher Wert gilt als "kein eigener").
         */
        fun needsRelay(userAgent: String?, referrer: String?, defaultUserAgent: String? = null): Boolean {
            val ua = userAgent?.trim().orEmpty()
            val customUa = ua.isNotEmpty() && !ua.equals(defaultUserAgent?.trim(), ignoreCase = true)
            return customUa || !referrer.isNullOrBlank()
        }

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }
}

/** Auswahl der LAN-IPv4 fuer das Relay. */
object LanAddress {
    /** Erste nicht-Loopback-, site-local-IPv4 eines aktiven Interfaces; `null` ohne LAN. */
    fun find(): InetAddress? {
        val candidates = runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { runCatching { it.isUp && !it.isLoopback && !it.isPointToPoint && !it.isVirtual }.getOrDefault(false) }
                .flatMap { it.inetAddresses.toList() }
        }.getOrDefault(emptyList())
        return pick(candidates)
    }

    fun pick(candidates: List<InetAddress>): InetAddress? =
        candidates.firstOrNull { it is Inet4Address && !it.isLoopbackAddress && it.isSiteLocalAddress }
}
