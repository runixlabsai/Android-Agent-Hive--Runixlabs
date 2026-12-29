package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.omniagent.data.model.HardwareMetrics
import com.example.omniagent.ui.components.HardwareMetricsBanner
import com.example.ui.theme.AndroidAgentHiveTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [34])
class GreetingScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun greeting_screenshot() {
    val sampleMetrics = HardwareMetrics(
      deviceModel = "Samsung Galaxy Tab S9 (SM-X710)",
      soc = "Snapdragon 8 Gen 2 for Galaxy (SM8550-AC)",
      isDexMode = true,
      termuxWakeLockActive = true,
      sqliteJournalMode = "WAL",
      sqliteWalMmapSize = 268435456L,
      batteryPercent = 95,
      batteryTempC = 31.2
    )

    composeTestRule.setContent {
      AndroidAgentHiveTheme {
        HardwareMetricsBanner(
          metrics = sampleMetrics,
          onToggleWakeLock = {}
        )
      }
    }

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/greeting.png")
  }
}

