package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural real-time PCM audio engine synthesizing:
 * - Authentic Indian diesel tractor thumping engine (RPM-driven combustion pulses!)
 * - Dual-tone brass air horn
 * - Metallic gear shift clunk, hitch attach/detach clank, mission fanfare chime
 * - Ambient monsoon rain patter
 */
class TractorAudioEngine {
    @Volatile private var running = false
    @Volatile var enabled = true
    @Volatile var engineActive = false
    @Volatile var rpm = 0.22f
    @Volatile var basePitch = 1.0f
    @Volatile var hornActive = false
    @Volatile var rainVolume = 0f

    @Volatile private var shiftFxTimer = 0f
    @Volatile private var hitchFxTimer = 0f
    @Volatile private var chimeFxTimer = 0f

    private var workerThread: Thread? = null

    fun triggerShiftSound() { shiftFxTimer = 0.14f }
    fun triggerHitchSound() { hitchFxTimer = 0.22f }
    fun triggerRewardChime() { chimeFxTimer = 0.65f }

    fun start() {
        if (running) return
        running = true
        workerThread = Thread({ runLoop() }, "TractorAudioThread").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running = false
        workerThread?.interrupt()
        workerThread = null
    }

    private fun runLoop() {
        val sampleRate = 22050
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(1024)
        val bufferFrames = 512
        val samples = ShortArray(bufferFrames)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormatBuilderCompat.build(sampleRate)
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            return
        }

        try {
            track.play()
        } catch (_: Throwable) {
            track.release()
            return
        }

        var enginePhase = 0.0
        var subPhase = 0.0
        var hornPhase1 = 0.0
        var hornPhase2 = 0.0
        var rainFilter = 0.0
        var chimeClock = 0.0

        val twoPi = 2.0 * PI
        val invSr = 1.0 / sampleRate

        while (running) {
            if (!enabled) {
                samples.fill(0)
                track.write(samples, 0, bufferFrames)
                try { Thread.sleep(40) } catch (_: InterruptedException) { break }
                continue
            }

            val curRpm = rpm.toDouble().coerceIn(0.15, 1.0)
            val pitch = basePitch.toDouble().coerceIn(0.65, 1.35)
            // Classic slow heavy single/two-cylinder Indian tractor chug frequency (11 Hz idle → 34 Hz redline)
            val chugHz = (10.5 + curRpm * 24.0) * pitch
            val toneHz = (46.0 + curRpm * 92.0) * pitch
            val playEng = engineActive
            val hornOn = hornActive
            val rVol = rainVolume.toDouble().coerceIn(0.0, 1.0)

            for (i in 0 until bufferFrames) {
                var mix = 0.0

                // 1. Diesel tractor chugging engine
                if (playEng) {
                    enginePhase += chugHz * invSr
                    if (enginePhase >= 1.0) enginePhase -= 1.0
                    subPhase += toneHz * invSr
                    if (subPhase >= 1.0) subPhase -= 1.0

                    // Sharp diesel combustion impulse envelope per cylinder fire
                    val pulse = if (enginePhase < 0.28) {
                        val t = enginePhase / 0.28
                        sin(t * PI) * (1.0 - t * 0.4)
                    } else 0.10

                    val rumble = sin(subPhase * twoPi) * 0.60 + sin(subPhase * twoPi * 2.0) * 0.28
                    val grit = (Random.nextDouble() * 2.0 - 1.0) * 0.16 * (0.3 + curRpm * 0.7)
                    val engineSample = (rumble + grit) * pulse * (0.34 + curRpm * 0.22)
                    mix += engineSample
                }

                // 2. Iconic dual-tone Indian brass air horn (loud proud chord!)
                if (hornOn) {
                    hornPhase1 += 392.0 * invSr // G4
                    hornPhase2 += 493.88 * invSr // B4
                    if (hornPhase1 >= 1.0) hornPhase1 -= 1.0
                    if (hornPhase2 >= 1.0) hornPhase2 -= 1.0
                    val h1 = sin(hornPhase1 * twoPi) + 0.35 * sin(hornPhase1 * twoPi * 2.0)
                    val h2 = sin(hornPhase2 * twoPi) + 0.30 * sin(hornPhase2 * twoPi * 2.0)
                    mix += (h1 + h2) * 0.20
                }

                // 3. Ambient monsoon rain patter
                if (rVol > 0.02 && playEng) {
                    val white = Random.nextDouble() * 2.0 - 1.0
                    rainFilter = rainFilter * 0.78 + white * 0.22
                    mix += rainFilter * rVol * 0.14
                }

                // 4. One-shot FX: gear shift clunk
                if (shiftFxTimer > 0f) {
                    shiftFxTimer -= invSr.toFloat()
                    val env = (shiftFxTimer / 0.14f).coerceIn(0f, 1f).toDouble()
                    mix += sin(env * 42.0) * env * 0.28
                }

                // 5. One-shot FX: metallic trolley hitch clank
                if (hitchFxTimer > 0f) {
                    hitchFxTimer -= invSr.toFloat()
                    val env = (hitchFxTimer / 0.22f).coerceIn(0f, 1f).toDouble()
                    mix += (sin(env * 120.0) + sin(env * 215.0) * 0.6) * env * 0.24
                }

                // 6. Reward chime fanfare
                if (chimeFxTimer > 0f) {
                    chimeFxTimer -= invSr.toFloat()
                    chimeClock += invSr
                    val noteHz = when {
                        chimeFxTimer > 0.44f -> 523.25 // C5
                        chimeFxTimer > 0.22f -> 659.25 // E5
                        else -> 783.99 // G5
                    }
                    mix += sin(chimeClock * noteHz * twoPi) * 0.22
                } else {
                    chimeClock = 0.0
                }

                val clamped = mix.coerceIn(-0.98, 0.98)
                samples[i] = (clamped * 32767.0).toInt().toShort()
            }

            try {
                track.write(samples, 0, bufferFrames)
            } catch (_: Throwable) {
                break
            }
        }

        try {
            track.stop()
        } catch (_: Throwable) {}
        track.release()
    }
}

private object AudioFormatBuilderCompat {
    fun build(sampleRate: Int): AudioFormat =
        AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
}
