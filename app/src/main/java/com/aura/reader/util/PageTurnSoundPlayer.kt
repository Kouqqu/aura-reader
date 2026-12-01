package com.aura.reader.util

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.aura.reader.data.model.PageTurnSoundStyle
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural paper-rustle sound synthesizer for page turns.
 * Generates short band-pass filtered noise bursts with realistic paper-flip envelopes
 * (zero bundled audio assets, does not grab audio focus or interrupt music/ambient audio).
 */
object PageTurnSoundPlayer {
    private const val SAMPLE_RATE = 22050
    private val executor = Executors.newSingleThreadExecutor()
    private val cache = HashMap<PageTurnSoundStyle, ShortArray>(3)

    fun play(style: PageTurnSoundStyle) {
        if (style == PageTurnSoundStyle.OFF) return
        executor.execute {
            try {
                val pcm = synchronized(cache) {
                    cache.getOrPut(style) { synthesize(style) }
                }
                val bufferBytes = pcm.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                val durationMs = (pcm.size * 1000L / SAMPLE_RATE) + 40L
                Thread.sleep(durationMs)
                try {
                    track.stop()
                } catch (_: Exception) {}
                track.release()
            } catch (_: Exception) {
                // Ignore audio errors on devices without output or under Robolectric
            }
        }
    }

    private fun synthesize(style: PageTurnSoundStyle): ShortArray {
        val durationMs = when (style) {
            PageTurnSoundStyle.SOFT -> 115
            PageTurnSoundStyle.NORMAL -> 155
            PageTurnSoundStyle.OLD_BOOK -> 215
            PageTurnSoundStyle.OFF -> 0
        }
        val numSamples = (SAMPLE_RATE * durationMs) / 1000
        if (numSamples <= 0) return ShortArray(0)

        val rng = Random(style.ordinal * 7919 + 42)
        val out = ShortArray(numSamples)

        // Two-pole gentle band-pass state variables
        var lp1 = 0.0
        var lp2 = 0.0
        var hpPrevIn = 0.0
        var hpPrevOut = 0.0

        val lpAlpha = when (style) {
            PageTurnSoundStyle.SOFT -> 0.28
            PageTurnSoundStyle.NORMAL -> 0.38
            PageTurnSoundStyle.OLD_BOOK -> 0.22
            PageTurnSoundStyle.OFF -> 0.30
        }
        val hpAlpha = when (style) {
            PageTurnSoundStyle.SOFT -> 0.84
            PageTurnSoundStyle.NORMAL -> 0.80
            PageTurnSoundStyle.OLD_BOOK -> 0.88
            PageTurnSoundStyle.OFF -> 0.82
        }
        val masterGain = when (style) {
            PageTurnSoundStyle.SOFT -> 0.22
            PageTurnSoundStyle.NORMAL -> 0.34
            PageTurnSoundStyle.OLD_BOOK -> 0.38
            PageTurnSoundStyle.OFF -> 0.0
        }

        for (i in 0 until numSamples) {
            val t = i.toDouble() / numSamples

            // White noise input
            val noise = rng.nextDouble() * 2.0 - 1.0

            // High-pass (removes muddy low rumble)
            val hp = hpAlpha * (hpPrevOut + noise - hpPrevIn)
            hpPrevIn = noise
            hpPrevOut = hp

            // Cascaded low-pass (shapes paper fiber texture)
            lp1 += lpAlpha * (hp - lp1)
            lp2 += lpAlpha * (lp1 - lp2)

            // Realistic two-phase page-flip envelope: initial lift + main sweep + soft settle
            val attack = (t / 0.14).coerceIn(0.0, 1.0)
            val mainSweep = sin(PI * t) * exp(-2.4 * t)
            val liftBump = 0.45 * exp(-((t - 0.18) * (t - 0.18)) / 0.012)
            val settleBump = if (style == PageTurnSoundStyle.OLD_BOOK) {
                0.35 * exp(-((t - 0.62) * (t - 0.62)) / 0.025) * (0.7 + 0.3 * sin(t * 95.0))
            } else {
                0.22 * exp(-((t - 0.58) * (t - 0.58)) / 0.018)
            }
            val env = attack * (mainSweep + liftBump + settleBump)

            val sample = (lp2 * env * masterGain * 32767.0).toInt().coerceIn(-32767, 32767)
            out[i] = sample.toShort()
        }
        return out
    }
}
