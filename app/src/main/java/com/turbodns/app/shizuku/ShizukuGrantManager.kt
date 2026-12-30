package com.turbodns.app.shizuku

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import androidx.core.content.ContextCompat
import rikka.shizuku.Shizuku

object ShizukuGrantManager {

    const val SHIZUKU_PERMISSION_REQUEST_CODE = 4001

    fun hasWriteSecureSettings(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isShizukuAvailable(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (_: Exception) {
            false
        }
    }

    fun hasShizukuPermission(): Boolean {
        return try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) {
            false
        }
    }

    fun grantViaShizuku(
        context: Context,
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        if (hasWriteSecureSettings(context)) {
            onResult(true, "El permiso ya está concedido")
            return
        }
        if (!isShizukuAvailable()) {
            onResult(false, "Shizuku no está activo. Abre la app Shizuku e iníciala primero.")
            return
        }
        if (!hasShizukuPermission()) {
            try {
                Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
                onResult(false, "Acepta el permiso de Shizuku y vuelve a pulsar.")
            } catch (e: Exception) {
                onResult(false, "No se pudo pedir permiso a Shizuku: ${e.message}")
            }
            return
        }

        val args = Shizuku.UserServiceArgs(
            ComponentName(context.packageName, PrivilegedHelperService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("shizuku_grant")
            .debuggable(false)
            .version(1)

        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                val helper = IPrivilegedHelper.Stub.asInterface(service)
                val ok = try {
                    helper.grantWriteSecureSettings(context.packageName)
                } catch (_: Exception) {
                    false
                } finally {
                    try {
                        Shizuku.unbindUserService(args, this, true)
                    } catch (_: Exception) {
                    }
                }
                if (ok || hasWriteSecureSettings(context)) {
                    onResult(true, "¡Permiso concedido vía Shizuku! Ya puedes usar DNS Privado del sistema.")
                } else {
                    onResult(false, "No se pudo conceder WRITE_SECURE_SETTINGS desde Shizuku.")
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {}
        }

        try {
            Shizuku.bindUserService(args, connection)
        } catch (e: Exception) {
            onResult(false, "Error al conectar con Shizuku: ${e.message}")
        }
    }
}
