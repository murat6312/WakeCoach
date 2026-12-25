package com.mehmetmetintekin.gorevlialarm.scheduling

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import com.mehmetmetintekin.gorevlialarm.data.KeyValue
import com.mehmetmetintekin.gorevlialarm.data.SoundLibrary
import com.mehmetmetintekin.gorevlialarm.data.rawResId

/** How loud one output plays, as a share of the phone's alarm volume. */
fun ringLoudness(inCall: Boolean, solving: Boolean, headphones: Boolean, risen: Float = 1f): Float {
    val loudness = when {
        inCall -> 0.1f // the phone is at the ear: a quiet hint, vibration does the rest
        solving -> minOf(0.2f, risen)
        else -> risen
    }
    return if (headphones) minOf(loudness, 0.3f) else loudness
}

/** How far a gradual alarm has come [elapsed] ms after its start: a whisper at first, all of it after a minute. */
fun risen(elapsed: Long): Float = (0.05f + 0.95f * elapsed / 60_000f).coerceIn(0.05f, 1f)

/**
 * Sound and vibration of a ringing alarm. Once a second it looks around and adapts: volume
 * keys are undone, a phone call or a mission in progress makes it quiet, headphones never get
 * the full volume while the loudspeaker keeps ringing.
 */
class RingPlayer(
    private val context: Context,
    private val alarm: Alarm,
    private val state: KeyValue,
    private val sounds: SoundLibrary,
    /** When a gradual alarm began; null for one that starts at full volume. */
    private val quietStartAt: Long?,
    /** elapsedRealtime of the user's last touch on the ring screen. */
    private val lastTouch: () -> Long,
) {
    private class Output(val player: MediaPlayer, val headphones: Boolean)

    private val audio = context.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(ATTRIBUTES)
        .build()

    private var outputs = emptyList<Output>()
    private var headphonesId: Int? = null
    private var vibrator: Vibrator? = null

    fun start() {
        // Music and videos pause; without focus the alarm would play over them.
        audio.requestAudioFocus(focus)
        tick()
    }

    fun stop() {
        handler.removeCallbacksAndMessages(null)
        silence()
        vibrate(false)
        audio.abandonAudioFocusRequest(focus)
        giveVolumeBack(context, state)
    }

    private fun tick() {
        val inCall = audio.mode in CALL_MODES
        val solving = SystemClock.elapsedRealtime() - lastTouch() < SOLVING_MS
        if (alarm.maxVolume && !inCall) raiseVolume()

        val risen = quietStartAt?.let { risen(System.currentTimeMillis() - it) } ?: 1f
        val headphones = findHeadphones()
        if (outputs.isEmpty() || headphones?.id != headphonesId) play(headphones)
        for (output in outputs) {
            val loudness = ringLoudness(inCall, solving, output.headphones, risen)
            runCatching { output.player.setVolume(loudness, loudness) }
        }
        // Without sound, vibration is all that is left: then it never pauses.
        vibrate(outputs.isEmpty() || inCall || (alarm.vibrate && !solving && risen >= 0.5f))
        handler.postDelayed(::tick, TICK_MS)
    }

    private fun raiseVolume() {
        // In total silence the phone reports 0 and ignores changes. Taking that 0 for the
        // user's own volume would leave the alarm quiet for good.
        if (audio.isStreamMute(AudioManager.STREAM_ALARM)) return
        val current = audio.getStreamVolume(AudioManager.STREAM_ALARM)
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        if (current >= max) return
        // On disk before the change, so even a killed process can put it back.
        if (state.get(KEY_VOLUME) == null) state.put(KEY_VOLUME, current.toString())
        runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, max, 0) }
    }

    private fun play(headphones: AudioDeviceInfo?) {
        silence()
        headphonesId = headphones?.id
        val speaker = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        outputs = if (headphones != null && speaker != null && Build.VERSION.SDK_INT >= 28) {
            listOfNotNull(
                newPlayer(speaker)?.let { Output(it, headphones = false) },
                newPlayer(headphones)?.let { Output(it, headphones = true) },
            )
        } else {
            listOfNotNull(newPlayer(null)?.let { Output(it, headphones = headphones != null) })
        }
    }

    private fun silence() {
        outputs.forEach { runCatching { it.player.release() } }
        outputs = emptyList()
    }

    /** Tries the user's own sound, the chosen pack, then the phone's own alarm sound. Never throws. */
    private fun newPlayer(device: AudioDeviceInfo?): MediaPlayer? {
        val candidates = listOfNotNull(
            alarm.customSound?.let { Uri.fromFile(sounds.file(it)) },
            Uri.parse("android.resource://${context.packageName}/${alarm.soundPack.rawResId()}"),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
        )
        for (uri in candidates) {
            val player = MediaPlayer()
            try {
                player.setAudioAttributes(ATTRIBUTES)
                player.isLooping = true
                player.setDataSource(context, uri)
                player.setOnErrorListener { failed, _, _ ->
                    // Failed mid-ring: the next tick starts over, vibrating until it succeeds.
                    if (outputs.any { it.player === failed }) silence()
                    true
                }
                player.prepare()
                if (device != null && Build.VERSION.SDK_INT >= 28) player.setPreferredDevice(device)
                player.start()
                return player
            } catch (e: Exception) {
                runCatching { player.release() }
            }
        }
        return null
    }

    private fun findHeadphones(): AudioDeviceInfo? =
        audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.type in HEADPHONES }

    private fun vibrate(on: Boolean) {
        if (on == (vibrator != null)) return
        vibrator?.cancel()
        vibrator = if (!on) null else {
            val device = if (Build.VERSION.SDK_INT >= 31) {
                context.getSystemService(VibratorManager::class.java).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Vibrator::class.java)
            }
            // Marked as an alarm: battery saver and Do Not Disturb mute unmarked vibration.
            @Suppress("DEPRECATION")
            device.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 400), 0), ATTRIBUTES)
            device
        }
    }

    companion object {
        private const val TICK_MS = 1_000L
        private const val SOLVING_MS = 15_000L
        private const val KEY_VOLUME = "volume_before_ringing"

        private val ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        private val CALL_MODES =
            setOf(AudioManager.MODE_RINGTONE, AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION)

        private val HEADPHONES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_HEARING_AID,
        )

        /** Puts back the alarm volume the user had before the alarm raised it. */
        fun giveVolumeBack(context: Context, state: KeyValue) {
            val volume = state.get(KEY_VOLUME)?.toIntOrNull() ?: return
            runCatching {
                context.getSystemService(AudioManager::class.java)
                    .setStreamVolume(AudioManager.STREAM_ALARM, volume, 0)
            }
            state.put(KEY_VOLUME, null)
        }
    }
}
