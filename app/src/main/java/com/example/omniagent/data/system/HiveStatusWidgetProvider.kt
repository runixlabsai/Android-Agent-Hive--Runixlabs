package com.example.omniagent.data.system

import android.app.ActivityManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.omniagent.data.watchdog.AutonomousWatchdogWorker
import com.example.omniagent.data.watchdog.WatchdogScheduler
import java.util.Locale

/**
 * Dark-themed Home Screen AppWidget showing live battery/thermal °C, free RAM %,
 * supervised daemon count, and a one-tap WAL Sweep trigger backed by WorkManager.
 */
class HiveStatusWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            updateSingleWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TRIGGER_WAL_SWEEP) {
            try {
                WatchdogScheduler(context).triggerImmediateSweep()
            } catch (_: Throwable) {
                // Safe if WorkManager isn't initialized in unit tests
            }
            refreshAllWidgets(context)
        }
    }

    companion object {
        const val ACTION_TRIGGER_WAL_SWEEP = "com.aistudio.omniagent.ACTION_WIDGET_WAL_SWEEP"
        private const val PREFS_NAME = "runixlabs_hive_widget_prefs"
        private const val KEY_ACTIVE_DAEMONS = "active_daemons"
        private const val KEY_TOTAL_DAEMONS = "total_daemons"

        fun cacheDaemonCounts(context: Context, active: Int, total: Int) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_ACTIVE_DAEMONS, active)
                .putInt(KEY_TOTAL_DAEMONS, total)
                .apply()
        }

        fun refreshAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, HiveStatusWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                ids.forEach { updateSingleWidget(context, manager, it) }
            }
        }

        private fun updateSingleWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_hive_status)

            val widgetPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val activeDaemons = widgetPrefs.getInt(KEY_ACTIVE_DAEMONS, 5)
            val totalDaemons = widgetPrefs.getInt(KEY_TOTAL_DAEMONS, 5)

            val watchdogPrefs = context.getSharedPreferences(
                AutonomousWatchdogWorker.PREFS_NAME,
                Context.MODE_PRIVATE
            )
            val sweeps = watchdogPrefs.getInt(AutonomousWatchdogWorker.KEY_SWEEP_COUNT, 0)

            val tempC = readBatteryTempC(context)
            val freeRamPct = readFreeRamPercent(context)

            views.setTextViewText(R.id.widget_daemons, "$activeDaemons/$totalDaemons UP")
            views.setTextViewText(R.id.widget_temp, "${String.format(Locale.US, "%.1f", tempC)}°C")
            views.setTextViewText(R.id.widget_ram, "RAM $freeRamPct%")
            views.setTextViewText(R.id.widget_status_line, "Sweeps: $sweeps • WAL 256M")

            // Tap root opens MainActivity
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPending)

            // Tap WAL Sweep button triggers immediate WorkManager sweep
            val sweepIntent = Intent(context, HiveStatusWidgetProvider::class.java).apply {
                action = ACTION_TRIGGER_WAL_SWEEP
            }
            val sweepPending = PendingIntent.getBroadcast(
                context,
                1,
                sweepIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_sweep, sweepPending)

            manager.updateAppWidget(widgetId, views)
        }

        private fun readBatteryTempC(context: Context): Double {
            return try {
                val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val tenths = sticky?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 314) ?: 314
                tenths / 10.0
            } catch (_: Throwable) {
                31.4
            }
        }

        private fun readFreeRamPercent(context: Context): Int {
            return try {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 60
                val info = ActivityManager.MemoryInfo()
                am.getMemoryInfo(info)
                if (info.totalMem > 0L) {
                    ((info.availMem.toDouble() / info.totalMem.toDouble()) * 100.0).toInt().coerceIn(0, 100)
                } else 60
            } catch (_: Throwable) {
                60
            }
        }
    }
}
