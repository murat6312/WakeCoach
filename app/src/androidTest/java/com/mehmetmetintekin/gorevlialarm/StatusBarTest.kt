package com.mehmetmetintekin.gorevlialarm

import android.os.ParcelFileDescriptor
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mehmetmetintekin.gorevlialarm.data.ThemeChoice
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith

/** The clock and battery in the status bar must stay readable on both themes. */
@RunWith(AndroidJUnit4::class)
class StatusBarTest {

    companion object {
        @BeforeClass
        @JvmStatic
        fun steady() = steadyPhone()
    }

    @Before
    fun openOnTheList() = runBlocking {
        val prefs = WakeCoachApp.container(ApplicationProvider.getApplicationContext()).prefs
        prefs.setOnboardingCompleted()
        prefs.setTheme(ThemeChoice.SYSTEM)
    }

    @After
    fun backToLightMode() = setNightMode(false)

    @Test
    fun lightThemeHasDarkStatusBarIcons() = checkStatusBar(night = false)

    @Test
    fun darkThemeHasLightStatusBarIcons() = checkStatusBar(night = true)

    private fun checkStatusBar(night: Boolean) {
        setNightMode(night)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            Thread.sleep(1_500) // the page itself says what the bars look like
            scenario.onActivity { activity ->
                val window = activity.window
                val darkIcons = WindowCompat.getInsetsController(window, window.decorView)
                    .isAppearanceLightStatusBars
                assertEquals("dark status bar icons on a ${if (night) "dark" else "light"} theme", !night, darkIcons)
            }
            // The app draws behind the bar: its own colour has to be there, up to the edge.
            val screen = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            val barIsLight = ColorUtils.calculateLuminance(screen.getPixel(screen.width / 2, 3)) > 0.5
            assertEquals("a ${if (night) "dark" else "light"} page behind the status bar", !night, barIsLight)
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
