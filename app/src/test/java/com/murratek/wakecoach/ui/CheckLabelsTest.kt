package com.murratek.wakecoach.ui

import com.murratek.wakecoach.reliability.CheckId
import com.murratek.wakecoach.reliability.CheckStatus
import com.murratek.wakecoach.reliability.ReliabilityCheck
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CheckLabelsTest {

    /** "Notifications allowed" next to a warning sign, while notifications are off, misleads. */
    @Test
    fun aCheckThatNeedsActionDoesNotSayItIsFine() {
        CheckId.entries
            .filter { it != CheckId.OEM_AUTOSTART } // cannot be detected: one neutral "check it yourself" line
            .forEach { id ->
                assertNotEquals(
                    "$id shows the same text whether it is fine or not",
                    checkLabel(ReliabilityCheck(id, CheckStatus.OK)),
                    checkLabel(ReliabilityCheck(id, CheckStatus.ACTION_NEEDED)),
                )
            }
    }
}
