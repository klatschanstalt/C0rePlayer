package com.c0replayer.desktop

import com.c0replayer.core.common.diag.DiagnosticsSection
import com.c0replayer.desktop.diag.MpvCapabilityProbe
import com.c0replayer.desktop.diag.SystemDiagnostics
import com.c0replayer.desktop.mpv.RenderMode
import com.c0replayer.desktop.ui.PlayerStatsFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DiagnosticsTest {
    @Test
    fun parsesDecoderList() {
        val json = """[{"codec":"h264","driver":"h264","description":"H.264 / AVC"},{"codec":"hevc","driver":"hevc_cuvid","description":"HEVC"}]"""
        assertEquals(
            listOf("h264 - H.264 / AVC", "hevc (hevc_cuvid) - HEVC"),
            MpvCapabilityProbe.parseDecoders(json),
        )
    }

    @Test
    fun parsesStringAndDeviceLists() {
        assertEquals(listOf("http", "https"), MpvCapabilityProbe.parseStringList("""["http","https"]"""))
        assertEquals(
            listOf("auto - Autoselect", "null"),
            MpvCapabilityProbe.parseAudioDevices("""[{"name":"auto","description":"Autoselect"},{"name":"null","description":"null"}]"""),
        )
    }

    @Test
    fun brokenOrMissingJsonYieldsEmptyLists() {
        assertTrue(MpvCapabilityProbe.parseStringList(null).isEmpty())
        assertTrue(MpvCapabilityProbe.parseDecoders("not json").isEmpty())
    }

    @Test
    fun statsFormatting() {
        assertEquals("1920x1080", PlayerStatsFormat.resolution(1920, 1080))
        assertNull(PlayerStatsFormat.resolution(0, 0))
        assertEquals("25.00 fps", PlayerStatsFormat.fps(25.0))
        assertEquals("4.5 Mbit/s", PlayerStatsFormat.bitrate(4_500_000.0))
        assertEquals("800 kbit/s", PlayerStatsFormat.bitrate(800_000.0))
        assertEquals("software", PlayerStatsFormat.hwdec("no"))
        assertEquals("3 / 1", PlayerStatsFormat.drops(3, 1))
        assertNull(PlayerStatsFormat.drops(null, null))
    }

    @Test
    fun exportContainsNoHomeDirectory() {
        val home = System.getProperty("user.home").orEmpty()
        val text = SystemDiagnostics.exportText("1.0.0", RenderMode.Software, null)
        if (home.length > 1) assertFalse(text.contains(home), "home directory leaked")
        assertTrue(text.contains("C0rePlayer diagnostics"))
        val json = SystemDiagnostics.exportJson("1.0.0", RenderMode.Native, null)
        assertTrue(json.startsWith("{\"report\""))
        assertTrue(DiagnosticsSection("x").entries.isEmpty())
    }
}
