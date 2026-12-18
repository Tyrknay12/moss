package dev.tyrknay.moss.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates app/src/main/baseline-prof.txt from a real device run.
 *   ./gradlew :benchmark:connectedBenchmarkAndroidTest \
 *     -Pandroid.testInstrumentationRunnerArguments.class=dev.tyrknay.moss.benchmark.BaselineProfileGenerator
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = "dev.tyrknay.moss") {
        pressHome()
        startActivityAndWait()
        device.waitForIdle()
        repeat(3) {
            device.swipe(360, 1200, 360, 500, 20)
            device.waitForIdle()
        }
        device.swipe(360, 500, 120, 500, 20)
        device.waitForIdle()
    }
}
