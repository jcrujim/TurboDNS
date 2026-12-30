package com.turbodns.app.catalog

import android.content.Context
import android.content.SharedPreferences
import com.turbodns.app.data.AppSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

data class CatalogSyncResult(
    val entries: List<CatalogDnsEntry>,
    val syncedAtMillis: Long
)

class CatalogRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val settings = AppSettingsRepository(appContext)

    fun getCachedEntries(): List<CatalogDnsEntry> {
        val raw = prefs.getString(KEY_ENTRIES_JSON, null)
        if (raw.isNullOrBlank()) return BuiltInCatalog.defaultEntries()
        return try {
            val parsed = CatalogDnsEntry.listFromJsonString(raw)
            if (parsed.isEmpty()) BuiltInCatalog.defaultEntries() else parsed
        } catch (_: Exception) {
            BuiltInCatalog.defaultEntries()
        }
    }

    private fun saveEntries(entries: List<CatalogDnsEntry>) {
        prefs.edit().putString(KEY_ENTRIES_JSON, CatalogDnsEntry.listToJsonString(entries)).apply()
    }

    suspend fun refreshFromWeb(
        url: String = settings.getCatalogUrl(),
        referenceWebUrl: String = AppSettingsRepository.DEFAULT_REFERENCE_WEB_URL
    ): Result<CatalogSyncResult> = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val trimmedUrl = url.trim()
            if (!trimmedUrl.startsWith("https://") && !trimmedUrl.startsWith("http://")) {
                return@withContext Result.failure(
                    IllegalArgumentException("La URL del catálogo debe empezar por https:// o http://")
                )
            }

            connection = (URL(trimmedUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 10_000
                readTimeout = 15_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "TurboDNS/3.0 Android")
                setRequestProperty("Accept", "text/plain, text/markdown, application/json, */*")
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException("El servidor respondió con código HTTP $code")
                )
            }

            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val parsed = AdGuardCatalogParser.parse(body, referenceWebUrl)
            if (parsed.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("No se encontraron DNS DoT válidas en la fuente")
                )
            }

            val now = System.currentTimeMillis()
            saveEntries(parsed)
            settings.setLastCatalogSyncMillis(now)
            Result.success(CatalogSyncResult(entries = parsed, syncedAtMillis = now))
        } catch (e: Exception) {
            val msg = e.message?.takeIf { it.isNotBlank() } ?: "Error de conexión"
            Result.failure(IllegalStateException("No se pudo actualizar el catálogo: $msg", e))
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        private const val PREFS_NAME = "turbodns_catalog_cache"
        private const val KEY_ENTRIES_JSON = "cached_catalog_entries_v3"
    }
}
