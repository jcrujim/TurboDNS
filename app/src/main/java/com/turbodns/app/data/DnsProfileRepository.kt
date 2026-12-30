package com.turbodns.app.data

import android.content.Context
import android.content.SharedPreferences

class DnsProfileRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getProfiles(): List<DnsProfile> {
        val raw = prefs.getString(KEY_PROFILES, null)
        if (raw.isNullOrBlank()) {
            val defaults = DnsProfile.defaultPresets()
            saveProfiles(defaults)
            if (prefs.getString(KEY_ACTIVE_ID, null) == null) {
                setActiveProfileId(defaults.first().id)
            }
            return defaults
        }
        return try {
            val parsed = DnsProfile.listFromJsonString(raw)
            if (parsed.isEmpty()) DnsProfile.defaultPresets() else parsed
        } catch (_: Exception) {
            DnsProfile.defaultPresets()
        }
    }

    fun saveProfiles(profiles: List<DnsProfile>) {
        prefs.edit().putString(KEY_PROFILES, DnsProfile.listToJsonString(profiles)).apply()
    }

    fun getActiveProfileId(): String {
        val id = prefs.getString(KEY_ACTIVE_ID, null)
        if (!id.isNullOrBlank()) return id
        val first = getProfiles().first().id
        setActiveProfileId(first)
        return first
    }

    fun setActiveProfileId(id: String) {
        prefs.edit().putString(KEY_ACTIVE_ID, id).apply()
    }

    fun getActiveProfile(): DnsProfile {
        val profiles = getProfiles()
        val activeId = getActiveProfileId()
        return profiles.find { it.id == activeId } ?: profiles.first()
    }

    fun addOrUpdateProfile(profile: DnsProfile): List<DnsProfile> {
        val current = getProfiles().toMutableList()
        val idx = current.indexOfFirst { it.id == profile.id }
        if (idx >= 0) {
            current[idx] = profile
        } else {
            current.add(0, profile)
        }
        saveProfiles(current)
        return current
    }

    fun deleteProfile(id: String): List<DnsProfile> {
        val current = getProfiles().filterNot { it.id == id }
        val nonEmpty = if (current.isEmpty()) DnsProfile.defaultPresets() else current
        saveProfiles(nonEmpty)
        if (getActiveProfileId() == id) {
            setActiveProfileId(nonEmpty.first().id)
        }
        return nonEmpty
    }

    companion object {
        private const val PREFS_NAME = "turbodns_prefs"
        private const val KEY_PROFILES = "saved_dot_profiles_v2_json"
        private const val KEY_ACTIVE_ID = "active_dot_profile_v2_id"
    }
}
