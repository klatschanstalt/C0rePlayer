package com.c0replayer.mobile.e2e

import com.c0replayer.core.network.update.UpdateChecker

/**
 * Debug-only: API-Basis für den Updater-Ende-zu-Ende-Test aus der System-Property `debug.c0re.updateApi`.
 * Akzeptiert wird ausschließlich ein Ziel auf 127.0.0.1/localhost (per `adb reverse` erreichbar); alles andere -> null.
 */
object UpdateApiOverride {
    const val PROPERTY = "debug.c0re.updateApi"

    /** Reine Auswertung des Rohwerts (JVM-testbar). */
    fun resolve(raw: String?): String? = UpdateChecker.localApiBaseOrNull(raw)

    /**
     * Liest die Property. Erst per Reflection auf `android.os.SystemProperties.get` (versteckte, aber für Apps weiterhin
     * aufrufbare Grau-Listen-API, schnell und ohne Prozessstart); schlägt das fehl, als Rückfall `getprop`.
     */
    fun readProperty(): String? {
        val viaReflection = runCatching {
            Class.forName("android.os.SystemProperties")
                .getMethod("get", String::class.java, String::class.java)
                .invoke(null, PROPERTY, "") as? String
        }.getOrNull()
        if (!viaReflection.isNullOrBlank()) return viaReflection
        return runCatching {
            val p = ProcessBuilder("getprop", PROPERTY).redirectErrorStream(true).start()
            p.inputStream.bufferedReader().use { it.readText() }.trim().also { p.waitFor() }
        }.getOrNull()
    }
}
