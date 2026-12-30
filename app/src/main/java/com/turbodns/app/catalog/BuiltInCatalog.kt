package com.turbodns.app.catalog

import com.turbodns.app.data.AppSettingsRepository

object BuiltInCatalog {

    private const val REF = AppSettingsRepository.DEFAULT_REFERENCE_WEB_URL

    fun defaultEntries(): List<CatalogDnsEntry> = listOf(
        entry("AdGuard DNS", "Default", "dns.adguard-dns.com", CatalogTier.GLOBAL, "Blocks ads, tracking, and phishing."),
        entry("AdGuard DNS", "Family Protection", "family.adguard-dns.com", CatalogTier.GLOBAL, "Default features + blocking adult websites + safe search."),
        entry("AdGuard DNS", "Non-filtering", "unfiltered.adguard-dns.com", CatalogTier.GLOBAL, "Provides secure resolution without filtering anything."),
        entry("Cloudflare DNS", "Standard", "1dot1dot1dot1.cloudflare-dns.com", CatalogTier.GLOBAL, "Fast privacy-focused DNS resolver without filtering."),
        entry("Cloudflare DNS", "Malware blocking only", "security.cloudflare-dns.com", CatalogTier.GLOBAL, "Blocks malware and phishing domains."),
        entry("Cloudflare DNS", "Malware and adult content blocking", "family.cloudflare-dns.com", CatalogTier.GLOBAL, "Blocks malware and adult content."),
        entry("DNS4EU", "Protective resolution with ad blocking", "noads.joindns4.eu", CatalogTier.REGIONAL, "European Union DNS resolver blocking ads, malware, and fraudulent websites."),
        entry("DNS4EU", "Protective resolution with child protection and ad blocking", "child-noads.joindns4.eu", CatalogTier.REGIONAL, "European Union DNS resolver blocking ads, malware, and adult content."),
        entry("DNS4EU", "Protective resolution", "protective.joindns4.eu", CatalogTier.REGIONAL, "European Union DNS resolver blocking malicious and fraudulent websites."),
        entry("DNS4EU", "Protective resolution with child protection", "child.joindns4.eu", CatalogTier.REGIONAL, "European Union DNS resolver with child protection and malware blocking."),
        entry("DNS4EU", "Unfiltered resolution", "unfiltered.joindns4.eu", CatalogTier.REGIONAL, "European Union fast anonymized DNS without filtering."),
        entry("Quad9 DNS", "Standard", "dns.quad9.net", CatalogTier.GLOBAL, "Privacy-focused anycast DNS blocking phishing, spyware, and malware with DNSSEC."),
        entry("Quad9 DNS", "Unsecured", "dns10.quad9.net", CatalogTier.GLOBAL, "Quad9 DNSSEC without security blocklists."),
        entry("Google DNS", "", "dns.google", CatalogTier.GLOBAL, "Free global DNS resolution service by Google without filtering."),
        entry("ControlD", "Block malware + ads", "p2.freedns.controld.com", CatalogTier.GLOBAL, "Blocks malware, ads, and trackers with no logging."),
        entry("ControlD", "Block malware + ads + social", "p3.freedns.controld.com", CatalogTier.GLOBAL, "Blocks malware, ads, trackers, and social media."),
        entry("ControlD", "Block malware", "p1.freedns.controld.com", CatalogTier.GLOBAL, "Blocks malware and threats."),
        entry("ControlD", "Non-filtering", "p0.freedns.controld.com", CatalogTier.GLOBAL, "Non-filtering fast encrypted DNS."),
        entry("CleanBrowsing", "Family Filter", "family-filter-dns.cleanbrowsing.org", CatalogTier.GLOBAL, "Blocks adult, explicit sites, proxies, and enforces safe search."),
        entry("CleanBrowsing", "Security Filter", "security-filter-dns.cleanbrowsing.org", CatalogTier.GLOBAL, "Blocks phishing, spam, and malicious domains."),
        entry("Cisco OpenDNS", "Standard", "dns.opendns.com", CatalogTier.GLOBAL, "Reliable DNS with phishing and malware protection."),
        entry("Cisco OpenDNS", "FamilyShield", "familyshield.opendns.com", CatalogTier.GLOBAL, "Blocks adult content and malicious domains."),
        entry("Mullvad DNS", "Adblock", "adblock.dns.mullvad.net", CatalogTier.REGIONAL, "Sweden no-logging encrypted DNS blocking ads and trackers."),
        entry("Mullvad DNS", "Base", "base.dns.mullvad.net", CatalogTier.REGIONAL, "Sweden no-logging encrypted DNS blocking ads, trackers, and malware."),
        entry("NextDNS", "Ultra-low latency", "dns.nextdns.io", CatalogTier.GLOBAL, "Public no-logging resolver with ultra-low latency."),
        entry("DNS.SB", "", "dot.sb", CatalogTier.GLOBAL, "Free DNS without logging and with DNSSEC enabled."),
        entry("Surfshark DNS", "", "dns.surfsharkdns.com", CatalogTier.GLOBAL, "Doesn't log, track, or sell your data."),
        entry("Wikimedia DNS", "", "wikimedia-dns.org", CatalogTier.GLOBAL, "Public privacy-focused DoT resolver run by Wikimedia Foundation."),
        entry("Digitale Gesellschaft DNS", "", "dns.digitale-gesellschaft.ch", CatalogTier.REGIONAL, "Public privacy resolver hosted in Zurich, Switzerland."),
        entry("LibreDNS", "", "dot.libredns.gr", CatalogTier.REGIONAL, "Public encrypted DNS service run by LibreOps in Europe.")
    )

    private fun entry(
        provider: String,
        variant: String,
        hostname: String,
        tier: CatalogTier,
        sourceDesc: String
    ): CatalogDnsEntry = DnsCatalogClassifier.classify(
        provider = provider,
        variant = variant,
        hostname = hostname,
        tier = tier,
        rawDescription = sourceDesc,
        referenceUrl = "$REF#${AdGuardCatalogParser.slugify(provider)}"
    )
}
