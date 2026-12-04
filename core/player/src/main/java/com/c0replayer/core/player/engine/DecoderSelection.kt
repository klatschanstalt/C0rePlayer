package com.c0replayer.core.player.engine

/**
 * Reine Filter-/Sortierlogik der Video-Decoder-Wahl (testbar ohne Media3-Typen).
 *
 * - `HARDWARE_PREFERRED` (Standard): Reihenfolge des Systems, Hardware-Decoder stehen i. d. R. vorn;
 *   ExoPlayer darf bei Initialisierungsfehlern auf den nächsten Decoder ausweichen (Decoder-Fallback).
 * - `SOFTWARE_PREFERRED`: reine Software-Decoder zuerst, Hardware-Decoder bleiben als Rückfall in der Liste.
 * - `HARDWARE_ONLY`: ausschließlich Hardware-Decoder; gibt es keinen, bleibt die Liste leer und der Player meldet
 *   einen Decoderfehler (klare Meldung im Overlay) statt still auf Software auszuweichen.
 */
object DecoderSelection {

    fun isVideo(mimeType: String): Boolean = mimeType.startsWith("video/")

    fun <T> hardwareOnly(candidates: List<T>, isHardware: (T) -> Boolean): List<T> = candidates.filter(isHardware)

    fun <T> softwarePreferred(candidates: List<T>, isSoftwareOnly: (T) -> Boolean): List<T> =
        candidates.sortedByDescending(isSoftwareOnly)
}
