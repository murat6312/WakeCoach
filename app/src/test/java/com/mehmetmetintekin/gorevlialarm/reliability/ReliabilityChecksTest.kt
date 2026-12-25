package com.mehmetmetintekin.gorevlialarm.reliability

import android.app.NotificationManager
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReliabilityChecksTest {

    private val good = PhoneState(
        notifications = true,
        fullScreen = true,
        exactAlarm = true,
        alarmsSilenced = false,
        alarmVolume = 5,
        alarmVolumeMax = 7,
        batteryUnrestricted = true,
        brand = null,
    )
    private val loud = Alarm(id = 1, hour = 7, minute = 0, enabled = true, maxVolume = true)
    private val asIs = loud.copy(maxVolume = false)

    private fun banner(phone: PhoneState, vararg alarms: Alarm) =
        bannerCheck(reliabilityChecks(phone, alarms.toList()), alarms.toList())?.id

    @Test
    fun aHealthyPhoneIsAllGreenAndHasNoBanner() {
        assertTrue(reliabilityChecks(good, listOf(loud)).all { it.status == CheckStatus.OK })
        assertNull(banner(good, loud))
    }

    @Test
    fun eachBlockingSettingRaisesTheBannerEvenBeforeTheFirstAlarm() {
        assertEquals(CheckId.NOTIFICATIONS, banner(good.copy(notifications = false)))
        assertEquals(CheckId.FULL_SCREEN, banner(good.copy(fullScreen = false)))
        assertEquals(CheckId.EXACT_ALARM, banner(good.copy(exactAlarm = false)))
    }

    /** The alarm rings with the battery setting untouched, so a daily red warning is a lie. */
    @Test
    fun theBatterySettingIsARecommendationWithoutABanner() {
        val phone = good.copy(batteryUnrestricted = false)
        assertEquals(
            CheckStatus.RECOMMENDED,
            reliabilityChecks(phone, listOf(loud)).single { it.id == CheckId.BATTERY }.status,
        )
        assertNull(banner(phone, loud))
    }

    @Test
    fun aBrandThatCannotBeCheckedIsNeverGreenAndNeverNags() {
        PhoneBrand.entries.forEach { brand ->
            val phone = good.copy(brand = brand)
            assertEquals(
                CheckStatus.CHECK_YOURSELF,
                reliabilityChecks(phone, listOf(loud)).single { it.id == CheckId.PHONE_BRAND }.status,
            )
            assertNull(banner(phone, loud))
        }
    }

    @Test
    fun doNotDisturbThatSilencesAlarmsIsShownOnTheList() {
        val phone = good.copy(alarmsSilenced = true)
        assertEquals(CheckId.DO_NOT_DISTURB, banner(phone, loud))
        assertNull("nothing is set to ring", banner(phone, loud.copy(enabled = false)))
    }

    @Test
    fun aLowAlarmVolumeMattersOnlyToAlarmsThatDoNotRaiseIt() {
        val quiet = good.copy(alarmVolume = 2)
        assertEquals(CheckId.ALARM_VOLUME, banner(quiet, loud, asIs))
        assertNull(banner(quiet, loud))
        assertNull(banner(quiet, loud, asIs.copy(enabled = false)))
        assertNull(banner(good.copy(alarmVolume = 3), asIs))
    }

    @Test
    fun aBlockingSettingComesBeforeAQuietPhone() {
        val phone = good.copy(alarmsSilenced = true, exactAlarm = false)
        assertEquals(CheckId.EXACT_ALARM, banner(phone, loud))
    }

    @Test
    fun onlyDoNotDisturbModesThatStopAlarmsCount() {
        val alarms = NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS
        val calls = NotificationManager.Policy.PRIORITY_CATEGORY_CALLS
        assertTrue(alarmsSilenced(NotificationManager.INTERRUPTION_FILTER_NONE, alarms))
        assertTrue(alarmsSilenced(NotificationManager.INTERRUPTION_FILTER_PRIORITY, calls))
        assertFalse(alarmsSilenced(NotificationManager.INTERRUPTION_FILTER_PRIORITY, alarms or calls))
        assertFalse(alarmsSilenced(NotificationManager.INTERRUPTION_FILTER_PRIORITY, null))
        assertFalse(alarmsSilenced(NotificationManager.INTERRUPTION_FILTER_ALARMS, 0))
        assertFalse(alarmsSilenced(NotificationManager.INTERRUPTION_FILTER_ALL, 0))
    }

    @Test
    fun phonesAreRecognisedByTheNamesTheyReallyReport() {
        assertEquals(PhoneBrand.SAMSUNG, phoneBrandOf("samsung", "samsung"))
        assertEquals(PhoneBrand.XIAOMI, phoneBrandOf("Xiaomi", "Redmi"))
        assertEquals(PhoneBrand.XIAOMI, phoneBrandOf("Xiaomi", "POCO"))
        assertEquals(PhoneBrand.OPPO, phoneBrandOf("realme", "realme"))
        assertEquals(PhoneBrand.OPPO, phoneBrandOf("OPPO", "OPPO"))
        assertEquals(PhoneBrand.OPPO, phoneBrandOf("OnePlus", "OnePlus"))
        assertEquals(PhoneBrand.VIVO, phoneBrandOf("vivo", "iQOO"))
        assertEquals(PhoneBrand.HUAWEI, phoneBrandOf("HONOR", "HONOR"))
        assertEquals(PhoneBrand.HUAWEI, phoneBrandOf("HUAWEI", "HUAWEI"))
        assertEquals(PhoneBrand.TECNO, phoneBrandOf("TECNO MOBILE LIMITED", "TECNO"))
        assertEquals(PhoneBrand.TECNO, phoneBrandOf("INFINIX MOBILITY LIMITED", "Infinix"))
        assertNull(phoneBrandOf("Google", "google"))
    }

    /** Lowercase "I" is "ı" in Turkish, which once broke such lookups. */
    @Test
    fun brandsAreRecognisedOnATurkishPhone() {
        val before = java.util.Locale.getDefault()
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("tr"))
        try {
            assertEquals(PhoneBrand.XIAOMI, phoneBrandOf("XIAOMI", "XIAOMI"))
            assertEquals(PhoneBrand.VIVO, phoneBrandOf("VIVO", "VIVO"))
        } finally {
            java.util.Locale.setDefault(before)
        }
    }
}
