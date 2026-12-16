package dev.tyrknay.moss.core.network

import com.google.common.truth.Truth.assertThat
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Test

class PrivateAddressGuardTest {

    @Test
    fun `private ipv4 ranges are allowed`() {
        listOf("10.0.0.5", "172.16.4.2", "172.31.255.1", "192.168.1.10", "127.0.0.1", "169.254.1.1", "100.64.0.1")
            .forEach { assertThat(PrivateAddressGuard.isPrivateHost(it)).isTrue() }
    }

    @Test
    fun `public addresses are rejected`() {
        listOf("8.8.8.8", "172.32.0.1", "192.169.1.1", "example.com", "203.0.113.7")
            .forEach { assertThat(PrivateAddressGuard.isPrivateHost(it)).isFalse() }
    }

    @Test
    fun `local names and ipv6 are recognised`() {
        assertThat(PrivateAddressGuard.isPrivateHost("navidrome.local")).isTrue()
        assertThat(PrivateAddressGuard.isPrivateHost("::1")).isTrue()
        assertThat(PrivateAddressGuard.isPrivateHost("fd00::1")).isTrue()
        assertThat(PrivateAddressGuard.isPrivateHost("fe80::1")).isTrue()
        assertThat(PrivateAddressGuard.isPrivateHost("2001:4860:4860::8888")).isFalse()
    }

    @Test
    fun `cleartext is only valid for private hosts`() {
        assertThat(PrivateAddressGuard.validate("https://music.example.com".toHttpUrl())).isNull()
        assertThat(PrivateAddressGuard.validate("http://192.168.1.10:4533".toHttpUrl())).isNull()
        assertThat(PrivateAddressGuard.validate("http://music.example.com".toHttpUrl())).isNotNull()
    }
}
