package net.jeremycasey.homeassistantnative.settings.connection

import io.homeassistant.companion.android.database.server.ServerConnectionInfo
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class ConnectionPrefillTest {

    private fun prefill(signedInAt: String, internal: String? = null, external: String? = null, cloud: String? = null) = prefillConnection(
        ServerConnectionInfo(externalUrl = signedInAt.trimEnd('/')),
        signedInAt.toHttpUrl(),
        ServerAddresses(internal?.toHttpUrl(), external?.toHttpUrl(), cloud?.toHttpUrl()),
    )

    @Test
    fun `Given a local address with an outside one when prefilling then the outside one is main and home is local`() {
        val result = prefill("http://192.168.0.10:8123/", external = "https://home.example.com/")

        assertEquals("https://home.example.com", result.connection.externalUrl)
        assertEquals("http://192.168.0.10:8123", result.connection.internalUrl)
        assertFalse(result.connection.useCloud)
        assertTrue(result.asksHomeNetwork)
    }

    @Test
    fun `Given a local address and Home Assistant Cloud when prefilling then the cloud is used away and home is local`() {
        val result = prefill("http://homeassistant.local:8123/", cloud = "https://abc123.ui.nabu.casa/")

        assertEquals("http://homeassistant.local:8123", result.connection.externalUrl)
        assertEquals("http://homeassistant.local:8123", result.connection.internalUrl)
        assertEquals("https://abc123.ui.nabu.casa", result.connection.cloudUrl)
        assertTrue(result.connection.useCloud)
        assertTrue(result.asksHomeNetwork)
    }

    @Test
    fun `Given a local address and nothing else when prefilling then it stays the only address`() {
        val result = prefill("http://192.168.0.10:8123/", internal = "http://homeassistant.local:8123/")

        assertEquals("http://192.168.0.10:8123", result.connection.externalUrl)
        assertNull(result.connection.internalUrl)
        assertFalse(result.connection.useCloud)
        assertFalse(result.asksHomeNetwork)
    }

    @Test
    fun `Given an outside address when prefilling then it stays main and the server's local one is home`() {
        val result = prefill("https://home.example.com/", internal = "http://192.168.0.10:8123/")

        assertEquals("https://home.example.com", result.connection.externalUrl)
        assertEquals("http://192.168.0.10:8123", result.connection.internalUrl)
        assertTrue(result.asksHomeNetwork)
    }

    @Test
    fun `Given an outside address the server also calls local when prefilling then there is no home address`() {
        val result = prefill("https://home.example.com/", internal = "https://home.example.com/")

        assertNull(result.connection.internalUrl)
        assertFalse(result.asksHomeNetwork)
    }

    @Test
    fun `Given a server whose outside address is local when prefilling then it isn't used as main`() {
        val result = prefill("http://192.168.0.10:8123/", external = "http://homeassistant.local:8123/")

        assertEquals("http://192.168.0.10:8123", result.connection.externalUrl)
        assertNull(result.connection.internalUrl)
    }

    @ParameterizedTest
    @CsvSource(
        "http://localhost:8123/, true",
        "http://homeassistant.local:8123/, true",
        "http://homeassistant:8123/, true",
        "http://10.0.0.5:8123/, true",
        "http://172.16.0.5/, true",
        "http://172.31.255.1/, true",
        "http://192.168.1.2/, true",
        "http://169.254.10.1/, true",
        "http://127.0.0.1/, true",
        "http://[fd00::1]:8123/, true",
        "http://[fe80::1]/, true",
        "http://[::1]/, true",
        "https://home.example.com/, false",
        "http://172.32.0.1/, false",
        "http://8.8.8.8/, false",
        "https://abc.ui.nabu.casa/, false",
        "http://[2001:db8::1]/, false",
    )
    fun `Given an address when checking it then local ones are told apart`(url: String, local: Boolean) {
        assertEquals(local, url.toHttpUrl().isLocalAddress())
    }
}
