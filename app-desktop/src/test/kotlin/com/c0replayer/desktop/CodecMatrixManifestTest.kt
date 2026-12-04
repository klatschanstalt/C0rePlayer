package com.c0replayer.desktop

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CodecMatrixManifestTest {
    @Test
    fun parsesManifestAndSkippedEntries() {
        val text = "v-h264\tvideo\th264\tmp4\tv.mp4\tH.264\nv-av1\tvideo\tav1\tmp4\t-\tAV1 (Encoder fehlt)\n\nbroken\tx\n"
        val list = CodecMatrixTest.parseManifest(text)
        assertEquals(2, list.size)
        assertEquals("v.mp4", list[0].file)
        assertEquals("h264", list[0].codec)
        assertNull(list[1].file)
        assertEquals("AV1 (Encoder fehlt)", list[1].description)
    }

    @Test
    fun escapesJson() {
        assertEquals("a\\\"b\\\\c\\nd\\u0001", CodecMatrixTest.jsonEscape("a\"b\\c\nd\u0001"))
    }

    @Test
    fun buildsJson() {
        val json = CodecMatrixTest.toJson(
            "linux", "Linux", "amd64", "mpv 0.37", "n6",
            listOf(CodecResult("a", "audio", "aac", "mp4", "pass", "say \"hi\"")),
        )
        assertTrue(json.startsWith("{\"platform\":\"linux\""))
        assertTrue(json.contains("\"results\":[{\"id\":\"a\""))
        assertTrue(json.contains("\"detail\":\"say \\\"hi\\\"\""))
    }
}
