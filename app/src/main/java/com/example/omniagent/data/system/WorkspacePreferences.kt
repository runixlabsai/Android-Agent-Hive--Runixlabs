package com.example.omniagent.data.system

import android.content.Context

data class WorkspaceStateSnapshot(
    val selectedTab: Int = 0,
    val isDexMultiPaneEnabled: Boolean = true,
    val dexPaneWidthDp: Float = 360f,
    val crashCaptureEnabled: Boolean = true
)

class WorkspacePreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): WorkspaceStateSnapshot = WorkspaceStateSnapshot(
        selectedTab = prefs.getInt(KEY_SELECTED_TAB, 0).coerceIn(0, 7),
        isDexMultiPaneEnabled = prefs.getBoolean(KEY_DEX_MULTIPANE, true),
        dexPaneWidthDp = prefs.getFloat(KEY_DEX_PANE_WIDTH_DP, 360f).coerceIn(260f, 520f),
        crashCaptureEnabled = prefs.getBoolean(KEY_CRASH_CAPTURE_ENABLED, true)
    )

    fun saveSelectedTab(tabIndex: Int) {
        prefs.edit().putInt(KEY_SELECTED_TAB, tabIndex.coerceIn(0, 7)).apply()
    }

    fun saveDexMultiPane(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DEX_MULTIPANE, enabled).apply()
    }

    fun saveDexPaneWidthDp(widthDp: Float) {
        prefs.edit().putFloat(KEY_DEX_PANE_WIDTH_DP, widthDp.coerceIn(260f, 520f)).apply()
    }

    fun saveCrashCaptureEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CRASH_CAPTURE_ENABLED, enabled).apply()
    }

    companion object {
        const val PREFS_NAME = "runixlabs_workspace_prefs"
        private const val KEY_SELECTED_TAB = "selected_tab"
        private const val KEY_DEX_MULTIPANE = "dex_multipane_enabled"
        private const val KEY_DEX_PANE_WIDTH_DP = "dex_pane_width_dp"
        private const val KEY_CRASH_CAPTURE_ENABLED = "crash_capture_enabled"
    }
}
