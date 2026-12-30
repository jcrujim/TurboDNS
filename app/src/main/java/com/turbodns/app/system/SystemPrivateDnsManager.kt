package com.turbodns.app.system

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.quicksettings.TileService
import com.turbodns.app.shizuku.ShizukuGrantManager
import com.turbodns.app.tile.DnsTileService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SystemDnsState(
    val isEnabled: Boolean = false,
    val activeHostname: String? = null,
    val rawMode: String = "off",
    val lastError: String? = null
)

object SystemPrivateDnsManager {

    private const val SETTING_MODE = "private_dns_mode"
    private const val SETTING_SPECIFIER = "private_dns_specifier"
    private const val MODE_HOSTNAME = "hostname"
    const val MODE_OPPORTUNISTIC = "opportunistic"
    private const val MODE_OFF = "off"

    private val _state = MutableStateFlow(SystemDnsState())
    val state: StateFlow<SystemDnsState> = _state.asStateFlow()

    fun isSystemPrivateDnsActive(context: Context): Boolean {
        return try {
            Settings.Global.getString(context.contentResolver, SETTING_MODE) == MODE_HOSTNAME
        } catch (_: Exception) {
            false
        }
    }

    fun getSystemPrivateDnsHostname(context: Context): String? {
        return try {
            Settings.Global.getString(context.contentResolver, SETTING_SPECIFIER)
        } catch (_: Exception) {
            null
        }
    }

    fun getRawMode(context: Context): String {
        return try {
            Settings.Global.getString(context.contentResolver, SETTING_MODE) ?: MODE_OFF
        } catch (_: Exception) {
            MODE_OFF
        }
    }

    fun syncState(context: Context) {
        val mode = getRawMode(context)
        val enabled = mode == MODE_HOSTNAME
        val host = getSystemPrivateDnsHostname(context)
        _state.value = _state.value.copy(
            isEnabled = enabled,
            activeHostname = host,
            rawMode = mode
        )
    }

    fun enable(context: Context, hostname: String): Boolean {
        if (!ShizukuGrantManager.hasWriteSecureSettings(context)) {
            _state.value = _state.value.copy(
                lastError = "Autoriza primero el permiso con Shizuku para cambiar el DNS del sistema."
            )
            return false
        }
        return try {
            val cleaned = hostname.trim()
            val cr = context.contentResolver
            Settings.Global.putString(cr, SETTING_SPECIFIER, cleaned)
            Settings.Global.putString(cr, SETTING_MODE, MODE_HOSTNAME)
            _state.value = SystemDnsState(
                isEnabled = true,
                activeHostname = cleaned,
                rawMode = MODE_HOSTNAME,
                lastError = null
            )
            requestTileUpdate(context)
            true
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                lastError = "Error al activar DNS privado: ${e.message}"
            )
            false
        }
    }

    fun disable(context: Context): Boolean {
        if (!ShizukuGrantManager.hasWriteSecureSettings(context)) {
            _state.value = _state.value.copy(
                lastError = "Autoriza primero el permiso con Shizuku para cambiar el DNS del sistema."
            )
            return false
        }
        return try {
            val targetMode = com.turbodns.app.data.AppSettingsRepository(context)
                .getOffDnsMode()
                .systemValue
            Settings.Global.putString(context.contentResolver, SETTING_MODE, targetMode)
            _state.value = _state.value.copy(
                isEnabled = false,
                rawMode = targetMode,
                lastError = null
            )
            requestTileUpdate(context)
            true
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                lastError = "Error al desactivar DNS privado: ${e.message}"
            )
            false
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(lastError = null)
    }

    private fun requestTileUpdate(context: Context) {
        try {
            TileService.requestListeningState(
                context,
                ComponentName(context, DnsTileService::class.java)
            )
        } catch (_: Exception) {
        }
    }
}
