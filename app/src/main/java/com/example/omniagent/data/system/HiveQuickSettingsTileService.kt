package com.example.omniagent.data.system

import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.omniagent.data.model.WakeLockDosingMode
import com.example.omniagent.data.watchdog.WatchdogScheduler

/**
 * Quick Settings Tile (API 24+) providing one-tap Wake-Lock dosing toggle (PERF <-> AUTO)
 * and immediate SQLite WAL checkpoint sweep via WorkManager.
 */
class HiveQuickSettingsTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTileUi()
    }

    override fun onClick() {
        super.onClick()
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentlyPerf = prefs.getBoolean(KEY_PERF_LOCK, false)
        val nextPerf = !currentlyPerf
        prefs.edit()
            .putBoolean(KEY_PERF_LOCK, nextPerf)
            .putString(
                KEY_DOSING_MODE,
                if (nextPerf) WakeLockDosingMode.PERFORMANCE_LOCK.name else WakeLockDosingMode.AUTOMATIC.name
            )
            .putLong(KEY_LAST_CHECKPOINT_AT, System.currentTimeMillis())
            .apply()

        try {
            WatchdogScheduler(applicationContext).triggerImmediateSweep()
        } catch (_: Throwable) {
            // Safe if WorkManager is not yet initialized in test context
        }

        refreshTileUi()
    }

    private fun refreshTileUi() {
        val tile = qsTile ?: return
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val perfLock = prefs.getBoolean(KEY_PERF_LOCK, false)
        tile.label = "Runixlabs Hive"
        tile.state = if (perfLock) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (perfLock) "PERF Lock • WAL" else "AUTO Dosing • WAL"
        }
        tile.updateTile()
    }

    companion object {
        const val PREFS_NAME = "runixlabs_hive_tile_prefs"
        const val KEY_PERF_LOCK = "perf_lock_enabled"
        const val KEY_DOSING_MODE = "wake_lock_dosing_mode"
        const val KEY_LAST_CHECKPOINT_AT = "last_tile_checkpoint_at"

        fun readPersistedDosingMode(context: Context): WakeLockDosingMode? {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_DOSING_MODE, null) ?: return null
            return runCatching { WakeLockDosingMode.valueOf(raw) }.getOrNull()
        }

        fun persistDosingMode(context: Context, mode: WakeLockDosingMode) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putBoolean(KEY_PERF_LOCK, mode == WakeLockDosingMode.PERFORMANCE_LOCK)
                .putString(KEY_DOSING_MODE, mode.name)
                .apply()
        }
    }
}
