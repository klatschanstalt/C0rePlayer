package com.c0replayer.feature.settings.update

import java.util.concurrent.TimeUnit

/** Reine Entscheidungslogik des In-App-Updaters (JVM-testbar). */
object UpdatePolicy {
    /** Installer-Pakete bekannter Stores: Dort aktualisiert der Store, der Updater bleibt aus. */
    val STORE_INSTALLERS: Set<String> = setOf(
        "com.android.vending",
        "org.fdroid.fdroid",
        "org.fdroid.basic",
        "com.looker.droidify",
        "com.machiav3lli.fdroid",
        "com.aurora.store",
        "dev.imranr.obtainium",
        "com.amazon.venezia",
        "com.sec.android.app.samsungapps",
        "com.huawei.appmarket",
        "com.xiaomi.mipicks",
        "com.heytap.market",
    )

    const val ASSET_PLAY = "C0rePlayer-android.apk"
    const val ASSET_FOSS = "C0rePlayer-android-foss.apk"
    val AUTO_CHECK_INTERVAL_MS: Long = TimeUnit.HOURS.toMillis(24)

    /** true, wenn der Installer ein bekannter Store ist (null, Paketinstaller, Browser, Dateimanager = false). */
    fun isStoreInstall(installer: String?): Boolean = installer != null && installer in STORE_INSTALLERS

    /** Release-Asset je Variante. */
    fun assetName(distribution: String): String = if (distribution == "foss") ASSET_FOSS else ASSET_PLAY

    /** Automatische Prüfung höchstens alle 24 h (und nur, wenn der Schalter an ist). */
    fun isAutoCheckDue(enabled: Boolean, lastCheckMillis: Long, nowMillis: Long): Boolean =
        enabled && (lastCheckMillis <= 0L || nowMillis - lastCheckMillis >= AUTO_CHECK_INTERVAL_MS || nowMillis < lastCheckMillis)

    /** Versionsname ohne Build-Suffix ("2.11.1-debug" -> "2.11.1"). */
    fun cleanVersion(versionName: String): String = versionName.trim().removePrefix("v").substringBefore('-')

    /** Release-Notizen für den Dialog kürzen (Wortgrenze, Auslassungszeichen). */
    fun shortNotes(notes: String, maxChars: Int = 600): String {
        val text = notes.trim()
        if (text.length <= maxChars) return text
        val cut = text.take(maxChars)
        val boundary = cut.lastIndexOfAny(charArrayOf(' ', '\n'))
        return (if (boundary > maxChars / 2) cut.take(boundary) else cut).trimEnd() + "…"
    }
}
