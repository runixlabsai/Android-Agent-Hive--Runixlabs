package com.example.omniagent.data.system

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R

/**
 * Opt-in notification channel alerting when Snapdragon thermal status reaches SEVERE/CRITICAL
 * or when the autonomous Watchdog repairs stalled tasks.
 * Never posts notifications unless the user explicitly enables the preference AND grants
 * POST_NOTIFICATIONS on Android 13+ (API 33+).
 */
object ThermalAlertNotifier {
    const val CHANNEL_ID = "runixlabs_thermal_alerts"
    const val PREFS_NAME = "runixlabs_hive_alerts_prefs"
    const val KEY_THERMAL_ALERTS_ENABLED = "thermal_alerts_enabled"
    private const val THERMAL_NOTIFICATION_ID = 4201
    private const val WATCHDOG_NOTIFICATION_ID = 4202
    private const val COOLDOWN_MS = 10 * 60 * 1000L
    private const val KEY_LAST_THERMAL_ALERT_TS = "last_thermal_alert_ts"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_thermal_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_thermal_desc)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun isEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_THERMAL_ALERTS_ENABLED, false)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_THERMAL_ALERTS_ENABLED, enabled)
            .apply()
        if (enabled) ensureChannel(context)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun notifyIfThermalSevere(
        context: Context,
        thermalStatusCode: Int,
        tempC: Double,
        label: String,
        forceForTest: Boolean = false
    ): Boolean {
        if (thermalStatusCode < PowerManager.THERMAL_STATUS_SEVERE && !forceForTest) return false
        if (!isEnabled(context) || !hasNotificationPermission(context)) return false

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val lastAlert = prefs.getLong(KEY_LAST_THERMAL_ALERT_TS, 0L)
        if (!forceForTest && now - lastAlert < COOLDOWN_MS) return false

        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Thermal Throttle Guard: $label")
            .setContentText("Device reached ${String.format(java.util.Locale.US, "%.1f", tempC)}°C. Shifted inference affinity to Efficiency cores.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(THERMAL_NOTIFICATION_ID, notification)
            prefs.edit().putLong(KEY_LAST_THERMAL_ALERT_TS, now).apply()
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun notifyWatchdogRecovery(context: Context, prunedCount: Int, checkpointedPages: Int): Boolean {
        if (prunedCount <= 0) return false
        if (!isEnabled(context) || !hasNotificationPermission(context)) return false
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Autonomous Watchdog Recovery")
            .setContentText("Pruned $prunedCount stalled tasks and compacted $checkpointedPages WAL frames.")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(WATCHDOG_NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
