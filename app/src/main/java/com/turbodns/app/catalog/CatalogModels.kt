package com.turbodns.app.catalog

import com.turbodns.app.data.DnsAccent
import com.turbodns.app.data.DnsProfile
import org.json.JSONArray
import org.json.JSONObject

enum class CatalogTier(val labelEs: String) {
    GLOBAL("Global"),
    REGIONAL("Regional"),
    PERSONAL("Comunitario");

    companion object {
        fun fromName(value: String?): CatalogTier {
            return entries.find { it.name.equals(value, ignoreCase = true) } ?: GLOBAL
        }
    }
}

enum class DnsFeature(val labelEs: String, val accentHex: Long) {
    ADBLOCK("Sin anuncios", 0xFF00C853),
    SECURITY("Antimalware", 0xFF7C4DFF),
    FAMILY("Control parental", 0xFFFF4081),
    PRIVACY("Privacidad", 0xFF00B8D4),
    UNFILTERED("Sin filtros", 0xFF2979FF),
    EUROPE("Europa / UE", 0xFF1E88E5),
    PRIVACY_GUIDES("Privacy Guides", 0xFF10B981);

    companion object {
        fun fromName(value: String?): DnsFeature? {
            return entries.find { it.name.equals(value, ignoreCase = true) }
        }
    }
}

data class CatalogDnsEntry(
    val id: String,
    val provider: String,
    val variant: String,
    val displayName: String,
    val hostname: String,
    val tier: CatalogTier,
    val features: List<DnsFeature>,
    val spanishSummary: String,
    val sourceDescription: String,
    val referenceUrl: String,
    val recommendedByPrivacyGuides: Boolean,
    val suggestedAccent: DnsAccent,
    val suggestedTag: String
) {
    fun toDnsProfile(): DnsProfile = DnsProfile(
        id = "cat-$hostname",
        name = displayName,
        hostname = hostname,
        tag = suggestedTag,
        description = spanishSummary,
        accent = suggestedAccent,
        isPreset = false
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("provider", provider)
        put("variant", variant)
        put("displayName", displayName)
        put("hostname", hostname)
        put("tier", tier.name)
        val featArr = JSONArray()
        features.forEach { featArr.put(it.name) }
        put("features", featArr)
        put("spanishSummary", spanishSummary)
        put("sourceDescription", sourceDescription)
        put("referenceUrl", referenceUrl)
        put("recommendedByPrivacyGuides", recommendedByPrivacyGuides)
        put("suggestedAccent", suggestedAccent.name)
        put("suggestedTag", suggestedTag)
    }

    companion object {
        fun fromJson(obj: JSONObject): CatalogDnsEntry {
            val featArr = obj.optJSONArray("features") ?: JSONArray()
            val features = buildList {
                for (i in 0 until featArr.length()) {
                    DnsFeature.fromName(featArr.optString(i))?.let { add(it) }
                }
            }
            val hostname = obj.optString("hostname", "")
            val displayName = obj.optString("displayName", obj.optString("provider", hostname))
            return CatalogDnsEntry(
                id = obj.optString("id", "cat-$hostname"),
                provider = obj.optString("provider", displayName),
                variant = obj.optString("variant", ""),
                displayName = displayName,
                hostname = hostname,
                tier = CatalogTier.fromName(obj.optString("tier", CatalogTier.GLOBAL.name)),
                features = features,
                spanishSummary = obj.optString("spanishSummary", ""),
                sourceDescription = obj.optString("sourceDescription", ""),
                referenceUrl = obj.optString("referenceUrl", ""),
                recommendedByPrivacyGuides = obj.optBoolean("recommendedByPrivacyGuides", false),
                suggestedAccent = DnsAccent.fromName(obj.optString("suggestedAccent", DnsAccent.BLUE.name)),
                suggestedTag = obj.optString("suggestedTag", "DNS Privado")
            )
        }

        fun listToJsonString(list: List<CatalogDnsEntry>): String {
            val array = JSONArray()
            list.forEach { array.put(it.toJson()) }
            return array.toString()
        }

        fun listFromJsonString(json: String): List<CatalogDnsEntry> {
            val array = JSONArray(json)
            return buildList {
                for (i in 0 until array.length()) {
                    add(fromJson(array.getJSONObject(i)))
                }
            }
        }
    }
}
