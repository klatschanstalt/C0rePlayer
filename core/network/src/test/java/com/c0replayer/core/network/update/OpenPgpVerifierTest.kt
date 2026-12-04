package com.c0replayer.core.network.update

import com.google.common.truth.Truth.assertThat
import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import org.junit.Test

class OpenPgpVerifierTest {
    private val data = "abc  C0rePlayer.deb\n".toByteArray()

    private fun newPair(): KeyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

    private fun mpi(v: BigInteger): ByteArray {
        val b = v.toByteArray().let { if (it.size > 1 && it[0].toInt() == 0) it.copyOfRange(1, it.size) else it }
        val bits = v.bitLength()
        return byteArrayOf((bits shr 8).toByte(), bits.toByte()) + b
    }

    private fun keyBody(pub: RSAPublicKey): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(4, 0, 0, 0, 1, 1))
        out.write(mpi(pub.modulus))
        out.write(mpi(pub.publicExponent))
        return out.toByteArray()
    }

    private fun newPacket(tag: Int, body: ByteArray): ByteArray {
        require(body.size < 8384)
        val header = if (body.size < 192) byteArrayOf((0xC0 or tag).toByte(), body.size.toByte())
        else {
            val l = body.size - 192
            byteArrayOf((0xC0 or tag).toByte(), (l shr 8).plus(192).toByte(), l.toByte())
        }
        return header + body
    }

    /** Alter Header (Laenge 2 Byte) fuer das Signaturpaket. */
    private fun oldPacket(tag: Int, body: ByteArray) =
        byteArrayOf((0x80 or (tag shl 2) or 1).toByte(), (body.size shr 8).toByte(), body.size.toByte()) + body

    private fun fingerprint(body: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-1")
        md.update(0x99.toByte()); md.update((body.size shr 8).toByte()); md.update(body.size.toByte()); md.update(body)
        return md.digest()
    }

    private fun armor(type: String, bin: ByteArray, crcOverride: Int? = null): String {
        val crc = crcOverride ?: OpenPgpVerifier.crc24(bin)
        val crcB = byteArrayOf((crc shr 16).toByte(), (crc shr 8).toByte(), crc.toByte())
        val body = Base64.getEncoder().encodeToString(bin).chunked(64).joinToString("\n")
        return "-----BEGIN PGP $type-----\n\n$body\n=${Base64.getEncoder().encodeToString(crcB)}\n-----END PGP $type-----\n"
    }

    private fun signature(pair: KeyPair, signedData: ByteArray, fp: ByteArray, hashAlgo: Int = 10): ByteArray {
        val sub = ByteArrayOutputStream()
        sub.write(byteArrayOf(22, 33, 4)); sub.write(fp) // Issuer-Fingerprint
        val hashedSubs = sub.toByteArray()
        val unhashed = byteArrayOf(9, 16) + fp.copyOfRange(12, 20)
        val hashed = byteArrayOf(4, 0, 1, hashAlgo.toByte(), (hashedSubs.size shr 8).toByte(), hashedSubs.size.toByte()) + hashedSubs
        val n = hashed.size
        val trailer = byteArrayOf(4, 0xFF.toByte(), (n shr 24).toByte(), (n shr 16).toByte(), (n shr 8).toByte(), n.toByte())
        val jca = if (hashAlgo == 10) "SHA512withRSA" else "SHA256withRSA"
        val s = Signature.getInstance(jca)
        s.initSign(pair.private)
        s.update(signedData); s.update(hashed); s.update(trailer)
        val sig = s.sign()
        val md = MessageDigest.getInstance(if (hashAlgo == 10) "SHA-512" else "SHA-256")
        md.update(signedData); md.update(hashed); md.update(trailer)
        val left = md.digest().copyOfRange(0, 2)
        return hashed + byteArrayOf((unhashed.size shr 8).toByte(), unhashed.size.toByte()) + unhashed + left + mpi(BigInteger(1, sig))
    }

    private class Fixture(val keyArmor: String, val fpHex: String, val pair: KeyPair, val fp: ByteArray)

    private fun fixture(): Fixture {
        val pair = newPair()
        val body = keyBody(pair.public as RSAPublicKey)
        val fp = fingerprint(body)
        val armor = armor("PUBLIC KEY BLOCK", newPacket(6, body))
        return Fixture(armor, fp.joinToString("") { "%02X".format(it) }, pair, fp)
    }

    private fun sigArmor(f: Fixture, d: ByteArray, hashAlgo: Int = 10, old: Boolean = false): String {
        val body = signature(f.pair, d, f.fp, hashAlgo)
        return armor("SIGNATURE", if (old) oldPacket(2, body) else newPacket(2, body))
    }

    @Test fun validSignatureSha512() {
        val f = fixture()
        assertThat(OpenPgpVerifier.verifyDetached(data, sigArmor(f, data), f.keyArmor, f.fpHex)).isTrue()
    }

    @Test fun validSignatureSha256OldHeader() {
        val f = fixture()
        assertThat(OpenPgpVerifier.verifyDetached(data, sigArmor(f, data, 8, old = true), f.keyArmor, f.fpHex)).isTrue()
    }

    @Test fun tamperedDataFails() {
        val f = fixture()
        val sig = sigArmor(f, data)
        assertThat(OpenPgpVerifier.verifyDetached(data + 1, sig, f.keyArmor, f.fpHex)).isFalse()
    }

    @Test fun wrongKeyFails() {
        val f = fixture()
        val other = fixture()
        // Signatur des anderen Schluessels gegen den erwarteten Schluessel f
        assertThat(OpenPgpVerifier.verifyDetached(data, sigArmor(other, data), f.keyArmor, f.fpHex)).isFalse()
    }

    @Test fun wrongExpectedFingerprintFails() {
        val f = fixture()
        assertThat(
            OpenPgpVerifier.verifyDetached(data, sigArmor(f, data), f.keyArmor, "FF840C31127D19B79FA58540AA680D5E0E4B9FF5"),
        ).isFalse()
    }

    @Test fun brokenCrcFails() {
        val f = fixture()
        val body = signature(f.pair, data, f.fp)
        val bad = armor("SIGNATURE", newPacket(2, body), crcOverride = 0x123456)
        assertThat(OpenPgpVerifier.verifyDetached(data, bad, f.keyArmor, f.fpHex)).isFalse()
    }

    @Test fun garbageFails() {
        assertThat(OpenPgpVerifier.verifyDetached(data, "kein pgp")).isFalse()
    }

    @Test fun embeddedKeyHasExpectedFingerprint() {
        val key = OpenPgpVerifier.parsePublicKey(OpenPgpVerifier.dearmor(OpenPgpVerifier.EMBEDDED_KEY_ARMOR))
        assertThat(key).isNotNull()
        assertThat(key!!.fingerprintHex).isEqualTo("FF840C31127D19B79FA58540AA680D5E0E4B9FF5")
        assertThat(key.modulus.bitLength()).isEqualTo(4096)
    }
}
