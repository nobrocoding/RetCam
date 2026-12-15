package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaActionSound
import android.media.SoundPool
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Low-latency analog mechanical sound engine for RetCam powered by [SoundPool]:
 * - Crisp mechanical Polaroid shutter snap
 * - Motorized roller whirr synced with photo ejection
 * - Film cartridge latch-release click & solid cartridge snap-in clunk
 * - Subtle mechanical switch click (Flash, Aspect Ratio, Camera Flip)
 * - Precision gear detent tick (Zoom tick-bar & pinch notches)
 * - Photo Booth countdown pip
 * - Global [isMuted] toggle controlled from Camera Settings
 */
class RetCamSoundEngine(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager: AudioManager? =
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    @Volatile
    var isMuted: Boolean = false

    /**
     * Respects both the in-app mute toggle and the live system ringer mode:
     * - RINGER_MODE_NORMAL: play sounds (unless muted in settings)
     * - RINGER_MODE_VIBRATE / RINGER_MODE_SILENT: mute all sound effects
     */
    private fun shouldPlaySound(): Boolean {
        if (isMuted) return false
        val ringerMode = runCatching { audioManager?.ringerMode }.getOrNull()
            ?: AudioManager.RINGER_MODE_NORMAL
        return ringerMode == AudioManager.RINGER_MODE_NORMAL
    }

    private val mediaActionSound: MediaActionSound? = runCatching {
        MediaActionSound().apply {
            load(MediaActionSound.SHUTTER_CLICK)
        }
    }.onFailure {
        Log.w(TAG, "MediaActionSound unavailable", it)
    }.getOrNull()

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    @Volatile private var shutterSoundId: Int = 0
    @Volatile private var ejectionSoundId: Int = 0
    @Volatile private var latchReleaseSoundId: Int = 0
    @Volatile private var cartridgeSnapSoundId: Int = 0
    @Volatile private var switchClickSoundId: Int = 0
    @Volatile private var detentTickSoundId: Int = 0
    @Volatile private var countdownTickSoundId: Int = 0

    @Volatile private var shutterLoaded: Boolean = false
    @Volatile private var ejectionLoaded: Boolean = false
    @Volatile private var latchReleaseLoaded: Boolean = false
    @Volatile private var cartridgeSnapLoaded: Boolean = false
    @Volatile private var switchClickLoaded: Boolean = false
    @Volatile private var detentTickLoaded: Boolean = false
    @Volatile private var countdownTickLoaded: Boolean = false

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                when (sampleId) {
                    shutterSoundId -> shutterLoaded = true
                    ejectionSoundId -> ejectionLoaded = true
                    latchReleaseSoundId -> latchReleaseLoaded = true
                    cartridgeSnapSoundId -> cartridgeSnapLoaded = true
                    switchClickSoundId -> switchClickLoaded = true
                    detentTickSoundId -> detentTickLoaded = true
                    countdownTickSoundId -> countdownTickLoaded = true
                }
            }
        }
        prepareSynthesizedSounds()
    }

    /** Crisp mechanical Polaroid shutter snap. */
    fun playShutterClick() {
        if (!shouldPlaySound()) return
        var playedCustom = false
        if (shutterLoaded && shutterSoundId != 0) {
            runCatching {
                soundPool.play(shutterSoundId, 0.94f, 0.94f, 3, 0, 1.0f)
                playedCustom = true
            }
        }
        if (!playedCustom) {
            runCatching {
                mediaActionSound?.play(MediaActionSound.SHUTTER_CLICK)
            }
        }
    }

    /** Motorized Polaroid roller whirr synced with the print sliding out of the slot. */
    fun playFilmEjection() {
        if (!shouldPlaySound()) return
        if (ejectionLoaded && ejectionSoundId != 0) {
            runCatching {
                soundPool.play(ejectionSoundId, 0.82f, 0.82f, 2, 0, 1.0f)
            }
        }
    }

    /** Mechanical cartridge bay latch-release click when ejecting an old film pack. */
    fun playCartridgeLatchRelease() {
        if (!shouldPlaySound()) return
        if (latchReleaseLoaded && latchReleaseSoundId != 0) {
            runCatching {
                soundPool.play(latchReleaseSoundId, 0.78f, 0.78f, 2, 0, 1.0f)
            }
        }
    }

    /** Solid, weighty cartridge snap-in clunk when a new film pack locks into place. */
    fun playCartridgeSnapIn() {
        if (!shouldPlaySound()) return
        if (cartridgeSnapLoaded && cartridgeSnapSoundId != 0) {
            runCatching {
                soundPool.play(cartridgeSnapSoundId, 0.88f, 0.88f, 2, 0, 1.0f)
            }
        }
    }

    /** Subtle mechanical tactile switch click for Flash, Aspect Ratio, and Camera Flip toggles. */
    fun playSwitchClick(pitch: Float = 1.0f) {
        if (!shouldPlaySound()) return
        if (switchClickLoaded && switchClickSoundId != 0) {
            runCatching {
                soundPool.play(switchClickSoundId, 0.56f, 0.56f, 1, 0, pitch.coerceIn(0.85f, 1.25f))
            }
        }
    }

    @Volatile private var lastZoomTickMs: Long = 0L

    /** Ultra-subtle precision dial detent tick for zoom dial dragging and pinch notches. */
    fun playZoomDetentTick(normalizedZoom: Float = 0.5f) {
        if (!shouldPlaySound()) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastZoomTickMs < 36L) return
        lastZoomTickMs = now
        if (detentTickLoaded && detentTickSoundId != 0) {
            // Subtle pitch lift as zoom increases (0.94x at 1x -> 1.14x at 8x)
            val rate = (0.94f + normalizedZoom.coerceIn(0f, 1f) * 0.20f)
            runCatching {
                soundPool.play(detentTickSoundId, 0.36f, 0.36f, 1, 0, rate)
            }
        }
    }

    /** Clean mechanical Photo Booth countdown pip. */
    fun playCountdownTick() {
        if (!shouldPlaySound()) return
        if (countdownTickLoaded && countdownTickSoundId != 0) {
            runCatching {
                soundPool.play(countdownTickSoundId, 0.60f, 0.60f, 1, 0, 1.0f)
            }
        }
    }

    fun release() {
        runCatching { mediaActionSound?.release() }
        runCatching { soundPool.release() }
    }

    private fun prepareSynthesizedSounds() {
        runCatching {
            val cacheDir = File(appContext.cacheDir, "retcam_sfx").apply { mkdirs() }

            fun loadSfx(fileName: String, minBytes: Int, generator: () -> ShortArray): Int {
                val wav = File(cacheDir, fileName)
                if (!wav.exists() || wav.length() < minBytes) {
                    writeWavFile(wav, generator())
                }
                return soundPool.load(wav.absolutePath, 1)
            }

            shutterSoundId = loadSfx("mechanical_shutter_v3.wav", 512, ::generateMechanicalShutterPcm)
            ejectionSoundId = loadSfx("polaroid_eject_v3.wav", 1024, ::generatePolaroidEjectionPcm)
            latchReleaseSoundId = loadSfx("cartridge_latch_v1.wav", 256, ::generateCartridgeLatchReleasePcm)
            cartridgeSnapSoundId = loadSfx("cartridge_snap_v1.wav", 512, ::generateCartridgeSnapInPcm)
            switchClickSoundId = loadSfx("tactile_switch_v1.wav", 128, ::generateSwitchClickPcm)
            detentTickSoundId = loadSfx("zoom_detent_v1.wav", 128, ::generateZoomDetentTickPcm)
            countdownTickSoundId = loadSfx("countdown_tick_v2.wav", 256, ::generateCountdownTickPcm)
        }.onFailure { error ->
            Log.w(TAG, "Unable to prepare synthesized camera SFX", error)
        }
    }

    /**
     * Synthesizes a crisp 115ms mechanical Polaroid leaf-shutter snap:
     * sharp blade-open snap (0ms), damped metallic chassis resonance, and blade-close click (26ms).
     */
    private fun generateMechanicalShutterPcm(): ShortArray {
        val sampleRate = SAMPLE_RATE
        val durationSec = 0.115
        val totalSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(totalSamples)
        val rng = Random(108)

        var bpNoise = 0.0
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val white = rng.nextDouble(-1.0, 1.0)
            bpNoise = bpNoise * 0.50 + white * 0.50

            val snap1 = (bpNoise * 0.88 + sin(2.0 * PI * 1920.0 * t) * 0.36 + sin(2.0 * PI * 330.0 * t) * 0.45) *
                exp(-t * 180.0)

            val snap2 = if (t >= 0.026) {
                val dt = t - 0.026
                (bpNoise * 0.72 + sin(2.0 * PI * 1450.0 * dt) * 0.32 + sin(2.0 * PI * 245.0 * dt) * 0.52) *
                    exp(-dt * 150.0) * 0.86
            } else {
                0.0
            }

            val bodyThud = sin(2.0 * PI * 148.0 * t) * exp(-t * 68.0) * 0.34
            val mixed = (snap1 + snap2 + bodyThud).coerceIn(-0.96, 0.96)
            samples[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
        }
        return samples
    }

    /**
     * Synthesizes an ~850ms motorized Polaroid roller film-ejection whirr synced with slide-out:
     * latch release -> DC motor ramp + gear flutter + glossy print friction -> roller stop click.
     */
    private fun generatePolaroidEjectionPcm(): ShortArray {
        val sampleRate = SAMPLE_RATE
        val durationSec = 0.85
        val totalSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(totalSamples)
        val rng = Random(42)

        var motorPhase = 0.0
        var harmonicPhase = 0.0
        var filteredNoise = 0.0

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val norm = i.toDouble() / totalSamples

            val env = when {
                norm < 0.05 -> norm / 0.05
                norm < 0.87 -> 1.0
                else -> ((1.0 - norm) / 0.13).coerceIn(0.0, 1.0)
            }

            val baseFreq = when {
                norm < 0.10 -> 136.0 + (norm / 0.10) * 60.0
                norm > 0.85 -> 196.0 - ((norm - 0.85) / 0.15) * 70.0
                else -> 196.0 + sin(2.0 * PI * 15.0 * t) * 4.5
            }
            motorPhase += 2.0 * PI * baseFreq / sampleRate
            harmonicPhase += 2.0 * PI * (baseFreq * 2.5) / sampleRate

            val motorHum = sin(motorPhase) * 0.30 + sin(harmonicPhase) * 0.16
            val gearMod = 0.76 + 0.24 * sin(2.0 * PI * 44.0 * t)

            val white = rng.nextDouble(-1.0, 1.0)
            filteredNoise = filteredNoise * 0.80 + white * 0.20
            val paperSlide = filteredNoise * 0.36

            val latchClick = if (t < 0.014) {
                sin(2.0 * PI * 980.0 * t) * exp(-t * 230.0) * 0.55
            } else {
                0.0
            }

            val endClick = if (t in 0.76..0.80) {
                val dt = t - 0.76
                sin(2.0 * PI * 680.0 * dt) * exp(-dt * 180.0) * 0.38
            } else {
                0.0
            }

            val mixed = ((motorHum * gearMod + paperSlide) * env + latchClick + endClick)
                .coerceIn(-0.95, 0.95)
            samples[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
        }
        return samples
    }

    /**
     * Synthesizes a 120ms mechanical cartridge-bay latch release click + spring eject pop:
     * crisp metallic latch release (0ms) followed by a subtle hollow plastic door unseat (34ms).
     */
    private fun generateCartridgeLatchReleasePcm(): ShortArray {
        val sampleRate = SAMPLE_RATE
        val durationSec = 0.12
        val totalSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(totalSamples)
        val rng = Random(314)

        var lpNoise = 0.0
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val white = rng.nextDouble(-1.0, 1.0)
            lpNoise = lpNoise * 0.62 + white * 0.38

            // Crisp metallic latch unhook click (0ms)
            val latch = (sin(2.0 * PI * 2180.0 * t) * 0.45 + lpNoise * 0.72) * exp(-t * 220.0)

            // Hollow spring-assisted bay pop + cartridge slide start (32ms)
            val pop = if (t >= 0.032) {
                val dt = t - 0.032
                (sin(2.0 * PI * 360.0 * dt) * 0.48 + sin(2.0 * PI * 740.0 * dt) * 0.25 + lpNoise * 0.35) *
                    exp(-dt * 85.0)
            } else {
                0.0
            }

            val mixed = (latch + pop).coerceIn(-0.94, 0.94)
            samples[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
        }
        return samples
    }

    /**
     * Synthesizes a 165ms solid cartridge snap-in clunk:
     * brief plastic rail slide -> deep camera-body seating thump (18ms) -> sharp locking pawl snap (36ms).
     */
    private fun generateCartridgeSnapInPcm(): ShortArray {
        val sampleRate = SAMPLE_RATE
        val durationSec = 0.165
        val totalSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(totalSamples)
        val rng = Random(777)

        var bpNoise = 0.0
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val white = rng.nextDouble(-1.0, 1.0)
            bpNoise = bpNoise * 0.58 + white * 0.42

            // Brief rail contact friction (0..22ms)
            val rail = if (t < 0.025) {
                bpNoise * 0.28 * (t / 0.025)
            } else {
                0.0
            }

            // Solid housing seating thump (18ms)
            val clunk = if (t >= 0.018) {
                val dt = t - 0.018
                val bodyFreq = 128.0 - (dt * 260.0).coerceAtMost(42.0)
                (sin(2.0 * PI * bodyFreq * dt) * 0.72 + sin(2.0 * PI * 275.0 * dt) * 0.32 + bpNoise * 0.45) *
                    exp(-dt * 48.0)
            } else {
                0.0
            }

            // Crisp locking latch snap-home click (38ms)
            val lockSnap = if (t >= 0.038) {
                val dt = t - 0.038
                (sin(2.0 * PI * 1580.0 * dt) * 0.42 + sin(2.0 * PI * 2950.0 * dt) * 0.22 + bpNoise * 0.65) *
                    exp(-dt * 195.0)
            } else {
                0.0
            }

            val mixed = (rail + clunk + lockSnap).coerceIn(-0.96, 0.96)
            samples[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
        }
        return samples
    }

    /**
     * Synthesizes a crisp 32ms tactile analog micro-switch click for Flash, Aspect Ratio, and Camera Flip.
     */
    private fun generateSwitchClickPcm(): ShortArray {
        val sampleRate = SAMPLE_RATE
        val durationSec = 0.032
        val totalSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(totalSamples)
        val rng = Random(512)

        var noise = 0.0
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            noise = noise * 0.45 + rng.nextDouble(-1.0, 1.0) * 0.55

            val clickUp = (sin(2.0 * PI * 2450.0 * t) * 0.40 + sin(2.0 * PI * 620.0 * t) * 0.38 + noise * 0.62) *
                exp(-t * 280.0)
            val microBounce = if (t >= 0.010) {
                val dt = t - 0.010
                (sin(2.0 * PI * 1720.0 * dt) * 0.25 + noise * 0.32) * exp(-dt * 320.0)
            } else {
                0.0
            }

            val mixed = (clickUp + microBounce).coerceIn(-0.92, 0.92)
            samples[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
        }
        return samples
    }

    /**
     * Synthesizes an ultra-crisp 18ms mechanical dial detent tick for the zoom tick-bar & pinch notches.
     */
    private fun generateZoomDetentTickPcm(): ShortArray {
        val sampleRate = SAMPLE_RATE
        val durationSec = 0.018
        val totalSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(totalSamples)
        val rng = Random(901)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 420.0)
            val tick = (sin(2.0 * PI * 3100.0 * t) * 0.45 + sin(2.0 * PI * 1400.0 * t) * 0.35 +
                rng.nextDouble(-1.0, 1.0) * 0.30) * env
            samples[i] = (tick.coerceIn(-0.9, 0.9) * Short.MAX_VALUE).toInt().toShort()
        }
        return samples
    }

    /** Synthesizes a clean, subtle 48ms mechanical countdown tick. */
    private fun generateCountdownTickPcm(): ShortArray {
        val sampleRate = SAMPLE_RATE
        val totalSamples = (sampleRate * 0.048).toInt()
        val samples = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 90.0)
            val tone = (sin(2.0 * PI * 1120.0 * t) * 0.65 + sin(2.0 * PI * 2240.0 * t) * 0.25) * env
            samples[i] = (tone.coerceIn(-0.9, 0.9) * Short.MAX_VALUE).toInt().toShort()
        }
        return samples
    }

    private fun writeWavFile(file: File, pcmSamples: ShortArray) {
        val dataSize = pcmSamples.size * 2
        val byteRate = SAMPLE_RATE * 2
        val baos = ByteArrayOutputStream(44 + dataSize)

        fun writeString(s: String) = baos.write(s.toByteArray(Charsets.US_ASCII))
        fun writeIntLE(v: Int) {
            baos.write(v and 0xFF)
            baos.write((v shr 8) and 0xFF)
            baos.write((v shr 16) and 0xFF)
            baos.write((v shr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            baos.write(v and 0xFF)
            baos.write((v shr 8) and 0xFF)
        }

        writeString("RIFF")
        writeIntLE(36 + dataSize)
        writeString("WAVE")
        writeString("fmt ")
        writeIntLE(16)
        writeShortLE(1)
        writeShortLE(1)
        writeIntLE(SAMPLE_RATE)
        writeIntLE(byteRate)
        writeShortLE(2)
        writeShortLE(16)
        writeString("data")
        writeIntLE(dataSize)

        for (sample in pcmSamples) {
            writeShortLE(sample.toInt())
        }

        FileOutputStream(file).use { fos ->
            fos.write(baos.toByteArray())
            fos.flush()
        }
    }

    companion object {
        private const val TAG = "RetCamSoundEngine"
        private const val SAMPLE_RATE = 22_050
    }
}
