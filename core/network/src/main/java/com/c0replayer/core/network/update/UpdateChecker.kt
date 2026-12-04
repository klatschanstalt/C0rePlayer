package com.c0replayer.core.network.update

import com.c0replayer.core.common.AppError
import com.c0replayer.core.common.AppResult
import com.c0replayer.core.common.appRunCatching
import com.c0replayer.core.common.map
import com.c0replayer.core.network.di.NetworkJson
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

data class ReleaseAsset(val name: String, val url: String, val size: Long)

data class AvailableRelease(
    val version: String,
    val tag: String,
    val name: String,
    val notes: String,
    val htmlUrl: String,
    val assets: List<ReleaseAsset>,
) {
    fun asset(name: String): ReleaseAsset? = assets.firstOrNull { it.name == name }
}

@Serializable
internal data class GhAsset(
    val name: String = "",
    @SerialName("browser_download_url") val url: String = "",
    val size: Long = 0,
)

@Serializable
internal data class GhRelease(
    @SerialName("tag_name") val tag: String = "",
    val name: String? = null,
    val body: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GhAsset> = emptyList(),
)

/** Fragt das neueste GitHub-Release (ohne Drafts/Prereleases) ab. Keine Tokens. */
class UpdateChecker internal constructor(
    private val client: OkHttpClient,
    private val json: Json,
    private val apiBase: String,
) {
    @Inject
    constructor(client: OkHttpClient, @NetworkJson json: Json) : this(client, json, DEFAULT_API_BASE)

    suspend fun latest(): AppResult<AvailableRelease> = withContext(Dispatchers.IO) {
        appRunCatching {
            val request = Request.Builder()
                .url("$apiBase/repos/$REPO/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                val body = response.body.string()
                val gh = json.decodeFromString(GhRelease.serializer(), body)
                val version = gh.tag.removePrefix("v")
                if (parse(version) == null) throw IllegalArgumentException("Ungueltiger Tag")
                AvailableRelease(
                    version = version,
                    tag = gh.tag,
                    name = gh.name?.takeIf { it.isNotBlank() } ?: gh.tag,
                    notes = gh.body.orEmpty(),
                    htmlUrl = gh.htmlUrl,
                    assets = gh.assets.map { ReleaseAsset(it.name, it.url, it.size) },
                )
            }
        }
    }

    companion object {
        const val REPO = "klatschanstalt/C0rePlayer"
        const val DEFAULT_API_BASE = "https://api.github.com"

        /** Fuer Desktop-Ende-zu-Ende-Tests: Checker mit eigener API-Basis (nur ueber [localApiBaseOrNull] ermittelt). */
        fun withApiBase(client: OkHttpClient, json: Json, apiBase: String): UpdateChecker =
            UpdateChecker(client, json, apiBase.trimEnd('/'))

        /**
         * Liefert die Basis-URL aus einer Test-Property nur, wenn sie ein http(s)-Ziel auf 127.0.0.1/localhost ist;
         * sonst null (dann gilt der Standard, nur https).
         */
        fun localApiBaseOrNull(value: String?): String? {
            val v = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val url = v.toHttpUrlOrNull() ?: return null
            return if (url.host == "127.0.0.1" || url.host == "localhost") v.trimEnd('/') else null
        }

        private fun parse(v: String): List<Int>? {
            val core = v.trim().removePrefix("v").substringBefore('-').substringBefore('+')
            val parts = core.split('.')
            if (parts.size != 3) return null
            val nums = parts.map { it.toIntOrNull() ?: return null }
            return if (nums.any { it < 0 }) null else nums
        }

        /** Semantischer Vergleich major.minor.patch; Suffixe (z. B. -debug) werden ignoriert; ungueltig -> false. */
        fun isNewer(current: String, candidate: String): Boolean {
            val a = parse(current) ?: return false
            val b = parse(candidate) ?: return false
            for (i in 0..2) if (a[i] != b[i]) return b[i] > a[i]
            return false
        }
    }
}

/** Laedt ein Release-Asset und prueft es gegen die `SHA256SUMS` des Releases. */
class UpdateDownloader @Inject constructor(private val client: OkHttpClient) {

    /** Geprueftes Asset samt SHA-256 (Hex, klein) fuer eine erneute Pruefung vor der Installation. */
    data class VerifiedFile(val file: File, val sha256: String)

    suspend fun download(
        release: AvailableRelease,
        assetName: String,
        target: File,
        requireSignature: Boolean = false,
        onProgress: (downloaded: Long, total: Long) -> Unit = { _, _ -> },
    ): AppResult<File> = downloadVerified(release, assetName, target, requireSignature, onProgress).map { it.file }

    suspend fun downloadVerified(
        release: AvailableRelease,
        assetName: String,
        target: File,
        requireSignature: Boolean = false,
        onProgress: (downloaded: Long, total: Long) -> Unit = { _, _ -> },
    ): AppResult<VerifiedFile> = withContext(Dispatchers.IO) {
        val part = File(target.path + ".part")
        try {
            val asset = release.asset(assetName)
                ?: return@withContext AppResult.Error(AppError.NotFound("Asset fehlt: $assetName"))
            val sums = release.asset(SUMS_NAME)
                ?: return@withContext AppResult.Error(AppError.NotFound("$SUMS_NAME fehlt"))
            if (!isAllowedDownloadUrl(asset.url) || !isAllowedDownloadUrl(sums.url)) {
                return@withContext AppResult.Error(AppError.Validation("Unsichere Download-Adresse (nur https)"))
            }
            val sumsBytes = fetchBytes(sums.url)
            if (requireSignature) {
                val sig = release.asset(SIGNATURE_NAME)
                    ?: return@withContext AppResult.Error(AppError.NotFound("$SIGNATURE_NAME fehlt"))
                if (!isAllowedDownloadUrl(sig.url)) {
                    return@withContext AppResult.Error(AppError.Validation("Unsichere Download-Adresse (nur https)"))
                }
                val armored = String(fetchBytes(sig.url), Charsets.UTF_8)
                if (!OpenPgpVerifier.verifyDetached(sumsBytes, armored)) {
                    return@withContext AppResult.Error(AppError.Validation("Signatur ungültig"))
                }
            }
            val expected = parseSums(String(sumsBytes, Charsets.UTF_8))[assetName]
                ?: return@withContext AppResult.Error(AppError.Validation("Keine Pruefsumme fuer $assetName"))
            target.absoluteFile.parentFile?.mkdirs()
            val digest = MessageDigest.getInstance("SHA-256")
            client.newCall(Request.Builder().url(asset.url).build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                val body = response.body
                val total = body.contentLength().takeIf { it > 0 } ?: asset.size
                var done = 0L
                body.byteStream().use { input ->
                    part.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            digest.update(buf, 0, n)
                            done += n
                            onProgress(done, total)
                        }
                    }
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actual.equals(expected, ignoreCase = true)) {
                part.delete()
                return@withContext AppResult.Error(AppError.Validation("Pruefsumme stimmt nicht ueberein"))
            }
            target.delete()
            if (!part.renameTo(target)) throw IOException("Umbenennen fehlgeschlagen")
            AppResult.Success(VerifiedFile(target, actual.lowercase()))
        } catch (e: kotlinx.coroutines.CancellationException) {
            part.delete()
            throw e
        } catch (e: Throwable) {
            part.delete()
            AppResult.Error(AppError.from(e))
        }
    }

    private fun fetchBytes(url: String): ByteArray =
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            response.body.bytes()
        }

    companion object {
        const val SUMS_NAME = "SHA256SUMS"
        const val SIGNATURE_NAME = "SHA256SUMS.asc"

        /** Updates nur über https; http ausschließlich für lokale Testserver (127.0.0.1/localhost). */
        fun isAllowedDownloadUrl(url: String): Boolean {
            val u = url.toHttpUrlOrNull() ?: return false
            return u.isHttps || u.host == "127.0.0.1" || u.host == "localhost"
        }

        /** Zeilen "<sha256>  <datei>" (optional "*datei" im Binaermodus). */
        fun parseSums(text: String): Map<String, String> = text.lineSequence().mapNotNull { line ->
            val m = Regex("""^([0-9a-fA-F]{64})\s+\*?(.+?)\s*$""").find(line.trim()) ?: return@mapNotNull null
            m.groupValues[2] to m.groupValues[1].lowercase()
        }.toMap()
    }
}
