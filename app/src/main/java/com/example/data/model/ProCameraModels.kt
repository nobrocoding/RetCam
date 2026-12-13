package com.example.data.model

import com.squareup.moshi.JsonClass
import java.util.Locale
import kotlin.math.roundToInt

enum class ProFocusMode(val shortLabel: String) {
    AF_C("AF-C"),
    AF_S("AF-S"),
    MF("MF")
}

enum class FocusPeakingColor(val label: String) {
    OFF("Off"),
    RED("Red"),
    YELLOW("Yellow"),
    GREEN("Green")
}

enum class WbPreset(val label: String, val kelvin: Int) {
    AUTO("Auto", 5500),
    DAYLIGHT("Daylight", 5500),
    CLOUDY("Cloudy", 6500),
    TUNGSTEN("Tungsten", 3200),
    FLUORESCENT("Fluor.", 4200),
    CUSTOM("Kelvin", 5500)
}

enum class ProColorProfile(val label: String) {
    STANDARD("Standard"),
    FLAT_LOG("Flat / Log"),
    MONOCHROME("Mono")
}

enum class ProMeteringMode(val label: String) {
    MATRIX("Matrix"),
    CENTER_WEIGHTED("Center"),
    SPOT("Spot")
}

enum class HistogramMode(val label: String) {
    OFF("Off"),
    RGB("RGB"),
    LUMA("Luma")
}

enum class ZebraMode(val label: String) {
    OFF("Off"),
    HIGHLIGHTS("Hi"),
    SHADOWS("Lo"),
    BOTH("Both")
}

enum class CompositionOverlay(val label: String) {
    NONE("Off"),
    RULE_OF_THIRDS("3rds")
}

enum class ProCaptureFormat(val label: String) {
    JPEG("JPG"),
    RAW_DNG("RAW")
}

enum class ProControlTab(val label: String) {
    EXPOSURE("EXP"),
    FOCUS("FOCUS"),
    COLOR("WB"),
    ASSIST("ASSIST"),
    CAPTURE("SHOOT")
}

/** The 5 core controls displayed in the dark charcoal Pro strip directly beneath the viewfinder. */
enum class ProCoreControl(val label: String) {
    ISO("ISO"),
    SHUTTER("SHUTTER"),
    EV("EV"),
    MF("MF"),
    WB("WB")
}

data class PhysicalLensOption(
    val cameraId: String,
    val label: String,
    val focalLengthMm: Float,
    val zoomEquivalent: Float,
    val isUltraWide: Boolean = false,
    val isTelephoto: Boolean = false
)

data class CameraHardwareCapabilities(
    val isoRange: IntRange = 50..6400,
    val shutterRangeNs: LongRange = 125_000L..1_000_000_000L,
    val evRangeStops: ClosedFloatingPointRange<Float> = -3f..3f,
    val evStep: Float = 1f / 3f,
    val availableApertures: List<Float> = emptyList(),
    val minFocusDistanceDiopters: Float = 0f,
    val supportsManualSensor: Boolean = false,
    val supportsManualFocus: Boolean = false,
    val supportsManualPostProcessing: Boolean = false,
    val supportsRawCapture: Boolean = false,
    val supportsRawJpegOutput: Boolean = false,
    val physicalLenses: List<PhysicalLensOption> = emptyList(),
    val activeCameraId: String = ""
)

data class HistogramData(
    val luma: FloatArray = FloatArray(BIN_COUNT),
    val red: FloatArray = FloatArray(BIN_COUNT),
    val green: FloatArray = FloatArray(BIN_COUNT),
    val blue: FloatArray = FloatArray(BIN_COUNT)
) {
    companion object {
        const val BIN_COUNT = 64
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HistogramData) return false
        return luma.contentEquals(other.luma) &&
            red.contentEquals(other.red) &&
            green.contentEquals(other.green) &&
            blue.contentEquals(other.blue)
    }

    override fun hashCode(): Int {
        var result = luma.contentHashCode()
        result = 31 * result + red.contentHashCode()
        result = 31 * result + green.contentHashCode()
        result = 31 * result + blue.contentHashCode()
        return result
    }
}

data class LevelOrientation(
    val pitchDegrees: Float = 0f,
    val rollDegrees: Float = 0f
) {
    val isLevel: Boolean
        get() = kotlin.math.abs(rollDegrees) <= 1.5f && kotlin.math.abs(pitchDegrees) <= 3.0f
}

data class ProAutomationState(
    val modeLabel: String,
    val currentShot: Int,
    val totalShots: Int,
    val nextShotCountdownSec: Int = 0
)

/**
 * Full manual Pro Mode state, serializable to JSON via Moshi for C1 / C2 presets.
 */
@JsonClass(generateAdapter = true)
data class ProSettings(
    // 1. Exposure & Sensor (all default to Auto so user can adjust just one setting)
    val isoAuto: Boolean = true,
    val isoValue: Int = 400,
    val shutterAuto: Boolean = true,
    val shutterSpeedNs: Long = 8_000_000L, // 1/125s
    val evAuto: Boolean = true,
    val evCompensationStops: Float = 0f,
    val selectedAperture: Float? = null,

    // 2. Focus (defaults to Auto Focus; MF enables manual diopter focus)
    val focusMode: ProFocusMode = ProFocusMode.AF_S,
    val manualFocusNormalized: Float = 0.0f, // 0.0 = Infinity, 1.0 = Macro
    val focusPeakingColor: FocusPeakingColor = FocusPeakingColor.OFF,
    val focusLoupeEnabled: Boolean = false,
    val focusLoupeZoom: Float = 2.5f,
    val selectedPhysicalLensId: String? = null,

    // 3. White Balance (Auto or Manual Kelvin 2000K..8000K)
    val wbAuto: Boolean = true,
    val wbPreset: WbPreset = WbPreset.AUTO,
    val wbKelvin: Int = 5200,
    val tintShift: Float = 0f,
    val colorProfile: ProColorProfile = ProColorProfile.STANDARD,
    val customLutName: String? = null,
    val customLutPath: String? = null,
    val contrastAdjust: Float = 0f,
    val saturationAdjust: Float = 0f,
    val sharpnessAdjust: Float = 0f,

    // 4. Overlays & Assists (Live Histogram, Rule of Thirds Grid, Electronic Spirit Level)
    val meteringMode: ProMeteringMode = ProMeteringMode.MATRIX,
    val spotMeterX: Float = 0.5f,
    val spotMeterY: Float = 0.5f,
    val aeLocked: Boolean = false,
    val afLocked: Boolean = false,
    val histogramMode: HistogramMode = HistogramMode.RGB,
    val zebraMode: ZebraMode = ZebraMode.OFF,
    val compositionOverlay: CompositionOverlay = CompositionOverlay.RULE_OF_THIRDS,
    val showSpiritLevel: Boolean = true,

    // 5. Capture Format (JPEG or RAW) & Interval Shooting
    val captureFormat: ProCaptureFormat = ProCaptureFormat.JPEG,
    val aebEnabled: Boolean = false,
    val aebStepEv: Float = 1.0f,
    val intervalometerEnabled: Boolean = false,
    val intervalSeconds: Int = 3,
    val intervalShotCount: Int = 5
) {
    val hasManualExposure: Boolean
        get() = !isoAuto || !shutterAuto

    /**
     * True only when at least one hardware Camera2Interop control (ISO, Shutter, EV, MF, or Kelvin WB)
     * has been manually customized away from Auto. Used to avoid unnecessary Camera2 session updates
     * when toggling Pro Mode ON/OFF with default Auto settings.
     */
    val hasAnyManualCamera2Override: Boolean
        get() = !isoAuto ||
            !shutterAuto ||
            (!evAuto && kotlin.math.abs(evCompensationStops) > 0.01f) ||
            focusMode == ProFocusMode.MF ||
            !wbAuto

    /**
     * Strictly clamps all manual sensor parameters to the active device's supported
     * CameraCharacteristics ranges and normalizes unused legacy options so Camera2Interop
     * never receives out-of-range or unsupported values.
     */
    fun clampedTo(caps: CameraHardwareCapabilities): ProSettings {
        val safeIsoMin = caps.isoRange.first.coerceAtLeast(1)
        val safeIsoMax = caps.isoRange.last.coerceAtLeast(safeIsoMin)
        val safeShutterMin = caps.shutterRangeNs.first.coerceAtLeast(1_000L)
        val safeShutterMax = caps.shutterRangeNs.last.coerceAtLeast(safeShutterMin)
        val safeEvMin = caps.evRangeStops.start.coerceAtMost(0f)
        val safeEvMax = caps.evRangeStops.endInclusive.coerceAtLeast(0f)

        return copy(
            isoValue = isoValue.coerceIn(safeIsoMin, safeIsoMax),
            shutterSpeedNs = shutterSpeedNs.coerceIn(safeShutterMin, safeShutterMax),
            evCompensationStops = if (evAuto) 0f else evCompensationStops.coerceIn(safeEvMin, safeEvMax),
            manualFocusNormalized = manualFocusNormalized.coerceIn(0f, 1f),
            wbKelvin = wbKelvin.coerceIn(MIN_WB_KELVIN, MAX_WB_KELVIN),
            intervalSeconds = intervalSeconds.coerceIn(1, 60),
            intervalShotCount = intervalShotCount.coerceIn(2, 50),
            // Keep disabled legacy extras inert so capture & film packs remain unaffected
            selectedAperture = null,
            selectedPhysicalLensId = null,
            focusPeakingColor = FocusPeakingColor.OFF,
            focusLoupeEnabled = false,
            tintShift = 0f,
            colorProfile = ProColorProfile.STANDARD,
            customLutName = null,
            customLutPath = null,
            contrastAdjust = 0f,
            saturationAdjust = 0f,
            sharpnessAdjust = 0f,
            meteringMode = ProMeteringMode.MATRIX,
            aeLocked = false,
            afLocked = false,
            zebraMode = ZebraMode.OFF,
            aebEnabled = false
        )
    }

    fun isCoreControlAuto(control: ProCoreControl): Boolean = when (control) {
        ProCoreControl.ISO -> isoAuto
        ProCoreControl.SHUTTER -> shutterAuto
        ProCoreControl.EV -> evAuto
        ProCoreControl.MF -> focusMode != ProFocusMode.MF
        ProCoreControl.WB -> wbAuto
    }

    fun formattedCoreValue(control: ProCoreControl): String = when (control) {
        ProCoreControl.ISO -> if (isoAuto) "AUTO" else isoValue.toString()
        ProCoreControl.SHUTTER -> formattedShutterShort()
        ProCoreControl.EV -> if (evAuto) "AUTO" else formattedEv()
        ProCoreControl.MF -> formattedFocusShort()
        ProCoreControl.WB -> if (wbAuto) "AUTO" else "${wbKelvin}K"
    }

    fun formattedShutter(): String {
        if (shutterAuto) return "AUTO"
        val sec = shutterSpeedNs / 1_000_000_000.0
        return if (sec >= 0.45) {
            if (sec >= 9.95) "${sec.roundToInt()}s" else String.format(Locale.US, "%.1fs", sec)
        } else {
            val denom = (1.0 / sec.coerceAtLeast(0.000125)).roundToInt().coerceAtLeast(1)
            "1/${denom}s"
        }
    }

    fun formattedShutterShort(): String {
        if (shutterAuto) return "AUTO"
        val sec = shutterSpeedNs / 1_000_000_000.0
        return if (sec >= 0.45) {
            if (sec >= 9.95) "${sec.roundToInt()}s" else String.format(Locale.US, "%.1fs", sec)
        } else {
            val denom = (1.0 / sec.coerceAtLeast(0.000125)).roundToInt().coerceAtLeast(1)
            "1/$denom"
        }
    }

    fun formattedFocusShort(): String {
        if (focusMode != ProFocusMode.MF) return "AUTO"
        return when {
            manualFocusNormalized <= 0.06f -> "∞"
            manualFocusNormalized >= 0.94f -> "MACRO"
            else -> {
                val meters = (1.0f / (manualFocusNormalized * 8f + 0.12f)).coerceIn(0.1f, 9.9f)
                String.format(Locale.US, "%.1fm", meters)
            }
        }
    }

    fun formattedEv(): String {
        if (evAuto) return "AUTO"
        val rounded = (evCompensationStops * 3f).roundToInt() / 3f
        return when {
            kotlin.math.abs(rounded) < 0.05f -> "0.0"
            rounded > 0f -> String.format(Locale.US, "+%.1f", rounded)
            else -> String.format(Locale.US, "%.1f", rounded)
        }
    }

    fun formattedWb(): String = if (wbAuto) "AWB" else "${wbKelvin}K"

    companion object {
        const val MIN_WB_KELVIN = 2000
        const val MAX_WB_KELVIN = 8000
        val Default = ProSettings()
    }
}
