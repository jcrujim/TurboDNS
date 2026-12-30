package com.turbodns.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class BackupPayload(
    val profiles: List<DnsProfile>,
    val activeProfileId: String? = null,
    val offMode: OffDnsMode? = null,
    val catalogUrl: String? = null
)

data class BackupImportResult(
    val profiles: List<DnsProfile>,
    val addedOrUpdatedCount: Int,
    val skippedCount: Int,
    val offMode: OffDnsMode? = null,
    val catalogUrl: String? = null
)

object ProfileBackupCodec {

    private const val BACKUP_APP = "TurboDNS"
    private const val BACKUP_VERSION = 3

    fun exportToJson(
        profiles: List<DnsProfile>,
        activeProfileId: String?,
        offMode: OffDnsMode?,
        catalogUrl: String?,
        exportedAtMillis: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject().apply {
            put("app", BACKUP_APP)
            put("version", BACKUP_VERSION)
            put("exportedAt", exportedAtMillis)
            if (!activeProfileId.isNullOrBlank()) {
                put("activeProfileId", activeProfileId)
            }
            if (offMode != null) {
                put("offMode", offMode.systemValue)
            }
            if (!catalogUrl.isNullOrBlank()) {
                put("catalogUrl", catalogUrl.trim())
            }
            val array = JSONArray()
            profiles.forEach { array.put(it.toJson()) }
            put("profiles", array)
        }
        return root.toString(2)
    }

    fun importFromJson(
        json: String,
        existing: List<DnsProfile>
    ): BackupImportResult {
        val trimmed = json.trim()
        if (trimmed.isEmpty()) {
            throw IllegalArgumentException("El archivo JSON está vacío")
        }

        val profilesArray: JSONArray
        var offMode: OffDnsMode? = null
        var catalogUrl: String? = null

        if (trimmed.startsWith("[")) {
            profilesArray = JSONArray(trimmed)
        } else {
            val root = JSONObject(trimmed)
            profilesArray = root.optJSONArray("profiles")
                ?: throw IllegalArgumentException("El archivo no contiene la lista 'profiles'")
            val rawOff = root.optString("offMode", "")
            if (rawOff.isNotBlank()) {
                offMode = OffDnsMode.fromSystemValue(rawOff)
            }
            val rawCatalog = root.optString("catalogUrl", "").trim()
            if (rawCatalog.startsWith("https://") || rawCatalog.startsWith("http://")) {
                catalogUrl = rawCatalog
            }
        }

        val merged = existing.toMutableList()
        var addedOrUpdated = 0
        var skipped = 0

        for (i in 0 until profilesArray.length()) {
            val item = profilesArray.optJSONObject(i)
            if (item == null) {
                skipped++
                continue
            }

            val rawName = item.optString("name", "").trim()
            val rawHost = item.optString("hostname", "").trim()
            val normalizedHost = DnsValidator.normalizeHostname(rawHost)
            if (DnsValidator.validate(rawName, normalizedHost) != null) {
                skipped++
                continue
            }

            val rawId = item.optString("id", "").trim()
            val existingIdx = merged.indexOfFirst {
                it.hostname.equals(normalizedHost, ignoreCase = true)
            }

            val profile = DnsProfile(
                id = when {
                    existingIdx >= 0 -> merged[existingIdx].id
                    rawId.isNotEmpty() -> rawId
                    else -> UUID.randomUUID().toString()
                },
                name = rawName,
                hostname = normalizedHost,
                tag = item.optString("tag", "Personalizada").trim().ifEmpty { "Personalizada" },
                description = item.optString("description", "").trim(),
                accent = DnsAccent.fromName(item.optString("accent", "BLUE")),
                isPreset = item.optBoolean("isPreset", false)
            )

            if (existingIdx >= 0) {
                merged[existingIdx] = profile
            } else {
                merged.add(profile)
            }
            addedOrUpdated++
        }

        return BackupImportResult(
            profiles = merged,
            addedOrUpdatedCount = addedOrUpdated,
            skippedCount = skipped,
            offMode = offMode,
            catalogUrl = catalogUrl
        )
    }
}
