package com.turbodns.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileBackupCodecTest {

    @Test
    fun `export and import round-trip preserves profiles, offMode, and catalogUrl`() {
        val profiles = listOf(
            DnsProfile(
                id = "p1",
                name = "AdGuard Casa",
                hostname = "dns.adguard-dns.com",
                tag = "Sin anuncios",
                description = "Bloqueo diario",
                accent = DnsAccent.EMERALD
            )
        )
        val json = ProfileBackupCodec.exportToJson(
            profiles = profiles,
            activeProfileId = "p1",
            offMode = OffDnsMode.OPPORTUNISTIC,
            catalogUrl = "https://example.com/dns.json",
            exportedAtMillis = 123456L
        )

        val result = ProfileBackupCodec.importFromJson(json, emptyList())
        assertEquals(1, result.addedOrUpdatedCount)
        assertEquals(0, result.skippedCount)
        assertEquals(OffDnsMode.OPPORTUNISTIC, result.offMode)
        assertEquals("https://example.com/dns.json", result.catalogUrl)
        assertEquals("dns.adguard-dns.com", result.profiles.first().hostname)
        assertEquals(DnsAccent.EMERALD, result.profiles.first().accent)
    }

    @Test
    fun `import deduplicates by hostname and skips invalid entries`() {
        val existing = listOf(
            DnsProfile(
                id = "orig-1",
                name = "Cloudflare",
                hostname = "one.one.one.one",
                tag = "Rápida",
                accent = DnsAccent.ORANGE
            )
        )
        val json = """
            {
              "profiles": [
                { "name": "Cloudflare Actualizada", "hostname": "tls://ONE.ONE.ONE.ONE:853", "accent": "BLUE" },
                { "name": "Quad9", "hostname": "dns.quad9.net", "accent": "PURPLE" },
                { "name": "IP mala", "hostname": "8.8.8.8" },
                { "name": "", "hostname": "dns.google" }
              ]
            }
        """.trimIndent()

        val result = ProfileBackupCodec.importFromJson(json, existing)
        assertEquals(2, result.addedOrUpdatedCount)
        assertEquals(2, result.skippedCount)
        assertEquals(2, result.profiles.size)
        assertEquals("orig-1", result.profiles[0].id)
        assertEquals("Cloudflare Actualizada", result.profiles[0].name)
        assertEquals("dns.quad9.net", result.profiles[1].hostname)
    }

    @Test
    fun `import accepts plain JSON array`() {
        val arrayJson = """
            [
              { "name": "DNS4EU", "hostname": "noads.joindns4.eu" }
            ]
        """.trimIndent()
        val result = ProfileBackupCodec.importFromJson(arrayJson, emptyList())
        assertEquals(1, result.addedOrUpdatedCount)
        assertEquals(0, result.skippedCount)
        assertTrue(result.profiles.any { it.hostname == "noads.joindns4.eu" })
    }
}
