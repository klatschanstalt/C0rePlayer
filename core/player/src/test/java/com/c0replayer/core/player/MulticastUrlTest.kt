package com.c0replayer.core.player

import com.c0replayer.core.model.MulticastUrl
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MulticastUrlTest {
    @Test
    fun asmWithoutSource() {
        val t = MulticastUrl.parse("udp://@239.1.1.1:5000")!!
        assertThat(t.group).isEqualTo("239.1.1.1")
        assertThat(t.port).isEqualTo(5000)
        assertThat(t.source).isNull()
        assertThat(MulticastUrl.parse("rtp://239.1.1.1:5004")!!.isSourceSpecific).isFalse()
    }

    @Test
    fun ssmVlcSyntaxIpv4() {
        val t = MulticastUrl.parse("udp://10.0.0.5@232.1.1.1:5000")!!
        assertThat(t.source).isEqualTo("10.0.0.5")
        assertThat(t.group).isEqualTo("232.1.1.1")
        assertThat(t.isIpv6).isFalse()
    }

    @Test
    fun ssmVlcSyntaxIpv6() {
        val t = MulticastUrl.parse("rtp://[2001:db8::1]@[ff3e::8000:1]:5004")!!
        assertThat(t.scheme).isEqualTo("rtp")
        assertThat(t.source).isEqualTo("2001:db8::1")
        assertThat(t.group).isEqualTo("ff3e::8000:1")
        assertThat(t.isIpv6).isTrue()
    }

    @Test
    fun ssmFfmpegSyntax() {
        val t = MulticastUrl.parse("udp://232.1.1.1:5000?sources=10.0.0.5,10.0.0.6")!!
        assertThat(t.source).isEqualTo("10.0.0.5")
    }

    @Test
    fun invalidValuesAreRejected() {
        assertThat(MulticastUrl.parse("http://10.0.0.5@232.1.1.1:5000")).isNull()
        assertThat(MulticastUrl.parse("udp://232.1.1.1")).isNull()
        assertThat(MulticastUrl.parse("udp://232.1.1.1:0")).isNull()
        assertThat(MulticastUrl.parse("udp://232.1.1.1:70000")).isNull()
        assertThat(MulticastUrl.parse("udp://quelle.example.invalid@232.1.1.1:5000")).isNull() // Quelle muss Literal sein
        assertThat(MulticastUrl.parse("udp://999.1.1.1@232.1.1.1:5000")).isNull()
        assertThat(MulticastUrl.parse("udp://10.0.0.5@10.0.0.9:5000")).isNull() // keine Multicast-Gruppe
        assertThat(MulticastUrl.parse("udp://[2001:db8::1]@232.1.1.1:5000")).isNull() // Adressfamilien gemischt
        assertThat(MulticastUrl.parse("udp://10.0.0.5@[ff3e::1]:5000")).isNull()
        assertThat(MulticastUrl.parse("udp://[ff3e::1:5000")).isNull()
    }

    @Test
    fun toFfmpegUrl() {
        assertThat(MulticastUrl.toFfmpegUrl("udp://10.0.0.5@232.1.1.1:5000")).isEqualTo("udp://232.1.1.1:5000?sources=10.0.0.5")
        assertThat(MulticastUrl.toFfmpegUrl("rtp://[2001:db8::1]@[ff3e::1]:5004"))
            .isEqualTo("rtp://[ff3e::1]:5004?sources=2001:db8::1")
        assertThat(MulticastUrl.toFfmpegUrl("udp://232.1.1.1:5000?pkt_size=1316&sources=10.0.0.5"))
            .isEqualTo("udp://232.1.1.1:5000?pkt_size=1316&sources=10.0.0.5")
        assertThat(MulticastUrl.toFfmpegUrl("udp://@239.1.1.1:5000")).isEqualTo("udp://@239.1.1.1:5000")
    }
}
