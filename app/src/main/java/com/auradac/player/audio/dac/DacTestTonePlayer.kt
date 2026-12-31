package com.auradac.player.audio.dac

import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

enum class DacTestToneType(val label: String) {
    LEFT_CHECK("Left Ch"),
    RIGHT_CHECK("Right Ch"),
    PHASE_CHECK("Phase Check"),
    REF_1KHZ("1 kHz Ref"),
    BASS_SWEEP("Bass 20–160Hz"),
    TABLA_IMPULSE("Tabla Snap")
}

/**
 * Plays brief, safe-level (-12 dBFS) reference tones through the active USB DAC / output
 * to verify L/R channel wiring, polarity/phase coherence, sub-bass excursion, and transient snap.
 */
object DacTestTonePlayer {

    suspend fun playTone(
        type: DacTestToneType,
        preferredDevice: AudioDeviceInfo?
    ) = withContext(Dispatchers.IO) {
        val sr = 48000
        val durationSec = 1.8
        val totalFrames = (sr * durationSec).toInt()
        val buf = ShortArray(totalFrames * 2)
        val amp = 8000.0 // ~ -12 dBFS safe listening level

        var sweepPhase = 0.0
        for (i in 0 until totalFrames) {
            val t = i.toDouble() / sr
            val fade = minOf(1.0, minOf(t / 0.04, (durationSec - t) / 0.08))
            var l = 0.0
            var r = 0.0
            when (type) {
                DacTestToneType.LEFT_CHECK -> {
                    val pulse = if (((t * 3.0).toInt() % 2) == 0) 1.0 else 0.25
                    l = sin(2.0 * PI * 440.0 * t) * amp * pulse * fade
                }
                DacTestToneType.RIGHT_CHECK -> {
                    val pulse = if (((t * 3.0).toInt() % 2) == 0) 1.0 else 0.25
                    r = sin(2.0 * PI * 554.37 * t) * amp * pulse * fade
                }
                DacTestToneType.PHASE_CHECK -> {
                    // First half: in-phase (+L/+R); second half: inverted (-R)
                    val s = sin(2.0 * PI * 260.0 * t) * amp * fade
                    l = s
                    r = if (t < durationSec * 0.5) s else -s
                }
                DacTestToneType.REF_1KHZ -> {
                    val s = sin(2.0 * PI * 1000.0 * t) * amp * 0.7 * fade
                    l = s
                    r = s
                }
                DacTestToneType.BASS_SWEEP -> {
                    val frac = (t / durationSec).coerceIn(0.0, 1.0)
                    val freq = 20.0 * Math.pow(8.0, frac) // Log sweep 20 Hz -> 160 Hz
                    sweepPhase += 2.0 * PI * freq / sr
                    val s = sin(sweepPhase) * amp * 0.9 * fade
                    l = s
                    r = s
                }
                DacTestToneType.TABLA_IMPULSE -> {
                    // Repeating crisp damped percussion hits: Dayan (2.9 kHz + 420 Hz) / Bayan (125 Hz)
                    val beatT = t % 0.36
                    val env = kotlin.math.exp(-beatT * 26.0)
                    val beatIdx = (t / 0.36).toInt()
                    val sig = if (beatIdx % 2 == 0) {
                        sin(2.0 * PI * 125.0 * beatT) * 0.75 + sin(2.0 * PI * 250.0 * beatT) * 0.25
                    } else {
                        sin(2.0 * PI * 420.0 * beatT) * 0.55 + sin(2.0 * PI * 2900.0 * beatT) * 0.45
                    }
                    val s = sig * env * amp * 1.15 * fade
                    l = s
                    r = s
                }
            }
            buf[i * 2] = l.toInt().coerceIn(-32768, 32767).toShort()
            buf[i * 2 + 1] = r.toInt().coerceIn(-32768, 32767).toShort()
        }

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val fmt = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sr)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .build()

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(fmt)
                .setBufferSizeInBytes(buf.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        }.getOrNull() ?: return@withContext

        try {
            if (preferredDevice != null) {
                runCatching { track.preferredDevice = preferredDevice }
            }
            track.write(buf, 0, buf.size)
            track.play()
            Thread.sleep((durationSec * 1000).toLong() + 120L)
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }
}
