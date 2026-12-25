package com.mehmetmetintekin.gorevlialarm.ui.parts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import java.time.ZonedDateTime
import kotlinx.coroutines.delay

/** The current minute; whoever reads it is redrawn when the next one begins. */
@Composable
fun rememberNow(): ZonedDateTime {
    val now by produceState(ZonedDateTime.now()) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L)
            value = ZonedDateTime.now()
        }
    }
    return now
}
