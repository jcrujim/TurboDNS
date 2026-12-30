package com.turbodns.app.data

import android.content.Context
import android.content.SharedPreferences

enum class OffDnsMode(
    val systemValue: String,
    val labelEs: String,
    val descriptionEs: String
) {
    OFF(
        systemValue = "off",
        labelEs = "Desactivado",
        descriptionEs = "Desactiva el DNS privado y usa la DNS de tu Wi-Fi o operadora"
    ),
    OPPORTUNISTIC(
        systemValue = "opportunistic",
        labelEs = "Automático",
        descriptionEs = "Modo por defecto de Pixel: cifra el DNS si la red lo permite"
    );

    companion object {
        fun fromSystemValue(value: String?): OffDnsMode {
            return entries.find { it.systemValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: OFF
        }
    }
}

class AppSettingsRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getOffDnsMode(): OffDnsMode {
        return OffDnsMode.fromSystemValue(prefs.getString(KEY_OFF_DNS_MODE, OffDnsMode.OFF.systemValue))
    }

    fun setOffDnsMode(mode: OffDnsMode) {
        prefs.edit().putString(KEY_OFF_DNS_MODE, mode.systemValue).apply()
    }

    fun getCatalogUrl(): String {
        val saved = prefs.getString(KEY_CATALOG_URL, null)?.trim()
        return if (saved.isNullOrEmpty()) DEFAULT_CATALOG_URL else saved
    }

    fun setCatalogUrl(url: String) {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) {
            resetCatalogUrl()
        } else {
            prefs.edit().putString(KEY_CATALOG_URL, trimmed).apply()
        }
    }

    fun resetCatalogUrl() {
        prefs.edit().putString(KEY_CATALOG_URL, DEFAULT_CATALOG_URL).apply()
    }

    fun getShowPersonalResolvers(): Boolean {
        return prefs.getBoolean(KEY_SHOW_PERSONAL, false)
    }

    fun setShowPersonalResolvers(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_PERSONAL, show).apply()
    }

    fun getLastCatalogSyncMillis(): Long {
        return prefs.getLong(KEY_LAST_SYNC_MILLIS, 0L)
    }

    fun setLastCatalogSyncMillis(ts: Long) {
        prefs.edit().putLong(KEY_LAST_SYNC_MILLIS, ts).apply()
    }

    companion object {
        private const val PREFS_NAME = "turbodns_settings"
        private const val KEY_OFF_DNS_MODE = "off_dns_mode"
        private const val KEY_CATALOG_URL = "catalog_source_url"
        private const val KEY_SHOW_PERSONAL = "show_personal_resolvers"
        private const val KEY_LAST_SYNC_MILLIS = "last_catalog_sync_millis"

        const val DEFAULT_CATALOG_URL =
            "https://raw.githubusercontent.com/AdguardTeam/KnowledgeBaseDNS/master/docs/general/dns-providers.md"
        const val DEFAULT_REFERENCE_WEB_URL =
            "https://adguard-dns.io/kb/es/general/dns-providers/"
    }
}
