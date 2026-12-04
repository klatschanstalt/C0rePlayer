package com.c0replayer.desktop.ui

/** Status waehrend des automatischen Neuverbindens (Smart-Reconnect). */
fun Texts.reconnecting(attempt: Int, max: Int): String =
    t("Verbindung wird wiederhergestellt ($attempt/$max)", "Reconnecting ($attempt/$max)")

val Texts.reconnectFailed: String
    get() = t("Verbindung konnte nicht wiederhergestellt werden.", "The connection could not be restored.")
