package com.mehmetmetintekin.gorevlialarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Stands for the other apps on a phone that has just been restarted: whatever waits behind this
 * receiver in the background queue waits for [BUSY_MS]. It runs in the test package's own process,
 * which has no Kotlin library; nullable parameters keep the compiler from calling it.
 */
class SlowReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) = Thread.sleep(BUSY_MS)

    private companion object {
        const val BUSY_MS = 25_000L
    }
}
