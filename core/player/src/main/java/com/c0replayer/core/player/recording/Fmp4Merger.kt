package com.c0replayer.core.player.recording

import java.io.IOException

/**
 * Führt zwei getrennte fMP4-Spuren (DASH liefert Video und Audio als eigene Segmentfolgen) in **eine** Datei:
 * Die Init-Segmente werden zu einem `moov` mit beiden `trak`/`trex` vereint (Audio-Spur bekommt bei Bedarf eine
 * neue Track-ID), die Media-Fragmente (`moof`+`mdat`) beider Spuren werden danach beliebig verschachtelt
 * angehängt – jedes Fragment ist für sich vollständig, nur die Track-ID in `tfhd` muss zur neuen ID passen.
 * Reine Byte-Verarbeitung ohne Neu-Kodierung.
 */
object Fmp4Merger {
    class MergeException(message: String) : IOException(message)

    /** Vereinigtes Init-Segment und die Track-ID, auf die alle Audio-Fragmente umgeschrieben werden müssen. */
    class MergedInit(val bytes: ByteArray, val audioTrackId: Int)

    private class Box(val type: String, val start: Int, val headerSize: Int, val end: Int) {
        val payloadStart: Int get() = start + headerSize
    }

    fun mergeInit(video: ByteArray, audio: ByteArray): MergedInit {
        val vTop = boxes(video, 0, video.size)
        val aTop = boxes(audio, 0, audio.size)
        val vMoov = vTop.firstOrNull { it.type == "moov" } ?: throw MergeException("Video-Init ohne moov")
        val aMoov = aTop.firstOrNull { it.type == "moov" } ?: throw MergeException("Audio-Init ohne moov")
        val vKids = boxes(video, vMoov.payloadStart, vMoov.end)
        val aKids = boxes(audio, aMoov.payloadStart, aMoov.end)
        val vTraks = vKids.filter { it.type == "trak" }
        val aTraks = aKids.filter { it.type == "trak" }
        if (vTraks.isEmpty() || aTraks.size != 1) throw MergeException("Spuren nicht zusammenführbar")
        val videoIds = vTraks.map { trackId(video, it) }
        val audioOldId = trackId(audio, aTraks[0])
        val audioNewId = if (audioOldId in videoIds) videoIds.max() + 1 else audioOldId

        val out = java.io.ByteArrayOutputStream()
        // ftyp des Video-Init übernehmen.
        vTop.firstOrNull { it.type == "ftyp" }?.let { out.write(video, it.start, it.end - it.start) }

        val moovPayload = java.io.ByteArrayOutputStream()
        for (kid in vKids) {
            when (kid.type) {
                "mvex" -> Unit // wird neu aufgebaut
                "mvhd" -> {
                    val copy = video.copyOfRange(kid.start, kid.end)
                    patchNextTrackId(copy, maxOf(videoIds.max(), audioNewId) + 1)
                    moovPayload.write(copy)
                }
                else -> moovPayload.write(video, kid.start, kid.end - kid.start)
            }
        }
        val aTrak = audio.copyOfRange(aTraks[0].start, aTraks[0].end)
        patchTrackId(aTrak, audioNewId)
        moovPayload.write(aTrak)

        val mvexPayload = java.io.ByteArrayOutputStream()
        vKids.firstOrNull { it.type == "mvex" }?.let { mvex ->
            for (b in boxes(video, mvex.payloadStart, mvex.end)) {
                if (b.type == "trex") mvexPayload.write(video, b.start, b.end - b.start)
            }
        }
        val aTrex = aKids.firstOrNull { it.type == "mvex" }?.let { mvex ->
            boxes(audio, mvex.payloadStart, mvex.end).firstOrNull { it.type == "trex" }
        } ?: throw MergeException("Audio-Init ohne trex")
        val trexCopy = audio.copyOfRange(aTrex.start, aTrex.end)
        putInt(trexCopy, 12, audioNewId) // size(4)+type(4)+ver/flags(4) → track_ID bei 12
        mvexPayload.write(trexCopy)
        moovPayload.write(box("mvex", mvexPayload.toByteArray()))

        out.write(box("moov", moovPayload.toByteArray()))
        return MergedInit(out.toByteArray(), audioNewId)
    }

    /**
     * Bereitet ein Media-Segment für die Ausgabe vor: entfernt `styp`/`sidx` (verweisen auf das Einzelsegment) und
     * schreibt bei [retagTo] != null die Track-ID in allen `tfhd` um. Nicht erkannte Strukturen bleiben unverändert.
     */
    fun fragment(data: ByteArray, retagTo: Int?): ByteArray {
        val top = try {
            boxes(data, 0, data.size)
        } catch (_: MergeException) {
            return data
        }
        val out = java.io.ByteArrayOutputStream(data.size)
        for (b in top) {
            if (b.type == "styp" || b.type == "sidx") continue
            if (b.type == "moof" && retagTo != null) {
                val copy = data.copyOfRange(b.start, b.end)
                retagMoof(copy, retagTo)
                out.write(copy)
            } else {
                out.write(data, b.start, b.end - b.start)
            }
        }
        return out.toByteArray()
    }

    private fun retagMoof(moof: ByteArray, newId: Int) {
        val header = if (readInt(moof, 0) == 1) 16 else 8
        for (traf in boxes(moof, header, moof.size).filter { it.type == "traf" }) {
            for (tfhd in boxes(moof, traf.payloadStart, traf.end).filter { it.type == "tfhd" }) {
                putInt(moof, tfhd.payloadStart + 4, newId) // ver/flags(4) → track_ID
            }
        }
    }

    private fun trackId(data: ByteArray, trak: Box): Int {
        val tkhd = boxes(data, trak.payloadStart, trak.end).firstOrNull { it.type == "tkhd" } ?: throw MergeException("trak ohne tkhd")
        val version = data[tkhd.payloadStart].toInt()
        return readInt(data, tkhd.payloadStart + 4 + if (version == 1) 16 else 8)
    }

    /** Schreibt die Track-ID in einer kopierten `trak`-Box (tkhd). */
    private fun patchTrackId(trak: ByteArray, newId: Int) {
        val header = if (readInt(trak, 0) == 1) 16 else 8
        val tkhd = boxes(trak, header, trak.size).first { it.type == "tkhd" }
        val version = trak[tkhd.payloadStart].toInt()
        putInt(trak, tkhd.payloadStart + 4 + if (version == 1) 16 else 8, newId)
    }

    private fun patchNextTrackId(mvhd: ByteArray, next: Int) {
        val version = mvhd[8].toInt() // size(4)+type(4) → version
        putInt(mvhd, 8 + if (version == 1) 108 else 96, next)
    }

    private fun boxes(data: ByteArray, from: Int, to: Int): List<Box> {
        val result = ArrayList<Box>()
        var pos = from
        while (pos + 8 <= to) {
            var size = readInt(data, pos).toLong() and 0xFFFFFFFFL
            val type = String(data, pos + 4, 4, Charsets.ISO_8859_1)
            var header = 8
            if (size == 1L) {
                if (pos + 16 > to) throw MergeException("Box-Größe ungültig")
                size = (readInt(data, pos + 8).toLong() shl 32) or (readInt(data, pos + 12).toLong() and 0xFFFFFFFFL)
                header = 16
            } else if (size == 0L) {
                size = (to - pos).toLong()
            }
            if (size < header || pos + size > to) throw MergeException("Box-Größe ungültig")
            result += Box(type, pos, header, (pos + size).toInt())
            pos += size.toInt()
        }
        return result
    }

    private fun box(type: String, payload: ByteArray): ByteArray {
        val out = ByteArray(8 + payload.size)
        putInt(out, 0, out.size)
        type.toByteArray(Charsets.ISO_8859_1).copyInto(out, 4)
        payload.copyInto(out, 8)
        return out
    }

    private fun readInt(d: ByteArray, o: Int): Int =
        ((d[o].toInt() and 0xFF) shl 24) or ((d[o + 1].toInt() and 0xFF) shl 16) or ((d[o + 2].toInt() and 0xFF) shl 8) or (d[o + 3].toInt() and 0xFF)

    private fun putInt(d: ByteArray, o: Int, v: Int) {
        if (o < 0 || o + 4 > d.size) throw MergeException("Box zu kurz")
        d[o] = (v ushr 24).toByte(); d[o + 1] = (v ushr 16).toByte(); d[o + 2] = (v ushr 8).toByte(); d[o + 3] = v.toByte()
    }
}
