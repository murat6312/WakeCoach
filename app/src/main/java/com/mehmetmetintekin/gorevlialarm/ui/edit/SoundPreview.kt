package com.mehmetmetintekin.gorevlialarm.ui.edit

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Plays a sound the way the alarm will: on the alarm channel, whatever the media volume is.
 * It starts quietly and stops by itself, so nobody is startled while setting an alarm.
 */
class SoundPreview(private val context: Context, private val scope: CoroutineScope) {

    /** What is playing: a [SoundPack] or a [CustomSound]. */
    var playing by mutableStateOf<Any?>(null)
        private set

    private var player: MediaPlayer? = null
    private var fade: Job? = null

    fun toggle(sound: Any, uri: Uri) {
        val again = playing == sound
        stop()
        if (again) return
        val next = MediaPlayer()
        try {
            next.setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            )
            next.setDataSource(context, uri)
            next.setVolume(QUIET, QUIET)
            next.setOnCompletionListener { stop() }
            next.prepare()
            next.start()
        } catch (_: Exception) { // unreadable or not a sound at all
            next.release()
            return
        }
        player = next
        playing = sound
        fade = scope.launch {
            repeat(STEPS) { step ->
                delay(LENGTH_MS / STEPS)
                val volume = QUIET + (LOUD - QUIET) * (step + 1) / STEPS
                runCatching { next.setVolume(volume, volume) }
            }
            stop()
        }
    }

    fun stop() {
        fade?.cancel()
        player?.release()
        player = null
        playing = null
    }

    private companion object {
        const val QUIET = .06f
        const val LOUD = .6f
        const val STEPS = 24
        const val LENGTH_MS = 8_000L
    }
}

@Composable
fun rememberSoundPreview(): SoundPreview {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preview = remember { SoundPreview(context.applicationContext, scope) }
    DisposableEffect(Unit) { onDispose(preview::stop) }
    // Also when the app is left without leaving the page.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { preview.stop() }
    return preview
}
