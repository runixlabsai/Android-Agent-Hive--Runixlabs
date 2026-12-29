package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.omniagent.data.db.HiveDatabase
import com.example.omniagent.data.repository.HiveRepository
import com.example.omniagent.data.system.LocalCrashHandler
import com.example.omniagent.ui.HiveViewModel
import com.example.omniagent.ui.screens.MainHiveScreen
import com.example.ui.theme.AndroidAgentHiveTheme

class MainActivity : ComponentActivity() {

    private val viewModel: HiveViewModel by viewModels {
        val database = HiveDatabase.getDatabase(applicationContext)
        val repository = HiveRepository(
            taskDao = database.hiveTaskDao(),
            memoryDao = database.hiveMemoryDao(),
            troubleshootDao = database.troubleshootIncidentDao(),
            instructionRecipeDao = database.instructionRecipeDao(),
            mcpEndpointDao = database.mcpEndpointDao(),
            telemetrySampleDao = database.telemetrySampleDao(),
            ipcLogDao = database.ipcLogDao(),
            dbContext = applicationContext,
            sqliteDbProvider = { database.openHelper.readableDatabase }
        )
        HiveViewModel.Factory(repository, applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LocalCrashHandler.installIfEnabled(applicationContext)
        enableEdgeToEdge()
        handleShortcutIntent(intent)
        setContent {
            AndroidAgentHiveTheme {
                MainHiveScreen(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcutIntent(intent)
    }

    private fun handleShortcutIntent(intent: Intent?) {
        val action = intent?.getStringExtra(EXTRA_SHORTCUT_ACTION) ?: return
        viewModel.handleAppShortcut(action)
        intent.removeExtra(EXTRA_SHORTCUT_ACTION)
    }

    companion object {
        const val EXTRA_SHORTCUT_ACTION = "hive_shortcut_action"
    }
}
