package com.c0replayer.core.network.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Prüft gegen eine mit echtem GnuPG erzeugte Detached-Signatur (Testschlüssel, nur für diesen Test). */
class OpenPgpRealGpgTest {
    private fun res(name: String): ByteArray =
        requireNotNull(javaClass.getResourceAsStream("/update/$name")) { name }.use { it.readBytes() }

    private val data = res("test-SHA256SUMS")
    private val signature = String(res("test-SHA256SUMS.asc"))
    private val key = String(res("test-key.asc"))
    private val fingerprint = String(res("test-key.fpr")).trim()

    @Test
    fun acceptsRealGpgSignature() {
        assertTrue(OpenPgpVerifier.verifyDetached(data, signature, key, fingerprint))
    }

    @Test
    fun rejectsTamperedData() {
        val tampered = data.copyOf().also { it[0] = (it[0] + 1).toByte() }
        assertFalse(OpenPgpVerifier.verifyDetached(tampered, signature, key, fingerprint))
    }

    @Test
    fun rejectsSignatureAgainstEmbeddedReleaseKey() {
        // Die Testsignatur stammt nicht vom Release-Schlüssel und darf deshalb nicht akzeptiert werden.
        assertFalse(OpenPgpVerifier.verifyDetached(data, signature))
    }
}
