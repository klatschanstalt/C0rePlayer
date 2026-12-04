package com.c0replayer.core.network.update

import com.c0replayer.core.common.AppResult
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Test

class UpdateCheckerTest {
    @Test fun isNewerCases() {
        assertThat(UpdateChecker.isNewer("2.11.1", "2.12.0")).isTrue()
        assertThat(UpdateChecker.isNewer("2.11.1", "2.11.1")).isFalse()
        assertThat(UpdateChecker.isNewer("2.11.1", "2.9.9")).isFalse()
        assertThat(UpdateChecker.isNewer("2.11.1-debug", "v2.11.2")).isTrue()
        assertThat(UpdateChecker.isNewer("2.11.1", "abc")).isFalse()
        assertThat(UpdateChecker.isNewer("x", "2.0.0")).isFalse()
    }

    @Test fun latestParsesRelease() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(
                MockResponse().setBody(
                    """{"tag_name":"v2.12.0","name":"Neu","body":"Notizen","html_url":"https://x/r",
                    "assets":[{"name":"a.apk","browser_download_url":"https://x/a.apk","size":5}],"extra":1}""",
                ),
            )
            val checker = UpdateChecker(OkHttpClient(), Json { ignoreUnknownKeys = true }, server.url("/").toString().trimEnd('/'))
            val r = (checker.latest() as AppResult.Success).data
            assertThat(r.version).isEqualTo("2.12.0")
            assertThat(r.tag).isEqualTo("v2.12.0")
            assertThat(r.asset("a.apk")?.size).isEqualTo(5L)
            assertThat(server.takeRequest().path).isEqualTo("/repos/klatschanstalt/C0rePlayer/releases/latest")
        }
    }

    @Test fun latestHttpErrorIsError() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(404))
            val checker = UpdateChecker(OkHttpClient(), Json, server.url("/").toString().trimEnd('/'))
            assertThat(checker.latest()).isInstanceOf(AppResult.Error::class.java)
        }
    }

    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    private fun release(server: MockServerHolder) = AvailableRelease(
        "2.12.0", "v2.12.0", "n", "", "",
        listOf(
            ReleaseAsset("SHA256SUMS", server.url("/sums"), 0),
            ReleaseAsset("f.bin", server.url("/f.bin"), 0),
        ),
    )

    private class MockServerHolder(val s: MockWebServer) {
        fun url(p: String) = s.url(p).toString()
    }

    private fun run(sumHash: String, content: ByteArray): Pair<AppResult<File>, File> {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("$sumHash  f.bin\n"))
        server.enqueue(MockResponse().setBody(okio.Buffer().write(content)))
        server.start()
        try {
            val target = File.createTempFile("upd", ".bin").also { it.delete() }
            val res = runBlocking { UpdateDownloader(OkHttpClient()).download(release(MockServerHolder(server)), "f.bin", target) }
            return res to target
        } finally {
            server.shutdown()
        }
    }

    @Test fun downloadWithCorrectChecksum() {
        val data = "hallo".toByteArray()
        val (res, target) = run(sha(data), data)
        assertThat(res).isInstanceOf(AppResult.Success::class.java)
        assertThat(target.readBytes()).isEqualTo(data)
        target.delete()
    }

    @Test fun downloadWithWrongChecksumFails() {
        val (res, target) = run(sha("anders".toByteArray()), "hallo".toByteArray())
        assertThat(res).isInstanceOf(AppResult.Error::class.java)
        assertThat(target.exists()).isFalse()
        assertThat(File(target.path + ".part").exists()).isFalse()
    }
}

class UpdateDownloadUrlPolicyTest {
    @org.junit.Test
    fun onlyHttpsOrLocalhost() {
        org.junit.Assert.assertTrue(UpdateDownloader.isAllowedDownloadUrl("https://github.com/x/releases/download/v1/a.apk"))
        org.junit.Assert.assertTrue(UpdateDownloader.isAllowedDownloadUrl("http://127.0.0.1:8080/a.apk"))
        org.junit.Assert.assertFalse(UpdateDownloader.isAllowedDownloadUrl("http://example.com/a.apk"))
        org.junit.Assert.assertFalse(UpdateDownloader.isAllowedDownloadUrl("http://127.0.0.1.evil.com/a.apk"))
        org.junit.Assert.assertFalse(UpdateDownloader.isAllowedDownloadUrl("ftp://github.com/a.apk"))
    }
}
