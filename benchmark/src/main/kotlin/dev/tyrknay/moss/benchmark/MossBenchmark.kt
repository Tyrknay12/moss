package dev.tyrknay.moss.benchmark

import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Macrobenchmarks for cold start and library scrolling.
 * Requires a connected device or emulator:
 *   ./gradlew :benchmark:connectedBenchmarkAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class MossBenchmark {

    @get:Rule
    val rule: MacrobenchmarkRule = MacrobenchmarkRule()

    @Test
    fun coldStartup() = rule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.COLD,
        setupBlock = {
            pressHome()
        },
    ) {
        startActivityAndWait()
    }

    @Test
    fun scrollLibrary() = rule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        setupBlock = {
            startActivityAndWait()
            device.findObject(By.text("Library"))?.click()
            device.waitForIdle()
        },
    ) {
        val list = device.findObject(By.scrollable(true))
        repeat(3) {
            list?.fling(Direction.DOWN)
            device.waitForIdle()
        }
        repeat(3) {
            list?.fling(Direction.UP)
            device.waitForIdle()
        }
    }

    private companion object {
        const val TARGET_PACKAGE = "dev.tyrknay.moss"
    }
}
