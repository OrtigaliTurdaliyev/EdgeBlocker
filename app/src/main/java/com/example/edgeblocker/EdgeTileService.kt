package com.example.edgeblocker

import android.content.Intent
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class EdgeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState(EdgeBlockService.isRunning)
    }

    override fun onClick() {
        super.onClick()
        if (!Settings.canDrawOverlays(this)) {
            updateTileState(false)
            return
        }
        val intent = Intent(this, EdgeBlockService::class.java)
        if (EdgeBlockService.isRunning) {
            stopService(intent)
            updateTileState(false)
        } else {
            startForegroundService(intent)
            updateTileState(true)
        }
    }

    private fun updateTileState(active: Boolean) {
        qsTile?.let {
            it.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            it.updateTile()
        }
    }
}
