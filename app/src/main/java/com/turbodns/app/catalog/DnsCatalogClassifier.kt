package com.turbodns.app.catalog

import com.turbodns.app.data.DnsAccent

object DnsCatalogClassifier {

    private val PRIVACY_GUIDES_PROVIDERS = listOf(
        "quad9", "cloudflare", "adguard", "controld", "control d", "nextdns", "mullvad"
    )

    private val UNFILTERED_HOST_HINTS = listOf(
        "p0.freedns.controld.com",
        "one.one.one.one",
        "1dot1dot1dot1.cloudflare-dns.com",
        "dns.google",
        "basic.rethinkdns.com",
        "max.rethinkdns.com",
        "unfiltered.",
        "sandbox.opendns.com",
        "dns10.quad9.net",
        "private.canadianshield.cira.ca",
        "dot-pure.onedns.net"
    )

    private val UNFILTERED_TEXT_HINTS = listOf(
        "unfiltered",
        "non-filtering",
        "non filtering",
        "sin filtrado",
        "sin filtro",
        "don't filter",
        "doesn't filter",
        "do not filter",
        "no traffic filtering",
        "without blocking",
        "dns resolution only",
        "don't provide security blocklists",
        "no blocking",
        "vanilla"
    )

    private val ADBLOCK_HINTS = listOf(
        "ad block",
        "ad-block",
        "adblock",
        "blocks ads",
        "block ads",
        "blocking ads",
        "blocking most ads",
        "ad filtering",
        "hiding website and in-app ads",
        "hide website and in-app ads",
        "filter ads",
        "noads",
        "oisd",
        "hagezi",
        "p2.freedns",
        "p3.freedns",
        "openbld",
        "ads.dns",
        "strict.dns",
        "decloudus",
        "adguard-dns.com",
        "dot.libredns.gr" // only ads variant handled carefully below
    )

    private val FAMILY_HINTS = listOf(
        "family",
        "child",
        "adult",
        "porn",
        "kids",
        "parental",
        "safe search",
        "safesearch",
        "internetsehat",
        "protección familiar",
        "familyshield",
        "inappropriate",
        "explicit"
    )

    private val SECURITY_HINTS = listOf(
        "malware",
        "phishing",
        "threat",
        "security",
        "antivirus",
        "protective",
        "spyware",
        "fraudulent",
        "malicious",
        "p1.freedns",
        "p2.freedns",
        "p3.freedns",
        "safe.dot",
        "protected.canadianshield",
        "cert-ee",
        "cert.ee",
        "dns.opendns.com",
        "dns.quad9.net",
        "dns11.quad9.net"
    )

    private val PRIVACY_HINTS = listOf(
        "no-log",
        "no log",
        "no-logging",
        "no logging",
        "zero-logging",
        "zero log",
        "without logging",
        "doesn't log",
        "does not store logs",
        "does not log",
        "privacy",
        "dnssec",
        "uncensored",
        "mullvad",
        "quad9",
        "cloudflare",
        "dns.sb",
        "dot.sb",
        "surfshark",
        "wikimedia",
        "dns4eu",
        "joindns4.eu",
        "digitale gesellschaft",
        "switch",
        "applied privacy",
        "libredns",
        "ahadns",
        "nextdns",
        "censurfridns",
        "dnsprivacy"
    )

    private val EUROPE_HINTS = listOf(
        "european union",
        "eu-based",
        "eu ",
        "joindns4.eu",
        "dns4eu",
        "switzerland",
        "zurich",
        "swiss",
        "germany",
        "falkenstein",
        "nuremberg",
        "netherlands",
        "sweden",
        "mullvad",
        "estonia",
        "czech",
        "austria",
        "denmark",
        "united kingdom",
        "uk dns",
        "greece",
        "finland",
        "helsinki",
        "slovenia",
        "hagezi",
        "libredns",
        "ffmuc",
        "hostux"
    )

    private val EUROPE_TLDS = listOf(
        ".eu", ".ch", ".de", ".nl", ".se", ".ee", ".cz", ".at", ".dk", ".uk", ".gr", ".fi", ".si", ".fr"
    )

    private val CURATED_SUMMARIES: Map<String, String> = mapOf(
        "dns.adguard-dns.com" to "Bloquea anuncios, rastreadores y phishing en todo el móvil. Ideal para el día a día.",
        "family.adguard-dns.com" to "Todo lo de AdGuard normal más bloqueo de contenido adulto y Búsqueda Segura.",
        "unfiltered.adguard-dns.com" to "Conexión cifrada de AdGuard sin bloquear ningún dominio ni anuncio.",
        "one.one.one.one" to "DNS ultra rápida de Cloudflare centrada en privacidad, sin filtrado ni registros personales.",
        "1dot1dot1dot1.cloudflare-dns.com" to "DNS ultra rápida de Cloudflare centrada en privacidad, sin filtrado ni registros personales.",
        "security.cloudflare-dns.com" to "Cloudflare rápido con bloqueo automático de malware y sitios de phishing.",
        "family.cloudflare-dns.com" to "Cloudflare con bloqueo de malware, phishing y contenido para adultos.",
        "dns.google" to "DNS público de Google: global, muy estable y sin filtrado de contenido.",
        "dns.quad9.net" to "Alta privacidad con bloqueo de malware/phishing y validación DNSSEC.",
        "dns10.quad9.net" to "Quad9 sin listas de bloqueo de seguridad, pero con cifrado y DNSSEC.",
        "dns11.quad9.net" to "Quad9 con bloqueo de malware y soporte ECS para mejorar la velocidad en CDN.",
        "p0.freedns.controld.com" to "Control D gratuito sin filtros ni registros: solo resolución cifrada rápida.",
        "p1.freedns.controld.com" to "Control D gratuito con bloqueo de malware y amenazas.",
        "p2.freedns.controld.com" to "Control D gratuito que bloquea malware, anuncios y rastreadores.",
        "p3.freedns.controld.com" to "Control D gratuito: bloquea malware, anuncios, rastreadores y redes sociales.",
        "protective.joindns4.eu" to "DNS público europeo (DNS4EU) con protección contra malware y fraude.",
        "child.joindns4.eu" to "DNS europeo (DNS4EU) con protección antimalware y filtro infantil.",
        "noads.joindns4.eu" to "DNS europeo (DNS4EU) que bloquea anuncios, malware y rastreadores.",
        "child-noads.joindns4.eu" to "DNS europeo (DNS4EU) completo: antimalware, sin anuncios y protección infantil.",
        "unfiltered.joindns4.eu" to "DNS europeo (DNS4EU) rápido y anonimizado sin ningún filtrado.",
        "family-filter-dns.cleanbrowsing.org" to "Control parental estricto: bloquea contenido adulto, proxies/VPN y fuerza modo seguro.",
        "adult-filter-dns.cleanbrowsing.org" to "Bloquea sitios para adultos, phishing y malware sin ser tan estricto como Family.",
        "security-filter-dns.cleanbrowsing.org" to "Bloquea phishing, spam y dominios maliciosos sin filtrar contenido adulto.",
        "dns.opendns.com" to "OpenDNS de Cisco: muy fiable con protección básica contra malware y phishing.",
        "familyshield.opendns.com" to "OpenDNS FamilyShield: bloquea contenido para adultos y amenazas.",
        "sandbox.opendns.com" to "OpenDNS sin ningún tipo de filtrado de contenido.",
        "adblock.dns.mullvad.net" to "Mullvad (Suecia): privacidad estricta sin registros con bloqueo de anuncios y rastreadores.",
        "base.dns.mullvad.net" to "Mullvad (Suecia): bloquea anuncios, rastreadores y malware sin registros.",
        "family.dns.mullvad.net" to "Mullvad (Suecia): anuncios, rastreadores, malware y contenido para adultos.",
        "all.dns.mullvad.net" to "Mullvad (Suecia): bloqueo total (anuncios, malware, adulto, apuestas y redes sociales).",
        "dns.mullvad.net" to "Mullvad (Suecia): DNS cifrado sin registros ni bloqueos.",
        "dns.nextdns.io" to "Endpoint público de NextDNS de muy baja latencia y sin registros.",
        "anycast.dns.nextdns.io" to "Endpoint anycast público de NextDNS sin filtrado ni registros.",
        "dot.sb" to "DNS.SB: rápido, sin registros, compatible con DNSSEC y sin filtrado.",
        "dns.surfsharkdns.com" to "DNS público de Surfshark sin registros, sin rastreo y sin filtrado.",
        "wikimedia-dns.org" to "DNS sin ánimo de lucro operado por la Fundación Wikimedia con énfasis en privacidad.",
        "ada.openbld.net" to "OpenBLD adaptativo: bloquea la mayoría de anuncios, rastreadores y phishing sin romper webs.",
        "ric.openbld.net" to "OpenBLD estricto: bloqueo agresivo de anuncios, marketing, rastreadores y malware.",
        "private.canadianshield.cira.ca" to "CIRA Canadian Shield en modo privado: solo resolución DNS cifrada sin bloqueos.",
        "protected.canadianshield.cira.ca" to "CIRA Canadian Shield: protección contra phishing, malware y ransomware.",
        "family.canadianshield.cira.ca" to "CIRA Canadian Shield familiar: antimalware más bloqueo de contenido adulto.",
        "dns.digitale-gesellschaft.ch" to "Operado por Digital Society en Suiza: enfocado en privacidad y sin filtrado.",
        "dns.switch.ch" to "DNS público suizo operado por SWITCH con altos estándares de fiabilidad.",
        "dot.libredns.gr" to "LibreDNS (LibreOps, Grecia): DNS cifrado sin registros orientado a la privacidad.",
        "root.hagezi.org" to "Servidor comunitario europeo HaGeZi (Alemania) con listas avanzadas contra anuncios y rastreo.",
        "wurzn.hagezi.org" to "Servidor comunitario europeo HaGeZi (Núremberg) con filtrado contra anuncios y malware.",
        "juuri.hagezi.org" to "Servidor comunitario europeo HaGeZi (Finlandia) con filtrado contra anuncios y malware."
    )

    fun classify(
        provider: String,
        variant: String,
        hostname: String,
        tier: CatalogTier,
        rawDescription: String,
        referenceUrl: String,
        displayNameOverride: String? = null
    ): CatalogDnsEntry {
        val cleanHost = hostname.trim().lowercase()
        val cleanProvider = provider.trim()
        val cleanVariant = variant.trim()
        val lowerProvider = cleanProvider.lowercase()
        val lowerVariant = cleanVariant.lowercase()
        val lowerDesc = rawDescription.lowercase()
        val combinedText = "$lowerProvider $lowerVariant $cleanHost $lowerDesc"

        val displayName = displayNameOverride?.takeIf { it.isNotBlank() } ?: buildDisplayName(cleanProvider, cleanVariant)

        val recommendedByPrivacyGuides = PRIVACY_GUIDES_PROVIDERS.any { lowerProvider.contains(it) || cleanHost.contains(it) }

        val isUnfiltered = UNFILTERED_HOST_HINTS.any { cleanHost == it || cleanHost.startsWith(it) || cleanHost.contains("unfiltered.") } ||
            UNFILTERED_TEXT_HINTS.any { lowerVariant.contains(it) } ||
            (UNFILTERED_TEXT_HINTS.any { lowerDesc.contains(it) } &&
                !lowerVariant.contains("adblock") &&
                !lowerVariant.contains("ad block") &&
                !lowerVariant.contains("family") &&
                !lowerVariant.contains("malware") &&
                !lowerVariant.contains("protective") &&
                !lowerVariant.contains("noads"))

        val features = mutableListOf<DnsFeature>()

        if (isUnfiltered) {
            features.add(DnsFeature.UNFILTERED)
        } else {
            val isAdguardFiltered = cleanHost == "dns.adguard-dns.com" || cleanHost == "family.adguard-dns.com"
            val isAdblock = isAdguardFiltered ||
                (cleanHost != "dot.libredns.gr" && ADBLOCK_HINTS.any { combinedText.contains(it) }) ||
                lowerVariant.contains("adblock") ||
                lowerVariant.contains("ad filtering") ||
                lowerVariant.contains("noads")

            val isFamily = FAMILY_HINTS.any { combinedText.contains(it) } &&
                !lowerDesc.contains("without adult-content filtering") &&
                !lowerDesc.contains("without adult content filtering") &&
                !lowerDesc.contains("sin filtrar contenido adulto")

            val isSecurity = isAdguardFiltered ||
                (SECURITY_HINTS.any { combinedText.contains(it) } && !cleanHost.contains("dns10.quad9.net"))

            if (isAdblock) features.add(DnsFeature.ADBLOCK)
            if (isFamily) features.add(DnsFeature.FAMILY)
            if (isSecurity) features.add(DnsFeature.SECURITY)
        }

        val isPrivacy = PRIVACY_HINTS.any { combinedText.contains(it) }
        if (isPrivacy) features.add(DnsFeature.PRIVACY)

        val isEurope = EUROPE_HINTS.any { combinedText.contains(it) } ||
            EUROPE_TLDS.any { cleanHost.endsWith(it) }
        if (isEurope) features.add(DnsFeature.EUROPE)

        if (recommendedByPrivacyGuides) {
            features.add(DnsFeature.PRIVACY_GUIDES)
        }

        if (features.none { it == DnsFeature.ADBLOCK || it == DnsFeature.FAMILY || it == DnsFeature.SECURITY || it == DnsFeature.UNFILTERED }) {
            features.add(0, DnsFeature.UNFILTERED)
        }

        val spanishSummary = CURATED_SUMMARIES[cleanHost]
            ?: buildDynamicSpanishSummary(features, tier, cleanProvider)

        val (suggestedAccent, suggestedTag) = pickAccentAndTag(features)

        return CatalogDnsEntry(
            id = "cat-$cleanHost",
            provider = cleanProvider,
            variant = cleanVariant,
            displayName = displayName,
            hostname = cleanHost,
            tier = tier,
            features = features.distinct(),
            spanishSummary = spanishSummary,
            sourceDescription = rawDescription.trim(),
            referenceUrl = referenceUrl,
            recommendedByPrivacyGuides = recommendedByPrivacyGuides,
            suggestedAccent = suggestedAccent,
            suggestedTag = suggestedTag
        )
    }

    private fun buildDisplayName(provider: String, variant: String): String {
        val base = provider.replace(Regex("\\s+DNS$", RegexOption.IGNORE_CASE), "").trim()
            .ifEmpty { provider }
        if (variant.isBlank()) return provider
        val lowerVar = variant.lowercase()
        val niceVariant = when {
            lowerVar == "default" || lowerVar == "predeterminado" || lowerVar == "standard" -> ""
            lowerVar.contains("non-filtering") || lowerVar.contains("unfiltered") || lowerVar.contains("sin filtrado") -> "Sin filtros"
            lowerVar.contains("family protection") || lowerVar.contains("protección familiar") || lowerVar == "family" || lowerVar == "family filter" -> "Familiar"
            lowerVar.contains("adult filter") || lowerVar.contains("adult content") -> "Filtro adulto"
            lowerVar.contains("malware blocking only") || lowerVar == "block malware" -> "Antimalware"
            lowerVar.contains("malware and adult") -> "Familiar"
            lowerVar.contains("block malware + ads + social") -> "Bloqueo social"
            lowerVar.contains("block malware + ads") -> "Sin anuncios"
            lowerVar.contains("protective resolution with child protection and ad blocking") -> "Infantil + Adblock"
            lowerVar.contains("protective resolution with child protection") -> "Infantil"
            lowerVar.contains("protective resolution with ad blocking") -> "Sin anuncios"
            lowerVar.contains("protective resolution") -> "Protección"
            lowerVar.contains("security") || lowerVar.contains("seguridad") -> "Seguridad"
            lowerVar.contains("unsecured") -> "Sin filtros"
            lowerVar.contains("ecs") -> "ECS"
            else -> variant.take(26)
        }
        return if (niceVariant.isEmpty() || base.equals(niceVariant, ignoreCase = true)) {
            provider
        } else {
            "$base · $niceVariant"
        }
    }

    private fun buildDynamicSpanishSummary(
        features: List<DnsFeature>,
        tier: CatalogTier,
        provider: String
    ): String {
        val blocks = mutableListOf<String>()
        if (DnsFeature.ADBLOCK in features) blocks.add("anuncios y rastreadores")
        if (DnsFeature.SECURITY in features) blocks.add("malware y phishing")
        if (DnsFeature.FAMILY in features) blocks.add("contenido para adultos")

        val baseSentence = if (DnsFeature.UNFILTERED in features && blocks.isEmpty()) {
            "$provider ofrece resolución DNS cifrada sin filtros ni bloqueos."
        } else if (blocks.isNotEmpty()) {
            val joined = when (blocks.size) {
                1 -> blocks[0]
                2 -> "${blocks[0]} y ${blocks[1]}"
                else -> "${blocks[0]}, ${blocks[1]} y ${blocks[2]}"
            }
            "Bloquea $joined mediante DNS cifrado."
        } else {
            "Servidor DNS cifrado compatible con Android Private DNS."
        }

        val extras = mutableListOf<String>()
        if (DnsFeature.PRIVACY in features) extras.add("enfocado en privacidad")
        if (DnsFeature.EUROPE in features) extras.add("ubicado en Europa")
        if (tier == CatalogTier.PERSONAL) extras.add("servidor comunitario")

        return if (extras.isEmpty()) {
            baseSentence
        } else {
            "$baseSentence (${extras.joinToString(", ").replaceFirstChar { it.uppercase() }})."
        }
    }

    private fun pickAccentAndTag(features: List<DnsFeature>): Pair<DnsAccent, String> {
        return when {
            DnsFeature.FAMILY in features -> DnsAccent.PINK to "Control parental"
            DnsFeature.ADBLOCK in features -> DnsAccent.EMERALD to "Sin anuncios"
            DnsFeature.SECURITY in features -> DnsAccent.PURPLE to "Antimalware"
            DnsFeature.EUROPE in features -> DnsAccent.BLUE to "Europa"
            DnsFeature.PRIVACY in features -> DnsAccent.CYAN to "Privacidad"
            DnsFeature.UNFILTERED in features -> DnsAccent.ORANGE to "Sin filtros"
            else -> DnsAccent.BLUE to "DNS Privado"
        }
    }
}
