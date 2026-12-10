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
    RULE_OF_THIRDS("3rds"),
    GOLDEN_RATIO("Golden"),
    CENTER_CROSSHAIR("Cross")
}

enum class ProCaptureFormat(val label: String) {
    JPEG("JPG"),
    HEIF("HEIF"),
    RAW_DNG("DNG"),
    RAW_PLUS_JPEG("RAW+JPG")
}

enum class ProControlTab(val label: String) {
    EXPOSURE("EXP"),
    FOCUS("FOCUS"),
    COLOR("COLOR"),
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
    val shutterRangeNs: LongRange = 125_000L..30_000_000_000L,
    val evRangeStops: ClosedFloatingPointRange<Float> = -3f..3f,
    val evStep: Float = 1f / 3f,
    val availableApertures: List<Float> = emptyList(),
    val minFocusDistanceDiopters: Float = 10f,
    val supportsManualSensor: Boolean = false,
    val supportsManualFocus: Boolean = false,
    val supportsRawCapture: Boolean = false,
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

    // 2. Focus & Lens (defaults to Auto Focus AF-S)
    val focusMode: ProFocusMode = ProFocusMode.AF_S,
    val manualFocusNormalized: Float = 0.0f, // 0.0 = Infinity, 1.0 = Macro
    val focusPeakingColor: FocusPeakingColor = FocusPeakingColor.GREEN,
    val focusLoupeEnabled: Boolean = true,
    val focusLoupeZoom: Float = 2.5f,
    val selectedPhysicalLensId: String? = null,

    // 3. White Balance & Color
    val wbAuto: Boolean = true,
    val wbPreset: WbPreset = WbPreset.AUTO,
    val wbKelvin: Int = 5200,
    val tintShift: Float = 0f, // -1.0 (Green) .. +1.0 (Magenta)
    val colorProfile: ProColorProfile = ProColorProfile.STANDARD,
    val customLutName: String? = null,
    val customLutPath: String? = null,
    val contrastAdjust: Float = 0f, // -1.0 .. +1.0
    val saturationAdjust: Float = 0f, // -1.0 .. +1.0
    val sharpnessAdjust: Float = 0f, // -1.0 .. +1.0

    // 4. Metering, Overlays & Assist (Histogram, 3rds Grid & Spirit Level active in Pro Mode)
    val meteringMode: ProMeteringMode = ProMeteringMode.MATRIX,
    val spotMeterX: Float = 0.5f,
    val spotMeterY: Float = 0.5f,
    val aeLocked: Boolean = false,
    val afLocked: Boolean = false,
    val histogramMode: HistogramMode = HistogramMode.RGB,
    val zebraMode: ZebraMode = ZebraMode.OFF,
    val compositionOverlay: CompositionOverlay = CompositionOverlay.RULE_OF_THIRDS,
    val showSpiritLevel: Boolean = true,

    // 5. Capture & Automation
    val captureFormat: ProCaptureFormat = ProCaptureFormat.JPEG,
    val aebEnabled: Boolean = false,
    val aebStepEv: Float = 1.0f,
    val intervalometerEnabled: Boolean = false,
    val intervalSeconds: Int = 3,
    val intervalShotCount: Int = 5
) {
    val hasManualExposure: Boolean
        get() = !isoAuto || !shutterAuto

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
        val Default = ProSettings()
    }
}
