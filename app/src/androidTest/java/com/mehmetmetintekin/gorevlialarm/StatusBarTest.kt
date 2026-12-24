package com.mehmetmetintekin.gorevlialarm

import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The clock and battery in the status bar must stay readable on both themes. */
@RunWith(AndroidJUnit4::class)
class StatusBarTest {

    @After
    fun backToLightMode() = setNightMode(false)

    @Test
    fun lightThemeHasDarkStatusBarIcons() = checkStatusBar(night = false)

    @Test
    fun darkThemeHasLightStatusBarIcons() = checkStatusBar(night = true)

    private fun checkStatusBar(night: Boolean) {
        setNightMode(night)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val window = activity.window
                val darkIcons = WindowCompat.getInsetsController(window, window.decorView)
                    .isAppearanceLightStatusBars
                assertEquals("dark status bar icons on a ${if (night) "dark" else "light"} theme", !night, darkIcons)
                // Before Android 15 the bar has its own color; from 15 on the app draws behind it.
                if (Build.VERSION.SDK_INT < 35) {
                    @Suppress("DEPRECATION")
                    val barIsLight = ColorUtils.calculateLuminance(window.statusBarColor) > 0.5
                    assertTrue("status bar color matches the theme", barIsLight == !night)
                }
            }
        }
    }

    private fun setNightMode(night: Boolean) {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        // Read the output to the end: closing it early crashes the test runner on Android 9.
        ParcelFileDescriptor.AutoCloseInputStream(
            automation.executeShellCommand("cmd uimode night ${if (night) "yes" else "no"}"),
        ).use { it.readBytes() }
        Thread.sleep(1_500) // let the configuration change settle before the activity starts
    }
}
