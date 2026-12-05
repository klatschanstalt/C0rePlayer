package com.c0replayer.core.player

import com.c0replayer.core.player.recording.DashProtection
import com.c0replayer.core.player.recording.Fmp4Merger
import com.google.common.truth.Truth.assertThat
import java.io.ByteArrayOutputStream
import org.junit.Test

class Fmp4MergerTest {
    private fun box(type: String, vararg parts: ByteArray): ByteArray {
        val payload = ByteArrayOutputStream().also { o -> parts.forEach { o.write(it) } }.toByteArray()
        val out = ByteArray(8 + payload.size)
        putInt(out, 0, out.size)
        type.toByteArray(Charsets.ISO_8859_1).copyInto(out, 4)
        payload.copyInto(out, 8)
        return out
    }

    private fun putInt(d: ByteArray, o: Int, v: Int) {
        d[o] = (v ushr 24).toByte(); d[o + 1] = (v ushr 16).toByte(); d[o + 2] = (v ushr 8).toByte(); d[o + 3] = v.toByte()
    }

    private fun readInt(d: ByteArray, o: Int) =
        ((d[o].toInt() and 0xFF) shl 24) or ((d[o + 1].toInt() and 0xFF) shl 16) or ((d[o + 2].toInt() and 0xFF) shl 8) or (d[o + 3].toInt() and 0xFF)

    private fun int(v: Int) = ByteArray(4).also { putInt(it, 0, v) }

    private fun mvhd(nextTrack: Int): ByteArray = box("mvhd", ByteArray(4), ByteArray(92), int(nextTrack)) // v0: next_track_ID bei Payload 96

    private fun trak(id: Int): ByteArray = box("trak", box("tkhd", ByteArray(4), ByteArray(8), int(id), ByteArray(60)))

    private fun trex(id: Int): ByteArray = box("trex", ByteArray(4), int(id), ByteArray(16))

    private fun init(trackId: Int): ByteArray = box("ftyp", "isom".toByteArray(), ByteArray(4)) +
        box("moov", mvhd(trackId + 1), trak(trackId), box("mvex", box("mehd", ByteArray(8)), trex(trackId)))

    private fun fragment(trackId: Int): ByteArray = box("styp", "msdh".toByteArray(), ByteArray(4)) +
        box("sidx", ByteArray(12)) +
        box("moof", box("mfhd", ByteArray(8)), box("traf", box("tfhd", ByteArray(4), int(trackId)))) +
        box("mdat", byteArrayOf(1, 2, 3))

    /** Alle Boxen der obersten Ebene (Typ, Start, Ende). */
    private fun children(d: ByteArray, from: Int, to: Int): List<Triple<String, Int, Int>> {
        val r = mutableListOf<Triple<String, Int, Int>>()
        var p = from
        while (p + 8 <= to) {
            val size = readInt(d, p)
            r += Triple(String(d, p + 4, 4, Charsets.ISO_8859_1), p, p + size)
            p += size
        }
        return r
    }

    @Test
    fun conflictingTrackIdsGetRenamedForAudio() {
        val merged = Fmp4Merger.mergeInit(init(1), init(1))
        assertThat(merged.audioTrackId).isEqualTo(2)
        val top = children(merged.bytes, 0, merged.bytes.size)
        assertThat(top.map { it.first }).containsExactly("ftyp", "moov").inOrder()
        val moov = top[1]
        val kids = children(merged.bytes, moov.second + 8, moov.third)
        assertThat(kids.map { it.first }).containsExactly("mvhd", "trak", "trak", "mvex").inOrder()
        assertThat(readInt(merged.bytes, kids[0].second + 8 + 96)).isEqualTo(3) // next_track_ID
        assertThat(readInt(merged.bytes, kids[2].second + 8 + 8 + 4 + 8)).isEqualTo(2) // tkhd track_ID des Audio-trak
        val mvex = children(merged.bytes, kids[3].second + 8, kids[3].third)
        assertThat(mvex.map { it.first }).containsExactly("trex", "trex").inOrder()
        assertThat(readInt(merged.bytes, mvex[1].second + 12)).isEqualTo(2)
    }

    @Test
    fun fragmentIsRetaggedAndStypSidxRemoved() {
        val out = Fmp4Merger.fragment(fragment(1), retagTo = 2)
        val top = children(out, 0, out.size)
        assertThat(top.map { it.first }).containsExactly("moof", "mdat").inOrder()
        val moof = top[0]
        val traf = children(out, moof.second + 8, moof.third).first { it.first == "traf" }
        val tfhd = children(out, traf.second + 8, traf.third).first { it.first == "tfhd" }
        assertThat(readInt(out, tfhd.second + 12)).isEqualTo(2)
    }

    @Test
    fun fragmentWithoutRetagKeepsTrackId() {
        val out = Fmp4Merger.fragment(fragment(1), retagTo = null)
        val moof = children(out, 0, out.size).first { it.first == "moof" }
        val traf = children(out, moof.second + 8, moof.third).first { it.first == "traf" }
        val tfhd = children(out, traf.second + 8, traf.third).first { it.first == "tfhd" }
        assertThat(readInt(out, tfhd.second + 12)).isEqualTo(1)
    }

    @Test
    fun brokenInitThrows() {
        org.junit.Assert.assertThrows(Fmp4Merger.MergeException::class.java) {
            Fmp4Merger.mergeInit(byteArrayOf(0, 0, 0, 1, 1, 2), init(1))
        }
    }

    @Test
    fun contentProtectionIsDetected() {
        assertThat(DashProtection.isProtected("""<MPD><Period><AdaptationSet><ContentProtection schemeIdUri="urn:x"/></AdaptationSet></Period></MPD>""")).isTrue()
        assertThat(DashProtection.isProtected("""<MPD><cenc:ContentProtection/></MPD>""")).isTrue()
        assertThat(DashProtection.isProtected("""<MPD><Period><AdaptationSet/></Period></MPD>""")).isFalse()
    }
}
