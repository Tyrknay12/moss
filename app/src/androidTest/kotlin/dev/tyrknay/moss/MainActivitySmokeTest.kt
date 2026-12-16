package dev.tyrknay.moss

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumentation smoke test: the real Hilt graph, the real Activity and the
 * real Compose tree must come up on the device.
 */
@RunWith(AndroidJUnit4::class)
class MainActivitySmokeTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun appLaunchesWithTheRealHiltGraph() {
        compose.waitForIdle()
        // The wordmark is present on both the connection screen and the home screen,
        // so the test does not depend on whether a session is already stored.
        compose.onAllNodesWithText("Moss").onFirst().assertExists()
    }
}
