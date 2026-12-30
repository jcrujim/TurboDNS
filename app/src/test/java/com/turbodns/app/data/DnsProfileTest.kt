package com.turbodns.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsProfileTest {

    @Test
    fun `normalizes hostnames with protocols, trailing paths, and port 853`() {
        assertEquals("dns.adguard-dns.com", DnsValidator.normalizeHostname("https://dns.adguard-dns.com/dns-query"))
        assertEquals("dns.google", DnsValidator.normalizeHostname("  tls://DNS.GOOGLE  "))
        assertEquals("1dot1dot1dot1.cloudflare-dns.com", DnsValidator.normalizeHostname("1dot1dot1dot1.cloudflare-dns.com"))
        assertEquals("dns.bebasid.com", DnsValidator.normalizeHostname("tls://dns.bebasid.com:853"))
        assertEquals("dns.example.com:8443", DnsValidator.normalizeHostname("tls://dns.example.com:8443"))
    }

    @Test
    fun `validates DoT hostnames and rejects raw IPv4 and non-853 ports`() {
        assertTrue(DnsValidator.isValidDotHostname("dns.adguard-dns.com"))
        assertTrue(DnsValidator.isValidDotHostname("1dot1dot1dot1.cloudflare-dns.com"))
        assertTrue(DnsValidator.isValidDotHostname("dns.google"))
        assertTrue(DnsValidator.isValidDotHostname("p2.freedns.controld.com"))

        assertFalse(DnsValidator.isValidDotHostname("1.1.1.1"))
        assertFalse(DnsValidator.isValidDotHostname("8.8.8.8"))
        assertFalse(DnsValidator.isValidDotHostname("localhost"))
        assertFalse(DnsValidator.isValidDotHostname("bad host.com"))
        assertFalse(DnsValidator.isValidDotHostname("dns.example.com:8443"))
    }

    @Test
    fun `validate returns null for valid profiles and helpful Spanish errors for invalid`() {
        assertNull(DnsValidator.validate("Mi AdGuard", "dns.adguard-dns.com"))
        assertNull(DnsValidator.validate("Mi NextDNS", "https://abc123.dns.nextdns.io/"))
        assertNull(DnsValidator.validate("Con puerto 853", "tls://dns.quad9.net:853"))

        assertNotNull(DnsValidator.validate("", "dns.google"))
        assertNotNull(DnsValidator.validate("IP", "1.1.1.1"))
        assertNotNull(DnsValidator.validate("Puerto raro", "dns.example.com:8443"))
        assertNotNull(DnsValidator.validate("Vacío", "   "))
        assertNotNull(DnsValidator.validate("Malo", "sinpunto"))
    }

    @Test
    fun `JSON serialization round-trip preserves presets, tags, and accents`() {
        val presets = DnsProfile.defaultPresets()
        val json = DnsProfile.listToJsonString(presets)
        val restored = DnsProfile.listFromJsonString(json)

        assertEquals(presets.size, restored.size)
        assertEquals(presets, restored)
        assertEquals(DnsAccent.EMERALD, restored.first().accent)
    }
}
