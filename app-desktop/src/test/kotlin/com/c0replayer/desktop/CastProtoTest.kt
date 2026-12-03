package com.c0replayer.desktop

import com.c0replayer.desktop.app.CastMessage
import com.c0replayer.desktop.app.CastProto
import kotlin.test.Test
import kotlin.test.assertEquals

class CastProtoTest {
    @Test
    fun roundTripsLongUtf8Payload() {
        val payload = """{"type":"LOAD","media":{"contentId":"http://example.invalid/ä.mkv","metadata":{"title":"${"x".repeat(300)}"}}}"""
        val msg = CastMessage("sender-0", "receiver-0", "urn:x-cast:com.google.cast.media", payload)
        assertEquals(msg, CastProto.decode(CastProto.encode(msg)))
    }

    @Test
    fun encodesFieldsLikeProtobuf() {
        val bytes = CastProto.encode(CastMessage("a", "b", "c", "d"))
        // protocol_version (field 1, varint 0) steht vorn, Strings als length-delimited Felder.
        assertEquals(0x08, bytes[0].toInt())
        assertEquals(0x00, bytes[1].toInt())
        assertEquals(0x12, bytes[2].toInt()) // field 2 source_id
    }
}
