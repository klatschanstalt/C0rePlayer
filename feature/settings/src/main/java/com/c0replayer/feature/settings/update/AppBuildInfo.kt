package com.c0replayer.feature.settings.update

/** Build-Angaben der App (Implementierung samt Hilt-Binding in :app-mobile, damit dieses Modul nicht von der App abhängt). */
interface AppBuildInfo {
    /** `BuildConfig.VERSION_NAME`. */
    val versionName: String

    /** `BuildConfig.DISTRIBUTION`: "play" oder "foss". */
    val distribution: String
}
