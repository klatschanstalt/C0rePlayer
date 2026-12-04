package com.c0replayer.core.network.update

import java.math.BigInteger
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.RSAPublicKeySpec
import java.util.Base64

/**
 * Minimale OpenPGP-Pruefung (reine JDK-Implementierung): detached, ASCII-armored v4-Signatur
 * (Typ 0x00) mit RSA und SHA-256/SHA-512 gegen einen eingebetteten oeffentlichen Schluessel.
 */
object OpenPgpVerifier {
    const val EMBEDDED_FINGERPRINT = "FF840C31127D19B79FA58540AA680D5E0E4B9FF5"

    /** Prueft [armoredSignature] ueber [data] mit dem eingebetteten Archiv-Schluessel. */
    fun verifyDetached(data: ByteArray, armoredSignature: String): Boolean =
        verifyDetached(data, armoredSignature, EMBEDDED_KEY_ARMOR, EMBEDDED_FINGERPRINT)

    internal class PublicKey(val modulus: BigInteger, val exponent: BigInteger, val fingerprint: ByteArray) {
        val fingerprintHex: String get() = fingerprint.toHex()
        val keyId: ByteArray get() = fingerprint.copyOfRange(12, 20)
    }

    internal fun verifyDetached(
        data: ByteArray,
        armoredSignature: String,
        armoredKey: String,
        expectedFingerprintHex: String,
    ): Boolean = runCatching {
        val key = parsePublicKey(dearmor(armoredKey)) ?: return false
        if (!key.fingerprintHex.equals(expectedFingerprintHex, ignoreCase = true)) return false
        val sigPacket = readPackets(dearmor(armoredSignature)).firstOrNull { it.first == TAG_SIGNATURE }?.second
            ?: return false
        verify(data, sigPacket, key)
    }.getOrDefault(false)

    internal fun parsePublicKey(binary: ByteArray): PublicKey? {
        val body = readPackets(binary).firstOrNull { it.first == TAG_PUBLIC_KEY }?.second ?: return null
        if (body.size < 6 || body[0].toInt() != 4 || body[5].toInt() != 1) return null
        var pos = 6
        val (n, p1) = readMpi(body, pos); pos = p1
        val (e, _) = readMpi(body, pos)
        val sha = MessageDigest.getInstance("SHA-1")
        sha.update(0x99.toByte())
        sha.update((body.size shr 8).toByte())
        sha.update(body.size.toByte())
        sha.update(body)
        return PublicKey(n, e, sha.digest())
    }

    private fun verify(data: ByteArray, p: ByteArray, key: PublicKey): Boolean {
        if (p.size < 10 || p[0].toInt() != 4) return false
        val type = p[1].toInt() and 0xFF
        val pkAlgo = p[2].toInt() and 0xFF
        val hashAlgo = p[3].toInt() and 0xFF
        if (type != 0x00 || pkAlgo != 1) return false
        val (digestName, jcaName) = when (hashAlgo) {
            8 -> "SHA-256" to "SHA256withRSA"
            10 -> "SHA-512" to "SHA512withRSA"
            else -> return false
        }
        val hashedLen = u16(p, 4)
        if (6 + hashedLen + 2 > p.size) return false
        val hashedEnd = 6 + hashedLen
        val unhashedLen = u16(p, hashedEnd)
        val afterUnhashed = hashedEnd + 2 + unhashedLen
        if (afterUnhashed + 2 > p.size) return false
        val left16 = p.copyOfRange(afterUnhashed, afterUnhashed + 2)
        val (sigInt, _) = readMpi(p, afterUnhashed + 2)

        if (!issuerMatches(p.copyOfRange(6, hashedEnd), p.copyOfRange(hashedEnd + 2, hashedEnd + 2 + unhashedLen), key)) {
            return false
        }

        val md = MessageDigest.getInstance(digestName)
        md.update(data)
        md.update(p, 0, hashedEnd)
        md.update(byteArrayOf(0x04, 0xFF.toByte()))
        val len = hashedEnd.toLong()
        md.update(byteArrayOf((len shr 24).toByte(), (len shr 16).toByte(), (len shr 8).toByte(), len.toByte()))
        val digest = md.digest()
        if (digest[0] != left16[0] || digest[1] != left16[1]) return false

        val k = (key.modulus.bitLength() + 7) / 8
        var sig = sigInt.toByteArray()
        if (sig.size > k) sig = sig.copyOfRange(sig.size - k, sig.size)
        if (sig.size < k) sig = ByteArray(k - sig.size) + sig

        val pub = KeyFactory.getInstance("RSA").generatePublic(RSAPublicKeySpec(key.modulus, key.exponent))
        val verifier = Signature.getInstance(jcaName)
        verifier.initVerify(pub)
        verifier.update(data)
        verifier.update(p, 0, hashedEnd)
        verifier.update(byteArrayOf(0x04, 0xFF.toByte()))
        verifier.update(byteArrayOf((len shr 24).toByte(), (len shr 16).toByte(), (len shr 8).toByte(), len.toByte()))
        return verifier.verify(sig)
    }

    /** Aussteller muss der erwartete Schluessel sein (Fingerprint bevorzugt, sonst Key-ID). */
    private fun issuerMatches(hashed: ByteArray, unhashed: ByteArray, key: PublicKey): Boolean {
        var fpSeen = false
        var fpOk = false
        var idOk = false
        for ((type, d) in subpackets(hashed) + subpackets(unhashed)) {
            if (type == 33 && d.size == 21 && d[0].toInt() == 4) {
                fpSeen = true
                if (d.copyOfRange(1, 21).contentEquals(key.fingerprint)) fpOk = true else return false
            } else if (type == 16 && d.size == 8) {
                if (d.contentEquals(key.keyId)) idOk = true else return false
            }
        }
        return if (fpSeen) fpOk else idOk
    }

    private fun subpackets(b: ByteArray): List<Pair<Int, ByteArray>> {
        val out = ArrayList<Pair<Int, ByteArray>>()
        var i = 0
        while (i < b.size) {
            val f = b[i].toInt() and 0xFF
            val len: Int
            when {
                f < 192 -> { len = f; i += 1 }
                f < 255 -> { if (i + 1 >= b.size) break; len = ((f - 192) shl 8) + (b[i + 1].toInt() and 0xFF) + 192; i += 2 }
                else -> { if (i + 4 >= b.size) break; len = u32(b, i + 1); i += 5 }
            }
            if (len < 1 || i + len > b.size) break
            out += (b[i].toInt() and 0x7F) to b.copyOfRange(i + 1, i + len)
            i += len
        }
        return out
    }

    /** Liefert (Tag, Paketkoerper) fuer alle Pakete; alte und neue Headerformate, keine Partial-Laengen. */
    private fun readPackets(b: ByteArray): List<Pair<Int, ByteArray>> {
        val out = ArrayList<Pair<Int, ByteArray>>()
        var i = 0
        while (i < b.size) {
            val h = b[i].toInt() and 0xFF
            require(h and 0x80 != 0) { "Kein OpenPGP-Paket" }
            i++
            val tag: Int
            val len: Int
            if (h and 0x40 != 0) {
                tag = h and 0x3F
                val f = b[i].toInt() and 0xFF
                when {
                    f < 192 -> { len = f; i += 1 }
                    f < 224 -> { len = ((f - 192) shl 8) + (b[i + 1].toInt() and 0xFF) + 192; i += 2 }
                    f == 255 -> { len = u32(b, i + 1); i += 5 }
                    else -> throw IllegalArgumentException("Partial-Laenge nicht unterstuetzt")
                }
            } else {
                tag = (h shr 2) and 0x0F
                when (h and 3) {
                    0 -> { len = b[i].toInt() and 0xFF; i += 1 }
                    1 -> { len = u16(b, i); i += 2 }
                    2 -> { len = u32(b, i); i += 4 }
                    else -> { len = b.size - i }
                }
            }
            require(len >= 0 && i + len <= b.size) { "Paketlaenge ungueltig" }
            out += tag to b.copyOfRange(i, i + len)
            i += len
        }
        return out
    }

    private fun readMpi(b: ByteArray, pos: Int): Pair<BigInteger, Int> {
        val bits = u16(b, pos)
        val n = (bits + 7) / 8
        require(pos + 2 + n <= b.size) { "MPI ungueltig" }
        return BigInteger(1, b.copyOfRange(pos + 2, pos + 2 + n)) to (pos + 2 + n)
    }

    private fun u16(b: ByteArray, i: Int) = ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)
    private fun u32(b: ByteArray, i: Int): Int {
        val v = (u16(b, i).toLong() shl 16) or u16(b, i + 2).toLong()
        require(v <= Int.MAX_VALUE) { "Laenge zu gross" }
        return v.toInt()
    }
    private fun ByteArray.toHex() = joinToString("") { "%02X".format(it) }

    /** ASCII-Armor -> Binaer; ein vorhandener CRC24 muss stimmen. */
    internal fun dearmor(armored: String): ByteArray {
        val lines = armored.lines().map { it.trim() }
        val begin = lines.indexOfFirst { it.startsWith("-----BEGIN PGP ") }
        val end = lines.indexOfFirst { it.startsWith("-----END PGP ") }
        require(begin >= 0 && end > begin) { "Armor fehlt" }
        var i = begin + 1
        while (i < end && lines[i].isNotEmpty()) i++ // Header bis Leerzeile
        val b64 = StringBuilder()
        var crc: String? = null
        for (j in i + 1 until end) {
            val l = lines[j]
            if (l.startsWith("=")) crc = l.substring(1) else b64.append(l)
        }
        val bin = Base64.getDecoder().decode(b64.toString())
        if (crc != null) {
            val c = Base64.getDecoder().decode(crc)
            require(c.size == 3) { "CRC ungueltig" }
            val expected = (c[0].toInt() and 0xFF shl 16) or (c[1].toInt() and 0xFF shl 8) or (c[2].toInt() and 0xFF)
            require(crc24(bin) == expected) { "CRC24 stimmt nicht" }
        }
        return bin
    }

    internal fun crc24(data: ByteArray): Int {
        var crc = 0xB704CE
        for (byte in data) {
            crc = crc xor ((byte.toInt() and 0xFF) shl 16)
            repeat(8) {
                crc = crc shl 1
                if (crc and 0x1000000 != 0) crc = crc xor 0x1864CFB
            }
        }
        return crc and 0xFFFFFF
    }

    private const val TAG_SIGNATURE = 2
    private const val TAG_PUBLIC_KEY = 6

    internal val EMBEDDED_KEY_ARMOR: String = """
-----BEGIN PGP PUBLIC KEY BLOCK-----

mQINBGsSDoABEACvtstHkFAbp8ueHJlPspi4M6S73H/TR53YSaQfqevqG2X8QVZ/
/+NpyLPrYPDyiUZMH9GZAAEujGDWmmYvr/HRT63Jnwu9xiFFvsf9i8GHM9xQ7LXd
i9XxUDseje4PSHGMZvOGzxF5gtPx3vnV9QJDkbOjutOTubOdP3Tw0/IP52hecmsl
XeIczIQroLoPUwoYz4S/AOc5jlrIE9nttqDcoq3zN2l4hZZ3cDEuFtulHjw0W5i0
a1A3BwIZAojcqMFxvmde7pnwi3mky0ZzkxXe9KPOImvAgcZtRGqqVRf6pnPx3rmq
SyBsq6Fxp6iDlOSbU7aWTXpUwiQXimnPvlTt999uQVLEvoL1MWJHODN0S5aZNGpp
4TMywGRfzvm/w3kXDCmjpJQm7YvR4WpWbUEuGBbqGXkkQtxf0cljz6yK57XrZ4VC
b5JoluCZe0OQA47pdFS9jjeMnBbsiaQMaXIAfahFtAAQdIg3X5af50AFzpyZpZsZ
vGUo3x+yD/PfJLCfZs0/jySgWCkd8cp/8HHtJ7etbsWp5lt5MV75/QI1KsrOHcBb
MHJCEiIeYFR4oNi4JZD2iDlvi2V6Rznr3l4I2aZ36eWTNd0MH8ZyWLXirsJUY89z
uzukuJveFDlNyCACWtyQa6Y/pZisDTUutoC0mSVVKmx8xlMMALD8v219hwARAQAB
tCtDMHJlUGxheWVyIExpbnV4IFBhY2thZ2VzIDxub3JlcGx5QGMwcmUucHc+iQJU
BBMBCgA+FiEE/4QMMRJ9GbefpYVAqmgNXg5Ln/UFAmsSDoACGwMFCQlmAYAFCwkI
BwIGFQoJCAsCBBYCAwECHgECF4AACgkQqmgNXg5Ln/XjFBAAhCuzYsNF3CLwRHYn
DeL3ggGfodk0v67t3XmPEx0RJTHjVzXbdEuRdlNUJEFy2zIS2o9iB7eu0ujFr3K3
ZAC1LIozNAHXb4NKrv9gNftAu93isym959T8B6X+RwHwqvLcu9uY+h1lcQoK090v
rqrrmsnuky3/A3HhVzHVGZjvAcd3YBJMzhRehzAY01hT0mXUi3i5rHgk6qu179WO
GBE4sgiTEQwQtFWMbW1PmhIIJmIdYOhE492GX42dQRJCtNm6fKi8pBFRmgJPWWHh
TOw8A33XM31H+NWFrgbVJg5area3hJU5UwRHcPZXS7s/KMGz9m71rucZUtWU3nkc
ifKDP65phJ2zDAosy20xl5V06hpCEthS0vohScdb9t3B0OQ3MpRCrLFF+64tM3N0
Jdm6iGFymUNj8tgdmGfntM1HpE4t8plDv7cj4/CJuTOL0LuMEqFNl4FFUSt7Zu/m
oB70lQDGRfc/m4IfWkTm2pTkSd6tFQq5Nlz0ahCQINIf6rQr/MdqZBxOAXHJzp6B
WQ6nr98w1VvuvxLjaqwRQkgdHknMdbNVmbxHBk4gCL6gwhIKhNEXiHNnsPwMT7Rb
pFNMTaDjzo3ZKr7tbjs+JtxTw9SusE6fXNiVB4DiI56flL/YKRgAVJJUt7njRggF
/Qb8wNbW/OX7wUFPNH5tyhiqT7A=
=mu4Q
-----END PGP PUBLIC KEY BLOCK-----
""".trimIndent()
}
