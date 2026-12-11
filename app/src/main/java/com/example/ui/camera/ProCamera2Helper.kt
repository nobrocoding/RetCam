package com.example.ui.camera

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.ColorSpaceTransform
import android.hardware.camera2.params.RggbChannelVector
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.util.Range
import android.util.Rational
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageProxy
import com.example.data.model.CameraHardwareCapabilities
import com.example.data.model.HistogramData
import com.example.data.model.PhysicalLensOption
import com.example.data.model.ProFocusMode
import com.example.data.model.ProSettings
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Camera2Interop hardware bridge for RetCam Pro Mode:
 * - Introspects exact sensor ranges (ISO, shutter speed, EV compensation, focus distance, capabilities)
 * - Strictly clamps every manual value to supported CameraCharacteristics bounds
 * - Cleanly toggles CONTROL_AE_MODE_OFF / CONTROL_AE_MODE_ON without stalling ImageCapture
 * - Computes real-time 64-bin RGB + Luminance histograms from ImageAnalysis YUV frames
 * - Exports lossless Pro RAW master / JPEG files cleanly via MediaStore
 */
@OptIn(ExperimentalCamera2Interop::class)
object ProCamera2Helper {

    private const val TAG = "ProCamera2Helper"

    private var lastEvCameraIdentity: Int = 0
    private var lastAppliedEvIndex: Int? = null

    private val IDENTITY_COLOR_TRANSFORM = ColorSpaceTransform(
        arrayOf(
            Rational(1, 1), Rational(0, 1), Rational(0, 1),
            Rational(0, 1), Rational(1, 1), Rational(0, 1),
            Rational(0, 1), Rational(0, 1), Rational(1, 1)
        )
    )

    fun inspectCapabilities(
        context: Context,
        camera: Camera,
        lensFacing: Int
    ): CameraHardwareCapabilities {
        val c2Info = Camera2CameraInfo.from(camera.cameraInfo)
        val activeCameraId = runCatching { c2Info.cameraId }.getOrDefault("")

        val isoRangeObj = runCatching {
            c2Info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
        }.getOrNull()
        val isoRange = if (isoRangeObj != null && isoRangeObj.lower > 0 && isoRangeObj.upper >= isoRangeObj.lower) {
            isoRangeObj.lower..isoRangeObj.upper
        } else {
            50..6400
        }

        val shutterRangeObj = runCatching {
            c2Info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
        }.getOrNull()
        val shutterRangeNs = if (
            shutterRangeObj != null &&
            shutterRangeObj.lower > 0L &&
            shutterRangeObj.upper >= shutterRangeObj.lower
        ) {
            shutterRangeObj.lower..shutterRangeObj.upper
        } else {
            125_000L..1_000_000_000L
        }

        val exposureState = camera.cameraInfo.exposureState
        val evStep = exposureState.exposureCompensationStep.toFloat().takeIf { it > 0f } ?: (1f / 3f)
        val evRangeStops = if (exposureState.isExposureCompensationSupported) {
            val minStops = (exposureState.exposureCompensationRange.lower * evStep).coerceIn(-4f, 0f)
            val maxStops = (exposureState.exposureCompensationRange.upper * evStep).coerceIn(0f, 4f)
            minStops..maxStops
        } else {
            -2f..2f
        }

        val minFocusDiopters = runCatching {
            c2Info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE)
        }.getOrNull()?.takeIf { it.isFinite() && it > 0f } ?: 0f

        val afModes = runCatching {
            c2Info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)
        }.getOrNull()?.toSet().orEmpty()

        val caps = runCatching {
            c2Info.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
        }.getOrNull()?.toSet().orEmpty()

        val supportsManualSensor =
            CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR in caps &&
                isoRangeObj != null &&
                shutterRangeObj != null

        val supportsManualPostProcessing =
            CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_POST_PROCESSING in caps

        val supportsManualFocus =
            minFocusDiopters > 0f && CaptureRequest.CONTROL_AF_MODE_OFF in afModes

        val supportedOutputFormats = runCatching {
            ImageCapture.getImageCaptureCapabilities(camera.cameraInfo).supportedOutputFormats
        }.getOrDefault(emptySet())

        val supportsRawSensor = CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW in caps
        val supportsRawJpegOutput = supportsRawSensor &&
            ImageCapture.OUTPUT_FORMAT_RAW_JPEG in supportedOutputFormats
        val supportsRawCapture = supportsRawSensor && (
            ImageCapture.OUTPUT_FORMAT_RAW in supportedOutputFormats ||
                supportsRawJpegOutput
            )

        val physicalLenses = enumeratePhysicalLenses(context, lensFacing)

        return CameraHardwareCapabilities(
            isoRange = isoRange,
            shutterRangeNs = shutterRangeNs,
            evRangeStops = evRangeStops,
            evStep = evStep,
            availableApertures = emptyList(),
            minFocusDistanceDiopters = minFocusDiopters,
            supportsManualSensor = supportsManualSensor,
            supportsManualFocus = supportsManualFocus,
            supportsManualPostProcessing = supportsManualPostProcessing,
            supportsRawCapture = supportsRawCapture,
            supportsRawJpegOutput = supportsRawJpegOutput,
            physicalLenses = physicalLenses,
            activeCameraId = activeCameraId
        )
    }

    private fun enumeratePhysicalLenses(context: Context, lensFacing: Int): List<PhysicalLensOption> {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return emptyList()
        val targetFacing = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
            CameraCharacteristics.LENS_FACING_FRONT
        } else {
            CameraCharacteristics.LENS_FACING_BACK
        }

        val discovered = mutableListOf<Pair<String, Float>>()
        runCatching {
            for (id in manager.cameraIdList) {
                val chars = manager.getCameraCharacteristics(id)
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                if (facing != targetFacing) continue
                val focal = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                    ?.firstOrNull()
                    ?.takeIf { it > 0f } ?: continue
                discovered += id to focal
            }
        }

        if (discovered.isEmpty()) return emptyList()

        val sorted = discovered.sortedBy { it.second }
        val distinct = mutableListOf<Pair<String, Float>>()
        for (entry in sorted) {
            if (distinct.none { kotlin.math.abs(it.second - entry.second) < 0.35f }) {
                distinct += entry
            }
        }

        val mainFocal = distinct.minByOrNull { kotlin.math.abs(it.second - 5.2f) }?.second
            ?: distinct.first().second

        return distinct.map { (id, focal) ->
            val ratio = (focal / mainFocal).coerceIn(0.4f, 10f)
            val isUw = ratio < 0.78f
            val isTele = ratio > 1.45f
            val label = when {
                isUw -> "0.5× UW"
                isTele -> String.format(Locale.US, "%.0f× TELE", ratio.coerceAtLeast(2f))
                else -> "1× WIDE"
            }
            PhysicalLensOption(
                cameraId = id,
                label = label,
                focalLengthMm = focal,
                zoomEquivalent = ratio,
                isUltraWide = isUw,
                isTelephoto = isTele
            )
        }
    }

    /**
     * Queries hardware-advertised [CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES]
     * for the requested lens facing and picks the smoothest supported range targeting 30–60 fps
     * (preferring [30, 60], then other 60fps ranges, then [30, 30] / highest supported <= 60).
     */
    fun selectSmoothPreviewFpsRange(context: Context, lensFacing: Int): Range<Int>? {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return null
        val targetFacing = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
            CameraCharacteristics.LENS_FACING_FRONT
        } else {
            CameraCharacteristics.LENS_FACING_BACK
        }

        return runCatching {
            val ranges = manager.cameraIdList
                .asSequence()
                .mapNotNull { id ->
                    val chars = manager.getCameraCharacteristics(id)
                    if (chars.get(CameraCharacteristics.LENS_FACING) == targetFacing) {
                        chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
                    } else {
                        null
                    }
                }
                .firstOrNull { it.isNotEmpty() }
                ?.toList()
                .orEmpty()

            if (ranges.isEmpty()) return null

            // Normalize if a vendor reports millifps (e.g. 30000..60000); Camera2 spec uses fps ints
            val standardRanges = ranges.filter { it.upper in 15..120 && it.lower in 1..it.upper }
            if (standardRanges.isEmpty()) return null

            // 1. Exact 30..60 fps dynamic smooth range
            standardRanges.firstOrNull { it.lower == 30 && it.upper == 60 }?.let { return it }

            // 2. Any 60fps range with lower bound >= 24 (e.g. [24, 60] or [60, 60]), closest lower to 30
            standardRanges
                .filter { it.upper == 60 && it.lower >= 24 }
                .minByOrNull { kotlin.math.abs(it.lower - 30) }
                ?.let { return it }

            // 3. Any range within 30..60 with smooth floor >= 24 (e.g. [30, 30] or [24, 30])
            standardRanges
                .filter { it.upper in 30..60 && it.lower >= 24 }
                .sortedWith(compareByDescending<Range<Int>> { it.upper }.thenByDescending { it.lower })
                .firstOrNull()
                ?.let { return it }

            // 4. Fallback: highest upper <= 60 (e.g. [15, 30])
            standardRanges
                .filter { it.upper in 30..60 }
                .sortedWith(compareByDescending<Range<Int>> { it.upper }.thenByDescending { it.lower })
                .firstOrNull()
        }.getOrNull()
    }

    /**
     * Applies Pro Mode Camera2Interop controls cleanly and safely:
     * - Sets CONTROL_AE_MODE_OFF with strictly clamped ISO & Shutter when either ISO or Shutter is manual
     * - Restores CONTROL_AE_MODE_ON when both ISO & Shutter are Auto so EV compensation works reliably
     * - Preserves smooth 30–60 fps preview range while AE is ON (never conflicts with manual shutter)
     * - Clamps manual Focus diopters strictly to [0f, minFocusDistanceDiopters]
     * - Applies manual Kelvin WB strictly within [2000K, 8000K] when hardware post-processing is supported
     */
    fun applyProSettings(
        camera: Camera,
        settings: ProSettings,
        capabilities: CameraHardwareCapabilities,
        preferredFpsRange: Range<Int>? = null
    ) {
        val safe = settings.clampedTo(capabilities)
        val c2Control = Camera2CameraControl.from(camera.cameraControl)
        val optionsBuilder = CaptureRequestOptions.Builder()

        // 1. Exposure: Manual ISO / Shutter vs Auto AE + EV Compensation
        val manualExposureActive = safe.hasManualExposure && capabilities.supportsManualSensor
        if (manualExposureActive) {
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AE_MODE,
                CaptureRequest.CONTROL_AE_MODE_OFF
            )
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AE_LOCK,
                false
            )
            val clampedIso = safe.isoValue.coerceIn(capabilities.isoRange)
            val clampedShutter = safe.shutterSpeedNs.coerceIn(capabilities.shutterRangeNs)
            optionsBuilder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, clampedIso)
            optionsBuilder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, clampedShutter)

            // Reset EV compensation index to 0 while manual AE is active
            applyEvCompensationIfChanged(camera, 0f)
        } else {
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AE_MODE,
                CaptureRequest.CONTROL_AE_MODE_ON
            )
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AE_LOCK,
                false
            )
            if (preferredFpsRange != null) {
                optionsBuilder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                    preferredFpsRange
                )
            }
            val targetEvStops = if (safe.evAuto) 0f else safe.evCompensationStops.coerceIn(capabilities.evRangeStops)
            applyEvCompensationIfChanged(camera, targetEvStops)
        }

        // 2. Focus: Manual Diopters (MF) vs Safe Continuous Picture AF (Auto)
        if (safe.focusMode == ProFocusMode.MF &&
            capabilities.supportsManualFocus &&
            capabilities.minFocusDistanceDiopters > 0f
        ) {
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AF_MODE,
                CaptureRequest.CONTROL_AF_MODE_OFF
            )
            val diopters = (safe.manualFocusNormalized.coerceIn(0f, 1f) *
                capabilities.minFocusDistanceDiopters)
                .coerceIn(0f, capabilities.minFocusDistanceDiopters)
            optionsBuilder.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, diopters)
        } else {
            // Always use CONTINUOUS_PICTURE for auto focus so ImageCapture never stalls waiting
            // for an untriggered AF_MODE_AUTO lock.
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AF_MODE,
                CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
            )
        }

        // 3. White Balance: Auto AWB vs Manual Kelvin (2000K..8000K)
        // Only disable hardware AWB when the sensor declares MANUAL_POST_PROCESSING;
        // FilmShaderRenderer also applies Kelvin shift in OpenGL so all devices respond smoothly.
        if (!safe.wbAuto && capabilities.supportsManualPostProcessing) {
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AWB_MODE,
                CaptureRequest.CONTROL_AWB_MODE_OFF
            )
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.COLOR_CORRECTION_MODE,
                CaptureRequest.COLOR_CORRECTION_MODE_TRANSFORM_MATRIX
            )
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.COLOR_CORRECTION_TRANSFORM,
                IDENTITY_COLOR_TRANSFORM
            )
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.COLOR_CORRECTION_GAINS,
                kelvinToRggbGains(safe.wbKelvin.coerceIn(ProSettings.MIN_WB_KELVIN, ProSettings.MAX_WB_KELVIN))
            )
        } else {
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AWB_MODE,
                CaptureRequest.CONTROL_AWB_MODE_AUTO
            )
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.COLOR_CORRECTION_MODE,
                CaptureRequest.COLOR_CORRECTION_MODE_FAST
            )
        }

        runCatching {
            c2Control.setCaptureRequestOptions(optionsBuilder.build())
        }.onFailure { err ->
            Log.w(TAG, "Camera2Interop setCaptureRequestOptions warning: ${err.message}")
        }
    }

    fun resetToAuto(
        camera: Camera,
        preferredFpsRange: Range<Int>? = null
    ) {
        runCatching {
            val c2Control = Camera2CameraControl.from(camera.cameraControl)
            if (preferredFpsRange != null) {
                // Atomically replaces any Pro Camera2 overrides while keeping smooth preview FPS
                val smoothOnly = CaptureRequestOptions.Builder()
                    .setCaptureRequestOption(
                        CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                        preferredFpsRange
                    )
                    .build()
                c2Control.setCaptureRequestOptions(smoothOnly)
            } else {
                c2Control.clearCaptureRequestOptions()
            }
            applyEvCompensationIfChanged(camera, 0f)
        }.onFailure { err ->
            Log.w(TAG, "Camera2Interop resetToAuto warning: ${err.message}")
        }
    }

    fun clearEvCache() {
        lastEvCameraIdentity = 0
        lastAppliedEvIndex = null
    }

    private fun applyEvCompensationIfChanged(camera: Camera, evStops: Float) {
        val expState = camera.cameraInfo.exposureState
        if (!expState.isExposureCompensationSupported) return
        val step = expState.exposureCompensationStep.toFloat().takeIf { it > 0f } ?: (1f / 3f)
        val range = expState.exposureCompensationRange
        val targetIndex = (evStops / step).roundToInt().coerceIn(range.lower, range.upper)
        val camId = System.identityHashCode(camera)
        if (camId == lastEvCameraIdentity && lastAppliedEvIndex == targetIndex) return
        lastEvCameraIdentity = camId
        lastAppliedEvIndex = targetIndex
        runCatching {
            camera.cameraControl.setExposureCompensationIndex(targetIndex)
        }.onFailure { err ->
            Log.w(TAG, "setExposureCompensationIndex($targetIndex) warning: ${err.message}")
        }
    }

    /**
     * Converts color temperature (2000K..8000K) into strictly clamped Camera2 [RggbChannelVector] gains.
     */
    private fun kelvinToRggbGains(kelvin: Int): RggbChannelVector {
        val temp = kelvin.coerceIn(ProSettings.MIN_WB_KELVIN, ProSettings.MAX_WB_KELVIN) / 100.0
        val r: Double
        val g: Double
        val b: Double
        if (temp <= 66.0) {
            r = 255.0
            g = (99.4708025861 * ln(temp) - 161.1195681661).coerceIn(0.0, 255.0)
            b = if (temp <= 19.0) {
                0.0
            } else {
                (138.5177312231 * ln(temp - 10.0) - 305.0447927307).coerceIn(0.0, 255.0)
            }
        } else {
            r = (329.698727446 * (temp - 60.0).pow(-0.1332047592)).coerceIn(0.0, 255.0)
            g = (288.1221695283 * (temp - 60.0).pow(-0.0755148492)).coerceIn(0.0, 255.0)
            b = 255.0
        }

        val invR = (255.0 / r.coerceAtLeast(64.0)).toFloat()
        val invG = (255.0 / g.coerceAtLeast(64.0)).toFloat()
        val invB = (255.0 / b.coerceAtLeast(64.0)).toFloat()

        val gainR = (invR / invG).takeIf { it.isFinite() }?.coerceIn(0.75f, 3.0f) ?: 1f
        val gainB = (invB / invG).takeIf { it.isFinite() }?.coerceIn(0.75f, 3.0f) ?: 1f
        return RggbChannelVector(gainR, 1f, 1f, gainB)
    }

    /**
     * Computes a real-time 64-bin RGB + Luminance histogram from a CameraX [ImageAnalysis] YUV frame.
     */
    fun computeHistogramFromYuv(image: ImageProxy): HistogramData {
        val bins = HistogramData.BIN_COUNT
        val lumaCounts = IntArray(bins)
        val redCounts = IntArray(bins)
        val greenCounts = IntArray(bins)
        val blueCounts = IntArray(bins)

        val width = image.width
        val height = image.height
        if (width <= 0 || height <= 0 || image.planes.size < 3) {
            return HistogramData()
        }

        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer

        val yRowStride = yPlane.rowStride
        val yPixelStride = yPlane.pixelStride
        val uvRowStride = uPlane.rowStride
        val uvPixelStride = uPlane.pixelStride

        val step = 4
        var maxCount = 1

        var row = 0
        while (row < height) {
            val yRowOffset = row * yRowStride
            val uvRowOffset = (row shr 1) * uvRowStride
            var col = 0
            while (col < width) {
                val yIdx = yRowOffset + col * yPixelStride
                val uvIdx = uvRowOffset + (col shr 1) * uvPixelStride
                if (yIdx < yBuf.limit() && uvIdx < uBuf.limit() && uvIdx < vBuf.limit()) {
                    val y = yBuf.get(yIdx).toInt() and 0xFF
                    val u = (uBuf.get(uvIdx).toInt() and 0xFF) - 128
                    val v = (vBuf.get(uvIdx).toInt() and 0xFF) - 128

                    val r = (y + ((1436 * v) shr 10)).coerceIn(0, 255)
                    val g = (y - ((352 * u + 731 * v) shr 10)).coerceIn(0, 255)
                    val b = (y + ((1815 * u) shr 10)).coerceIn(0, 255)

                    val lb = y shr 2
                    val rb = r shr 2
                    val gb = g shr 2
                    val bb = b shr 2

                    val lc = ++lumaCounts[lb]
                    val rc = ++redCounts[rb]
                    val gc = ++greenCounts[gb]
                    val bc = ++blueCounts[bb]

                    if (lc > maxCount) maxCount = lc
                    if (rc > maxCount) maxCount = rc
                    if (gc > maxCount) maxCount = gc
                    if (bc > maxCount) maxCount = bc
                }
                col += step
            }
            row += step
        }

        val invMax = 1f / maxCount.toFloat()
        val lumaNorm = FloatArray(bins) { (lumaCounts[it] * invMax).coerceIn(0f, 1f) }
        val redNorm = FloatArray(bins) { (redCounts[it] * invMax).coerceIn(0f, 1f) }
        val greenNorm = FloatArray(bins) { (greenCounts[it] * invMax).coerceIn(0f, 1f) }
        val blueNorm = FloatArray(bins) { (blueCounts[it] * invMax).coerceIn(0f, 1f) }
        return HistogramData(luma = lumaNorm, red = redNorm, green = greenNorm, blue = blueNorm)
    }

    /**
     * Exports a lossless uncompressed sensor master PNG to `Pictures/RetCam/RAW` via MediaStore
     * as a clean, non-stalling RAW fallback when hardware DNG is unavailable on the active stream.
     */
    fun saveLosslessRawFallbackToMediaStore(
        context: Context,
        bitmap: Bitmap,
        fileBaseName: String
    ): Uri? {
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "$fileBaseName.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/RetCam/RAW")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                val buffer = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, buffer)
                out.write(buffer.toByteArray())
                out.flush()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
            }
            uri
        }.onFailure { err ->
            Log.e(TAG, "Failed to export lossless RAW fallback master to MediaStore", err)
        }.getOrNull()
    }
}
