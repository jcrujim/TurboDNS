package com.turbodns.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class DnsAccent(val hex: Long, val label: String) {
    ORANGE(0xFFFF6D00, "Naranja"),
    EMERALD(0xFF00C853, "Verde"),
    BLUE(0xFF2979FF, "Azul"),
    PURPLE(0xFF7C4DFF, "Morado"),
    CYAN(0xFF00B8D4, "Cian"),
    PINK(0xFFFF4081, "Rosa");

    companion object {
        fun fromName(name: String?): DnsAccent {
            return entries.find { it.name == name } ?: BLUE
        }
    }
}

data class DnsProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val hostname: String,
    val tag: String = "Personalizada",
    val description: String = "",
    val accent: DnsAccent = DnsAccent.BLUE,
    val isPreset: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("hostname", hostname)
        put("tag", tag)
        put("description", description)
        put("accent", accent.name)
        put("isPreset", isPreset)
    }

    companion object {
        fun fromJson(obj: JSONObject): DnsProfile {
            return DnsProfile(
                id = obj.optString("id", UUID.randomUUID().toString()),
                name = obj.optString("name", "DNS"),
                hostname = obj.optString("hostname", "dns.google"),
                tag = obj.optString("tag", "Personalizada"),
                description = obj.optString("description", ""),
                accent = DnsAccent.fromName(obj.optString("accent", "BLUE")),
                isPreset = obj.optBoolean("isPreset", false)
            )
        }

        fun listToJsonString(list: List<DnsProfile>): String {
            val array = JSONArray()
            list.forEach { array.put(it.toJson()) }
            return array.toString()
        }

        fun listFromJsonString(json: String): List<DnsProfile> {
            val array = JSONArray(json)
            return buildList {
                for (i in 0 until array.length()) {
                    add(fromJson(array.getJSONObject(i)))
                }
            }
        }

        fun defaultPresets(): List<DnsProfile> = listOf(
            DnsProfile(
                id = "dot-adguard",
                name = "AdGuard DNS",
                hostname = "dns.adguard-dns.com",
                tag = "Sin anuncios",
                description = "Bloquea anuncios y rastreadores en todo el móvil",
                accent = DnsAccent.EMERALD,
                isPreset = true
            ),
            DnsProfile(
                id = "dot-cloudflare",
                name = "Cloudflare",
                hostname = "1dot1dot1dot1.cloudflare-dns.com",
                tag = "Ultra rápida",
                description = "Máxima velocidad y privacidad sin registros",
                accent = DnsAccent.ORANGE,
                isPreset = true
            ),
            DnsProfile(
                id = "dot-google",
                name = "Google DNS",
                hostname = "dns.google",
                tag = "Estable",
                description = "Clásica, global y súper fiable",
                accent = DnsAccent.BLUE,
                isPreset = true
            ),
            DnsProfile(
                id = "dot-quad9",
                name = "Quad9",
                hostname = "dns.quad9.net",
                tag = "Seguridad",
                description = "Protección contra malware y phishing",
                accent = DnsAccent.PURPLE,
                isPreset = true
            ),
            DnsProfile(
                id = "dot-mullvad-adblock",
                name = "Mullvad Adblock",
                hostname = "adblock.dns.mullvad.net",
                tag = "Privacidad",
                description = "Privacidad estricta + bloqueo de rastreadores",
                accent = DnsAccent.CYAN,
                isPreset = true
            ),
            DnsProfile(
                id = "dot-controld",
                name = "Control D",
                hostname = "p2.freedns.controld.com",
                tag = "Filtro",
                description = "Bloquea anuncios, rastreadores y malware",
                accent = DnsAccent.PINK,
                isPreset = true
            )
        )
    }
}

object DnsValidator {
    private val HOSTNAME_REGEX = Regex(
        "^(?=.{1,253}$)[a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?(\\.[a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)+$"
    )
    private val IPV4_REGEX = Regex(
        "^((25[0-5]|2[0-4]\\d|1\\d{2}|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d{2}|[1-9]?\\d)$"
    )

    fun normalizeHostname(raw: String): String {
        val noScheme = raw.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("tls://")
            .substringBefore("/")
            .trim()
            .lowercase()
        return if (noScheme.endsWith(":853")) {
            noScheme.removeSuffix(":853")
        } else {
            noScheme
        }
    }

    fun isValidDotHostname(hostname: String): Boolean {
        val cleaned = hostname.trim()
        if (IPV4_REGEX.matches(cleaned)) return false
        return HOSTNAME_REGEX.matches(cleaned)
    }

    /**
     * Returns null if valid, or a Spanish error message if invalid.
     */
    fun validate(name: String, hostname: String): String? {
        if (name.isBlank()) return "Ponle un nombre a esta DNS"
        val cleaned = normalizeHostname(hostname)
        if (cleaned.isEmpty()) {
            return "Introduce el hostname de la DNS privada (ej: dns.adguard-dns.com)"
        }
        if (IPV4_REGEX.matches(cleaned)) {
            return "El DNS privado de Android usa un dominio (ej: dns.google), no una IP numérica"
        }
        if (!isValidDotHostname(cleaned)) {
            return "Hostname no válido (ej: dns.adguard-dns.com)"
        }
        return null
    }
}
