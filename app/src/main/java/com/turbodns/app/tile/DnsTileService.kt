package com.turbodns.app.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.turbodns.app.MainActivity
import com.turbodns.app.data.DnsProfileRepository
import com.turbodns.app.shizuku.ShizukuGrantManager
import com.turbodns.app.system.SystemPrivateDnsManager

class DnsTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        SystemPrivateDnsManager.syncState(this)
        updateTile(active = SystemPrivateDnsManager.isSystemPrivateDnsActive(this))
    }

    override fun onClick() {
        super.onClick()
        if (!ShizukuGrantManager.hasWriteSecureSettings(this)) {
            openMainActivity()
            return
        }

        val isActive = SystemPrivateDnsManager.isSystemPrivateDnsActive(this)
        if (isActive) {
            SystemPrivateDnsManager.disable(this)
            updateTile(active = false)
        } else {
            val profile = DnsProfileRepository(this).getActiveProfile()
            val ok = SystemPrivateDnsManager.enable(this, profile.hostname)
            updateTile(active = ok)
        }
    }

    private fun openMainActivity() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                2001,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun updateTile(active: Boolean) {
        val tile = qsTile ?: return
        val profile = DnsProfileRepository(this).getActiveProfile()
        val rawMode = SystemPrivateDnsManager.getRawMode(this)
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = profile.name
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                active -> "DNS activa"
                rawMode == SystemPrivateDnsManager.MODE_OPPORTUNISTIC -> "Automático"
                else -> "Desactivada"
            }
        }
        tile.updateTile()
    }
}
