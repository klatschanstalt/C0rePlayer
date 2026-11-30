package com.c0replayer.core.data.transfer

import com.c0replayer.core.data.backup.BackupCrypto
import com.c0replayer.core.data.backup.BackupException
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceCredentials
import com.c0replayer.core.model.SourceType
import java.net.URI
import java.security.SecureRandom
import java.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * QR-Übertragung einer Quelle (rein lokal, ohne Netzwerk/Google-Dienste).
 *
 * Text im QR: `C0RP-SRC1P:<base64url(JSON)>` (ohne Zugangsdaten) oder `C0RP-SRC1E:<base64url(BackupCrypto)>`
 * (mit Benutzername, vollständiger URL und Zugangsdaten, AES-GCM mit Schlüssel aus einem kurzen Einmal-Code).
 * Ohne Zugangsdaten werden Benutzername sowie Query/Userinfo der URL weggelassen.
 */
object SourceTransfer {
    private const val PREFIX_PLAIN = "C0RP-SRC1P:"
    private const val PREFIX_ENCRYPTED = "C0RP-SRC1E:"
    private const val MAX_TEXT_LENGTH = 8_000
    private const val MAX_NAME = 100
    private const val MAX_UA = 200
    private const val CODE_LENGTH = 12
    private const val CODE_ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
    private const val MAX_EPG_OFFSET = 24 * 60

    enum class Kind { INVALID, PLAIN, ENCRYPTED }

    data class Transferred(val source: SourceConfig, val credentials: SourceCredentials?)

    sealed interface DecodeResult {
        data class Success(val transferred: Transferred) : DecodeResult
        data object WrongCode : DecodeResult
        data object Invalid : DecodeResult
    }

    @Serializable
    private data class Payload(
        val v: Int = 1,
        val name: String,
        val type: SourceType,
        val url: String,
        val username: String? = null,
        val epgUrl: String? = null,
        val userAgent: String? = null,
        val epgOffsetMinutes: Int = 0,
        val credentials: SourceCredentials? = null,
    )

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** Zufälliger Einmal-Code aus [CODE_LENGTH] Zeichen (Crockford-Base32 ohne I/L/O/U), ca. 60 Bit. */
    fun newCode(random: SecureRandom = SecureRandom()): String =
        buildString { repeat(CODE_LENGTH) { append(CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)]) } }

    /** Anzeige gruppiert: XXXX-XXXX-XXXX. */
    fun formatCode(code: String): String = code.chunked(4).joinToString("-")

    /**
     * Entfernt Leerzeichen/Bindestriche, wandelt in Großbuchstaben und löst Crockford-Verwechslungen
     * auf (O->0, I/L->1), damit "abcd-efgh jkmn" akzeptiert wird.
     */
    fun normalizeCode(input: String): String = input.uppercase().filter { it.isLetterOrDigit() }.map {
        when (it) {
            'O' -> '0'
            'I', 'L' -> '1'
            else -> it
        }
    }.joinToString("")

    fun kindOf(text: String): Kind = when {
        text.length > MAX_TEXT_LENGTH -> Kind.INVALID
        text.startsWith(PREFIX_PLAIN) -> Kind.PLAIN
        text.startsWith(PREFIX_ENCRYPTED) -> Kind.ENCRYPTED
        else -> Kind.INVALID
    }

    /**
     * @param includeCredentials true = verschlüsselt mit [code] (Pflicht), inkl. Benutzername/Zugangsdaten.
     * @throws IllegalArgumentException wenn verschlüsselt werden soll, aber [code] leer ist.
     */
    fun encode(
        source: SourceConfig,
        credentials: SourceCredentials?,
        includeCredentials: Boolean,
        code: CharArray? = null,
    ): String {
        val payload = if (includeCredentials) {
            require(code != null && code.isNotEmpty()) { "Code required for encrypted transfer" }
            Payload(
                name = source.name, type = source.type, url = source.url, username = source.username,
                epgUrl = source.epgUrl, userAgent = source.userAgent, epgOffsetMinutes = source.epgOffsetMinutes,
                credentials = credentials,
            )
        } else {
            Payload(
                name = source.name, type = source.type, url = stripSecrets(source.url),
                epgUrl = source.epgUrl?.let(::stripSecrets), userAgent = source.userAgent,
                epgOffsetMinutes = source.epgOffsetMinutes,
            )
        }
        val bytes = json.encodeToString(Payload.serializer(), payload).toByteArray(Charsets.UTF_8)
        return if (includeCredentials) {
            PREFIX_ENCRYPTED + b64(BackupCrypto.encrypt(bytes, code!!))
        } else {
            PREFIX_PLAIN + b64(bytes)
        }
    }

    fun decode(text: String, code: CharArray? = null): DecodeResult {
        val bytes = try {
            when (kindOf(text)) {
                Kind.INVALID -> return DecodeResult.Invalid
                Kind.PLAIN -> unb64(text.removePrefix(PREFIX_PLAIN))
                Kind.ENCRYPTED -> {
                    if (code == null || code.isEmpty()) return DecodeResult.WrongCode
                    BackupCrypto.decrypt(unb64(text.removePrefix(PREFIX_ENCRYPTED)), code)
                }
            }
        } catch (_: BackupException.WrongPasswordOrCorrupt) {
            return DecodeResult.WrongCode
        } catch (_: BackupException) {
            return DecodeResult.Invalid
        } catch (_: IllegalArgumentException) {
            return DecodeResult.Invalid
        }
        val payload = try {
            json.decodeFromString(Payload.serializer(), String(bytes, Charsets.UTF_8))
        } catch (_: Exception) {
            return DecodeResult.Invalid
        }
        return sanitize(payload)?.let { DecodeResult.Success(it) } ?: DecodeResult.Invalid
    }

    private fun sanitize(p: Payload): Transferred? {
        if (p.v != 1) return null
        val name = p.name.trim().take(MAX_NAME)
        val url = p.url.trim()
        if (name.isEmpty() || !isHttpUrl(url)) return null
        val source = SourceConfig(
            name = name,
            type = p.type,
            url = url,
            username = p.username?.trim()?.ifEmpty { null },
            epgUrl = p.epgUrl?.trim()?.takeIf { isHttpUrl(it) },
            userAgent = p.userAgent?.trim()?.take(MAX_UA)?.ifEmpty { null },
            epgOffsetMinutes = p.epgOffsetMinutes.coerceIn(-MAX_EPG_OFFSET, MAX_EPG_OFFSET),
        )
        return Transferred(source, p.credentials)
    }

    private fun isHttpUrl(url: String): Boolean {
        val lower = url.lowercase()
        return (lower.startsWith("http://") || lower.startsWith("https://")) && lower.length > "https://".length &&
            url.none { it.isWhitespace() }
    }

    /** Entfernt Userinfo, Query und Fragment (können Passwörter/Token enthalten). */
    fun stripSecrets(url: String): String = try {
        val uri = URI(url)
        if (uri.host == null) {
            url.substringBefore('?').substringBefore('#')
        } else {
            URI(uri.scheme, null, uri.host, uri.port, uri.path, null, null).toString()
        }
    } catch (_: Exception) {
        url.substringBefore('?').substringBefore('#')
    }

    private fun b64(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    private fun unb64(text: String): ByteArray = Base64.getUrlDecoder().decode(text)
}
