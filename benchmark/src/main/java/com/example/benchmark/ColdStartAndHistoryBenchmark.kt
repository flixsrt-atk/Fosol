package com.example.benchmark

import android.content.Intent
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val TARGET_PACKAGE = "com.aistudio.applet.ogpivl"

@LargeTest
@RunWith(AndroidJUnit4::class)
class ColdStartAndHistoryBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun startupCompilationNone() = measureColdStartup(CompilationMode.None())

    @Test
    fun startupBaselineProfile() = measureColdStartup(
        CompilationMode.Partial(BaselineProfileMode.Require)
    )

    @Test
    fun historyScrollBaselineProfile() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
        iterations = 5,
        startupMode = StartupMode.WARM,
        setupBlock = {
            pressHome()
            val intent = Intent(Intent.ACTION_MAIN).apply {
                setPackage(TARGET_PACKAGE)
                putExtra("openHistory", true)
            }
            startActivityAndWait(intent)
            device.wait(Until.hasObject(By.res("history_list")), 4_000)
        }
    ) {
        val list = device.findObject(By.res("history_list")) ?: device.findObject(By.scrollable(true))
        list?.let {
            it.setGestureMargin(device.displayWidth / 5)
            it.fling(Direction.DOWN)
            device.waitForIdle()
            it.fling(Direction.UP)
            device.waitForIdle()
        }
    }

    private fun measureColdStartup(compilationMode: CompilationMode) = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = compilationMode,
        iterations = 5,
        startupMode = StartupMode.COLD
    ) {
        pressHome()
        startActivityAndWait()
        device.waitForIdle()
    }
}

@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun generate() = baselineProfileRule.collect(
        packageName = TARGET_PACKAGE,
        includeInStartupProfile = true
    ) {
        pressHome()
        startActivityAndWait()
        device.waitForIdle()

        // Exercise primary Home scroll and History navigation if authenticated shell is visible
        device.findObject(By.res("home_list"))?.let { homeList ->
            homeList.setGestureMargin(device.displayWidth / 5)
            homeList.fling(Direction.DOWN)
            device.waitForIdle()
        }
        device.findObject(By.res("nav_tab_history"))?.click()
        device.wait(Until.hasObject(By.res("history_list")), 3_000)
        device.findObject(By.res("history_list"))?.let { historyList ->
            historyList.setGestureMargin(device.displayWidth / 5)
            historyList.fling(Direction.DOWN)
            device.waitForIdle()
        }
    }
}
