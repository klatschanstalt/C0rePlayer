package com.c0replayer.desktop

import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.app.DesktopUpdater
import com.c0replayer.desktop.app.PackageKind
import com.c0replayer.desktop.app.UpdateState
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.file.Files
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/**
 * Updater-Ende-zu-Ende-Test (`--update-test <release-dir> [report]`): das Release-Verzeichnis enthaelt
 * `version.txt` (hoehere Version, z. B. 99.0.0), `SHA256SUMS` und die Pakete unter ihren Release-Asset-Namen.
 * Ein lokaler HTTP-Server spielt die GitHub-API nach; der Updater erkennt das Release, laedt das Paket,
 * prueft SHA-256 und installiert es nicht-interaktiv ueber die bestehende Installation (msiexec bzw. dpkg).
 * Ob danach die installierte Version neuer ist, prueft der CI-Schritt.
 */
object UpdateEndToEndTest {
    private const val STEP_TIMEOUT_MS = 600_000L

    fun run(releaseDir: File, reportFile: File?, currentVersion: String): Int {
        val report = StringBuilder()
        fun log(line: String) {
            report.appendLine(line)
            println(line)
            System.out.flush()
            reportFile?.let { runCatching { it.writeText(report.toString()) } }
        }
        var server: HttpServer? = null
        val work = Files.createTempDirectory("c0re-update").toFile()
        return try {
            val version = File(releaseDir, "version.txt").readText().trim()
            val assets = releaseDir.listFiles { f -> f.isFile && f.name != "version.txt" }.orEmpty().sortedBy { it.name }
            check(assets.isNotEmpty()) { "keine Assets in $releaseDir" }
            server = HttpServer.create(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0)
            val base = "http://127.0.0.1:${server.address.port}"
            server.createContext("/") { ex -> handle(ex, base, version, assets) }
            server.start()
            System.setProperty(DesktopUpdater.API_PROPERTY, base)
            log("server: $base, release v$version, current $currentVersion, assets ${assets.map { it.name }}")

            val graph = AppGraph(File(work, "data"))
            try {
                val updater = DesktopUpdater(graph, currentVersion, installer = ::installNonInteractive)
                log("package kind: ${updater.packageKind}")
                check(updater.packageKind == PackageKind.WINDOWS_MSI || updater.packageKind == PackageKind.LINUX_DEB) {
                    "installiertes Paket nicht erkannt: ${updater.packageKind}"
                }
                updater.check()
                val available = runBlocking {
                    withTimeout(60_000) { updater.state.first { it is UpdateState.Available || it is UpdateState.UpToDate || it is UpdateState.Error } }
                }
                log("check: $available")
                check(available is UpdateState.Available) { "erwartet Available, war $available" }
                check(available.release.version == version) { "falsche Version ${available.release.version}" }

                updater.downloadAndInstall()
                val end = runBlocking {
                    withTimeout(STEP_TIMEOUT_MS) { updater.state.first { it is UpdateState.Installed || it is UpdateState.Error || it is UpdateState.ManualCommand } }
                }
                log("install: $end")
                check(end is UpdateState.Installed) { "Installation fehlgeschlagen: $end" }
            } finally {
                runCatching { graph.close() }
            }
            log("RESULT: OK")
            0
        } catch (t: Throwable) {
            log("FEHLER: $t")
            log("RESULT: FAILED")
            1
        } finally {
            server?.stop(0)
            runCatching { work.deleteRecursively() }
        }
    }

    private fun installNonInteractive(file: File, kind: PackageKind): Int {
        val cmd: List<String> = when (kind) {
            PackageKind.WINDOWS_MSI -> listOf("msiexec", "/i", file.absolutePath, "/passive", "/norestart") +
                (System.getProperty("c0re.msiLog")?.let { listOf("/l*v", it) } ?: emptyList())
            PackageKind.LINUX_DEB -> {
                val root = runCatching { ProcessBuilder("id", "-u").start().inputStream.bufferedReader().readText().trim() == "0" }
                    .getOrDefault(false)
                val dpkg = listOf("dpkg", "-i", file.absolutePath)
                if (root) dpkg else listOf("sudo", "-n") + dpkg
            }
            else -> return -2
        }
        println("installer: ${cmd.joinToString(" ")}")
        val p = ProcessBuilder(cmd).redirectErrorStream(true).start()
        p.inputStream.bufferedReader().forEachLine { println(it) }
        return p.waitFor()
    }

    private fun handle(ex: HttpExchange, base: String, version: String, assets: List<File>) {
        ex.use {
            val path = ex.requestURI.path
            val release = "/repos/klatschanstalt/C0rePlayer/releases/latest"
            when {
                path == release -> {
                    val list = assets.joinToString(",") {
                        """{"name":"${it.name}","browser_download_url":"$base/download/${it.name}","size":${it.length()}}"""
                    }
                    val body = """{"tag_name":"v$version","name":"v$version","body":"E2E","html_url":"$base/","assets":[$list]}"""
                    send(ex, 200, body.toByteArray(), "application/json")
                }
                path.startsWith("/download/") -> {
                    val f = assets.firstOrNull { it.name == path.removePrefix("/download/") }
                    if (f == null) send(ex, 404, ByteArray(0), "text/plain")
                    else {
                        ex.responseHeaders.add("Content-Type", "application/octet-stream")
                        ex.sendResponseHeaders(200, f.length())
                        f.inputStream().use { it.copyTo(ex.responseBody) }
                    }
                }
                else -> send(ex, 404, ByteArray(0), "text/plain")
            }
        }
    }

    private fun send(ex: HttpExchange, code: Int, body: ByteArray, type: String) {
        ex.responseHeaders.add("Content-Type", type)
        ex.sendResponseHeaders(code, if (body.isEmpty()) -1 else body.size.toLong())
        if (body.isNotEmpty()) ex.responseBody.write(body)
    }
}
