package com.turbodns.app.catalog

import com.turbodns.app.data.DnsValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdGuardCatalogParserTest {

    private val sampleMarkdown = """
        ## **Public anycast resolvers**

        ### AdGuard DNS
        AdGuard DNS is an alternative solution for ad blocking, privacy protection, and parental control.

        #### Default
        These servers block ads, tracking, and phishing.
        | Protocol | Address | Links |
        | --- | --- | --- |
        | DNS, IPv4 | `94.140.14.14` | [Add] |
        | DNS-over-TLS | `tls://dns.adguard-dns.com` | [Add] |
        | DNS-over-TLS | `tls://dns.adguard-dns.com` | [Duplicate] |

        #### Family Protection
        These servers provide the Default features + Blocking adult websites + Safe search.
        | Protocol | Address | Links |
        | --- | --- | --- |
        | DNS-over-TLS | `tls://family.adguard-dns.com` | [Add] |

        #### Non-filtering
        Unlike Standard and Family Protection servers, they don't filter anything.
        | Protocol | Address | Links |
        | --- | --- | --- |
        | DNS-over-TLS | `tls://unfiltered.adguard-dns.com` | [Add] |

        ### DNS Privacy
        #### Other DNS servers with no-logging policy
        | Protocol | Address | Links |
        | --- | --- | --- |
        | DNS-over-TLS | Provider: `UncensoredDNS` Hostname: `tls://anycast.censurfridns.dk` IP: `91.239.100.100` | [Add] |

        ### Quad9 DNS
        Privacy and security protection from phishing and spyware.
        #### Standard
        | Protocol | Address | Links |
        | --- | --- | --- |
        | DNS-over-TLS | `tls://dns.quad9.net` | [Add] |

        ## **Regional resolvers**

        ### DNS4EU
        Co-funded by the European Union.
        #### Protective resolution with ad blocking
        | Protocol | Address | Links |
        | --- | --- | --- |
        | DNS-over-TLS | `tls://noads.joindns4.eu` | [Add] |

        ### Quad101
        | Protocol | Address | Links |
        | --- | --- | --- |
        | DNS-over-TLS | `tls://101.101.101.101` | [Raw IP skip] |

        ## **Small personal resolvers**

        ### HaGeZi DNS
        #### Germany, Falkenstein
        | Protocol | Address | Links |
        | --- | --- | --- |
        | DNS-over-TLS | `tls://root.hagezi.org:853` | [Add] |
    """.trimIndent()

    @Test
    fun `parses multi-section AdGuard markdown, deduplicates, and skips raw IPs`() {
        val entries = AdGuardCatalogParser.parse(sampleMarkdown)

        // Should have 7 valid unique entries (duplicate AdGuard Default and raw IP Quad101 skipped)
        assertEquals(7, entries.size)

        val adguardDefault = entries.find { it.hostname == "dns.adguard-dns.com" }
        assertNotNull(adguardDefault)
        assertEquals(CatalogTier.GLOBAL, adguardDefault!!.tier)
        assertTrue(DnsFeature.ADBLOCK in adguardDefault.features)
        assertTrue(DnsFeature.PRIVACY_GUIDES in adguardDefault.features)
        assertTrue(adguardDefault.recommendedByPrivacyGuides)

        val adguardFamily = entries.find { it.hostname == "family.adguard-dns.com" }!!
        assertTrue(DnsFeature.ADBLOCK in adguardFamily.features)
        assertTrue(DnsFeature.FAMILY in adguardFamily.features)

        // Negation safety: Unfiltered must NOT have ADBLOCK, FAMILY, or SECURITY
        val adguardUnfiltered = entries.find { it.hostname == "unfiltered.adguard-dns.com" }!!
        assertTrue(DnsFeature.UNFILTERED in adguardUnfiltered.features)
        assertFalse(DnsFeature.ADBLOCK in adguardUnfiltered.features)
        assertFalse(DnsFeature.FAMILY in adguardUnfiltered.features)
        assertFalse(DnsFeature.SECURITY in adguardUnfiltered.features)

        // Inline Provider extraction
        val uncensored = entries.find { it.hostname == "anycast.censurfridns.dk" }!!
        assertEquals("UncensoredDNS", uncensored.displayName)
        assertTrue(DnsFeature.PRIVACY in uncensored.features)

        // Quad9
        val quad9 = entries.find { it.hostname == "dns.quad9.net" }!!
        assertTrue(DnsFeature.SECURITY in quad9.features)
        assertTrue(DnsFeature.PRIVACY_GUIDES in quad9.features)

        // Regional EU
        val dns4eu = entries.find { it.hostname == "noads.joindns4.eu" }!!
        assertEquals(CatalogTier.REGIONAL, dns4eu.tier)
        assertTrue(DnsFeature.EUROPE in dns4eu.features)
        assertTrue(DnsFeature.ADBLOCK in dns4eu.features)
        assertTrue(DnsFeature.SECURITY in dns4eu.features)

        // Personal resolver with :853 stripped
        val hagezi = entries.find { it.hostname == "root.hagezi.org" }!!
        assertEquals(CatalogTier.PERSONAL, hagezi.tier)
        assertTrue(DnsFeature.EUROPE in hagezi.features)
    }

    @Test
    fun `parses custom JSON catalog as array and as object`() {
        val arrayJson = """
            [
              {
                "name": "Mi DNS Custom",
                "hostname": "tls://custom.example.org:853",
                "description": "Blocks ads and malware",
                "tier": "REGIONAL"
              },
              {
                "name": "Bad IP",
                "hostname": "1.1.1.1"
              }
            ]
        """.trimIndent()
        val fromArray = AdGuardCatalogParser.parse(arrayJson)
        assertEquals(1, fromArray.size)
        assertEquals("custom.example.org", fromArray[0].hostname)
        assertEquals(CatalogTier.REGIONAL, fromArray[0].tier)
        assertTrue(DnsFeature.ADBLOCK in fromArray[0].features)
        assertTrue(DnsFeature.SECURITY in fromArray[0].features)

        val objectJson = """
            {
              "entries": [
                {
                  "provider": "ControlD",
                  "variant": "Non-filtering",
                  "hostname": "p0.freedns.controld.com",
                  "sourceDescription": "Non-filtering DNS without blocking."
                }
              ]
            }
        """.trimIndent()
        val fromObj = AdGuardCatalogParser.parse(objectJson)
        assertEquals(1, fromObj.size)
        assertTrue(DnsFeature.UNFILTERED in fromObj[0].features)
        assertFalse(DnsFeature.ADBLOCK in fromObj[0].features)
    }

    @Test
    fun `built-in catalog contains at least 20 valid DoT entries with Spanish summaries`() {
        val entries = BuiltInCatalog.defaultEntries()
        assertTrue(entries.size >= 20)
        entries.forEach { entry ->
            assertTrue("Invalid host: ${entry.hostname}", DnsValidator.isValidDotHostname(entry.hostname))
            assertTrue("Empty summary for ${entry.hostname}", entry.spanishSummary.isNotBlank())
        }
    }
}
