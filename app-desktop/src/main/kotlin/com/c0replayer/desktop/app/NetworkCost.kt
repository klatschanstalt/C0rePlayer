package com.c0replayer.desktop.app

/** `true`, wenn die aktive Verbindung getaktet ist (Desktop-Gegenstueck zu „Nur im WLAN“); Fehler/unbekannt -> `false`. */
fun isMeteredConnection(): Boolean = try {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    if (os.contains("win")) {
        val script = "[Windows.Networking.Connectivity.NetworkInformation,Windows.Networking.Connectivity,ContentType=WindowsRuntime]::" +
            "GetInternetConnectionProfile().GetConnectionCost().NetworkCostType"
        parseWindowsCost(runProcess(listOf("powershell", "-NoProfile", "-NonInteractive", "-Command", script), 3).orEmpty())
    } else {
        parseNmcliMetered(runProcess(listOf("nmcli", "-t", "-f", "GENERAL.METERED", "dev", "show"), 3).orEmpty())
    }
} catch (_: Exception) {
    false
}

/** nmcli-Ausgabe (`GENERAL.METERED:yes|no|guess-yes|guess-no|unknown`, ggf. mehrere Geraete). */
internal fun parseNmcliMetered(output: String): Boolean = output.lineSequence()
    .map { it.substringAfter(':', "").trim().lowercase() }
    .any { it == "yes" || it.startsWith("yes") || it == "guess-yes" || it == "guessed-yes" }

/** PowerShell-Ausgabe: `Unrestricted`, `Fixed`, `Variable` oder `Unknown`. */
internal fun parseWindowsCost(output: String): Boolean = output.trim().lowercase().let { it == "fixed" || it == "variable" }
