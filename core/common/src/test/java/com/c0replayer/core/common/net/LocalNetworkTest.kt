package com.c0replayer.core.common.net

import com.google.common.truth.Truth.assertThat
import java.net.SocketTimeoutException
import org.junit.Test

class LocalNetworkTest {
    @Test
    fun localHosts() {
        listOf(
            "10.0.0.1", "172.16.0.1", "172.31.255.1", "192.168.1.10", "169.254.1.1", "224.0.0.251", "239.1.2.3",
            "fd00::1", "fc00::1", "fe80::1", "fe80::1%wlan0", "[fd12::5]", "ff02::fb", "::ffff:192.168.0.2",
            "nas.local", "NAS.LAN", "box.home.arpa", "home.arpa", "nas", "plex.local.",
        ).forEach { assertThat(LocalNetworkAddress.isLocal(it)).isTrue() }
    }

    @Test
    fun nonLocalHosts() {
        listOf(
            "127.0.0.1", "::1", "localhost", "8.8.8.8", "172.15.0.1", "172.32.0.1", "100.64.0.1", "192.169.0.1",
            "example.com", "tv.provider.net", "2001:db8::1", "", "999.1.1.1", "[::1]",
        ).forEach { assertThat(LocalNetworkAddress.isLocal(it)).isFalse() }
    }

    @Test
    fun urls() {
        assertThat(LocalNetworkAddress.isLocalUrl("http://192.168.1.5:8096/path")).isTrue()
        assertThat(LocalNetworkAddress.isLocalUrl("http://user:pw@nas:32400")).isTrue()
        assertThat(LocalNetworkAddress.isLocalUrl("http://[fd00::2]:80/x")).isTrue()
        assertThat(LocalNetworkAddress.isLocalUrl("192.168.0.2:8080/get.php")).isTrue()
        assertThat(LocalNetworkAddress.isLocalUrl("https://example.com/a")).isFalse()
        assertThat(LocalNetworkAddress.isLocalUrl("http://127.0.0.1:8080")).isFalse()
        assertThat(LocalNetworkAddress.isLocalUrl("")).isFalse()
    }

    @Test
    fun grantedBelowApi37() {
        assertThat(LocalNetworkPolicy.isGranted(36, false)).isTrue()
        assertThat(LocalNetworkPolicy.isGranted(37, false)).isFalse()
        assertThat(LocalNetworkPolicy.isGranted(37, true)).isTrue()
        assertThat(LocalNetworkPolicy.needsPermission(36, "http://nas", false)).isFalse()
        assertThat(LocalNetworkPolicy.needsPermission(37, "http://nas", false)).isTrue()
        assertThat(LocalNetworkPolicy.needsPermission(37, "http://example.com", false)).isFalse()
    }

    @Test
    fun errorMapping() {
        val timeout = SocketTimeoutException("timeout")
        assertThat(LocalNetworkPolicy.mapError(37, "http://192.168.1.2", false, timeout)?.message)
            .isEqualTo(LocalNetworkPolicy.DENIED_MESSAGE)
        assertThat(LocalNetworkPolicy.mapError(37, "http://192.168.1.2", false, java.io.IOException("x", RuntimeException("EPERM (Operation not permitted)"))))
            .isNotNull()
        assertThat(LocalNetworkPolicy.mapError(37, "http://192.168.1.2", true, timeout)).isNull()
        assertThat(LocalNetworkPolicy.mapError(36, "http://192.168.1.2", false, timeout)).isNull()
        assertThat(LocalNetworkPolicy.mapError(37, "http://example.com", false, timeout)).isNull()
        assertThat(LocalNetworkPolicy.mapError(37, "http://nas", false, IllegalStateException("x"))).isNull()
    }
}
