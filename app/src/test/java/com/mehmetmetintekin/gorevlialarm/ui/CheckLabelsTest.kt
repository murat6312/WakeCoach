package com.mehmetmetintekin.gorevlialarm.ui

import com.mehmetmetintekin.gorevlialarm.reliability.CheckId
import com.mehmetmetintekin.gorevlialarm.reliability.CheckStatus
import com.mehmetmetintekin.gorevlialarm.reliability.ReliabilityCheck
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CheckLabelsTest {

    /** "Notifications allowed" next to a warning sign, while notifications are off, misleads. */
    @Test
    fun aCheckThatIsNotFineDoesNotSayItIsFine() {
        CheckId.entries
            .filter { it != CheckId.PHONE_BRAND } // cannot be detected: one neutral line, never "OK"
            .forEach { id ->
                assertNotEquals(
                    "$id shows the same text whether it is fine or not",
                    checkLabel(ReliabilityCheck(id, CheckStatus.OK)),
                    checkLabel(ReliabilityCheck(id, CheckStatus.BLOCKING)),
                )
            }
    }
}
