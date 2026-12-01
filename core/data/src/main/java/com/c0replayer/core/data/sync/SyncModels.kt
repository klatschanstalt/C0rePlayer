package com.c0replayer.core.data.sync

import com.c0replayer.core.data.R
import com.c0replayer.core.common.AppError
import com.c0replayer.core.common.NetworkReason
import com.c0replayer.core.common.crash.SensitiveDataRedactor
import com.c0replayer.core.network.http.InsecureRedirectException

/** Fortschritt eines Quellen-Abgleichs für die Oberfläche. */
sealed interface SyncStatus {
    data object Idle : SyncStatus
    data class Running(val sourceId: Long, val sourceName: String, val phase: SyncPhase, val processed: Int = 0) : SyncStatus
    data class Finished(val sourceId: Long, val report: SyncReport) : SyncStatus

    /** [kind] bestimmt die lokalisierte Meldung ([messageRes]); [detail] ist (bereits geschwärzt) nur bei einigen Arten gesetzt. */
    data class Failed(val sourceId: Long, val kind: SyncFailureKind, val detail: String? = null) : SyncStatus
}

enum class SyncPhase { CONNECTING, CHANNELS, MOVIES, SERIES, EPG, CLEANUP }

/** Typisierte Sync-Fehlerart (keine Freitexte; Anzeige über `strings.xml`, siehe [messageRes]). */
enum class SyncFailureKind {
    CREDENTIALS_MISSING,
    PLEX_TOKEN_MISSING,
    NOT_A_PLAYLIST,
    EMPTY_PLAYLIST_KEPT,
    INSECURE_REDIRECT,
    TOO_MANY_REDIRECTS,
    UNAUTHORIZED,
    NOT_FOUND,
    INVALID_ADDRESS,
    FILE_UNREADABLE,
    EMPTY_RESPONSE,

    /** [SyncStatus.Failed.detail] = HTTP-Statuscode. */
    HTTP_ERROR,
    TIMEOUT,
    UNREACHABLE,

    /** [SyncStatus.Failed.detail] = geschwärzte technische Meldung. */
    NETWORK,
    PARSE,
    OTHER,
    ;

    /** `true`, wenn die Meldung [SyncStatus.Failed.detail] als Argument erwartet. */
    val usesDetail: Boolean get() = this == HTTP_ERROR || this == NETWORK || this == OTHER

    /** String-Ressource (Format: optional `%1$s` = detail) in `:core:data`. */
    fun messageRes(): Int = when (this) {
        CREDENTIALS_MISSING -> R.string.sync_failure_credentials_missing
        PLEX_TOKEN_MISSING -> R.string.sync_failure_plex_token_missing
        NOT_A_PLAYLIST -> R.string.sync_failure_not_a_playlist
        EMPTY_PLAYLIST_KEPT -> R.string.sync_failure_empty_playlist_kept
        INSECURE_REDIRECT -> R.string.sync_failure_insecure_redirect
        TOO_MANY_REDIRECTS -> R.string.sync_failure_too_many_redirects
        UNAUTHORIZED -> R.string.sync_failure_unauthorized
        NOT_FOUND -> R.string.sync_failure_not_found
        INVALID_ADDRESS -> R.string.sync_failure_invalid_address
        FILE_UNREADABLE -> R.string.sync_failure_file_unreadable
        EMPTY_RESPONSE -> R.string.sync_failure_empty_response
        HTTP_ERROR -> R.string.sync_failure_http
        TIMEOUT -> R.string.sync_failure_timeout
        UNREACHABLE -> R.string.sync_failure_unreachable
        NETWORK -> R.string.sync_failure_network
        PARSE -> R.string.sync_failure_parse
        OTHER -> R.string.sync_failure_other
    }

    companion object {
        /** Typ-Code fuer [AppError.Validation]: fehlende Zugangsdaten (kein Anzeigetext). */
        const val CODE_CREDENTIALS_MISSING = "credentials_missing"

        /** Ordnet einen [AppError] zu; liefert zusätzlich das (geschwärzte) Detail. */
        fun of(error: AppError): Pair<SyncFailureKind, String?> = when (error) {
            is AppError.Unauthorized -> UNAUTHORIZED to null
            is AppError.NotFound -> NOT_FOUND to null
            is AppError.Http -> HTTP_ERROR to error.code.toString()
            is AppError.Timeout -> TIMEOUT to null
            is AppError.Parse -> PARSE to null
            is AppError.Validation -> when (error.message) {
                PlaylistPlausibility.NOT_A_PLAYLIST_CODE -> NOT_A_PLAYLIST to null
                PlaylistPlausibility.INVALID_ADDRESS_CODE -> INVALID_ADDRESS to null
                CODE_CREDENTIALS_MISSING -> CREDENTIALS_MISSING to null
                else -> OTHER to SensitiveDataRedactor.redact(error.message)
            }
            is AppError.Network -> when (error.reason) {
                NetworkReason.INSECURE_REDIRECT -> INSECURE_REDIRECT to null
                NetworkReason.TOO_MANY_REDIRECTS -> TOO_MANY_REDIRECTS to null
                null -> NETWORK to SensitiveDataRedactor.redact(error.message)
            }
            else -> OTHER to SensitiveDataRedactor.redact(error.message)
        }

        /** Ordnet eine beliebige Ausnahme zu (Redirect-, Sync- und Playlist-Fehler typisiert, Rest über [HttpStreams.toAppError]). */
        fun of(e: Throwable): Pair<SyncFailureKind, String?> = when (e) {
            is SourceSyncRepository.SyncException -> e.kind to e.detail
            is PlaylistRejectedException -> e.kind to null
            is InsecureRedirectException -> (if (e.reason == NetworkReason.TOO_MANY_REDIRECTS) TOO_MANY_REDIRECTS else INSECURE_REDIRECT) to null
            else -> of(HttpStreams.toAppError(e))
        }
    }
}

/** Bereich einer Teilwarnung (Xtream-Abschnitte). */
enum class SyncArea { LIVE, MOVIES, SERIES }

enum class SyncWarningCode {
    PLAYLIST_NO_HEADER,

    /** [SyncWarning.count] = Anzahl Einträge. */
    UNSANITIZED_ENTRIES,

    /** [SyncWarning.area], [SyncWarning.count]. */
    SKIPPED_ENTRIES,

    /** [SyncWarning.area], [SyncWarning.failure]. */
    AREA_FAILED,
    EMPTY_RESPONSE_KEPT,
    ADDON_NO_CATALOGS,
    ADDON_CATALOGS_PARTIAL,

    /** [SyncWarning.failure]. */
    EPG_FAILED,
}

/** Typisierte Warnung eines Sync-Laufs; die UI erzeugt den lokalisierten Text ([messageRes]). */
data class SyncWarning(
    val code: SyncWarningCode,
    val area: SyncArea? = null,
    val count: Int = 0,
    /** Fehlerart bei [SyncWarningCode.AREA_FAILED]/[SyncWarningCode.EPG_FAILED]; Detail siehe [SyncFailureKind.usesDetail]. */
    val failure: SyncFailureKind? = null,
    val detail: String? = null,
) {
    /** String- bzw. (bei [pluralQuantity] != null) Plurals-Ressource. */
    fun messageRes(): Int = when (code) {
        SyncWarningCode.PLAYLIST_NO_HEADER -> R.string.sync_warning_no_header
        SyncWarningCode.UNSANITIZED_ENTRIES -> R.plurals.sync_warning_unsanitized
        SyncWarningCode.SKIPPED_ENTRIES -> R.plurals.sync_warning_skipped
        SyncWarningCode.AREA_FAILED -> R.string.sync_warning_area_failed
        SyncWarningCode.EMPTY_RESPONSE_KEPT -> R.string.sync_warning_empty_kept
        SyncWarningCode.ADDON_NO_CATALOGS -> R.string.sync_warning_addon_no_catalogs
        SyncWarningCode.ADDON_CATALOGS_PARTIAL -> R.string.sync_warning_addon_partial
        SyncWarningCode.EPG_FAILED -> R.string.sync_warning_epg_failed
    }

    /** Format-Argumente fuer [messageRes]; [areaLabel] = Bereichsname aus [areaRes], [failureLabel] = lokalisierter Text zu [failure]. */
    fun formatArgs(areaLabel: String?, failureLabel: String?): Array<Any> = when (code) {
        SyncWarningCode.UNSANITIZED_ENTRIES -> arrayOf(count)
        SyncWarningCode.SKIPPED_ENTRIES -> arrayOf(areaLabel.orEmpty(), count)
        SyncWarningCode.AREA_FAILED -> arrayOf(areaLabel.orEmpty(), failureLabel.orEmpty())
        SyncWarningCode.EPG_FAILED -> arrayOf(failureLabel.orEmpty())
        else -> emptyArray()
    }

    /** Mengenangabe fuer `plurals`-Ressourcen (nur bei Codes mit Zaehler), sonst `null` (dann `string`-Ressource). */
    fun pluralQuantity(): Int? = when (code) {
        SyncWarningCode.UNSANITIZED_ENTRIES, SyncWarningCode.SKIPPED_ENTRIES -> count
        else -> null
    }

    /** Ressource des Bereichsnamens (nur bei [area] != null). */
    fun areaRes(): Int? = when (area) {
        SyncArea.LIVE -> R.string.sync_area_live
        SyncArea.MOVIES -> R.string.sync_area_movies
        SyncArea.SERIES -> R.string.sync_area_series
        null -> null
    }
}

data class SyncReport(
    val channels: Int = 0,
    val movies: Int = 0,
    val series: Int = 0,
    val programs: Int = 0,
    val categories: Int = 0,
    val warnings: List<SyncWarning> = emptyList(),
    val skipped: Int = 0,
    val failed: Int = 0,
    val duplicates: Int = 0,
)
