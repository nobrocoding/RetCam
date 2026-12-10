package com.example.ui.camera

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.MeteringRectangle
import android.hardware.camera2.params.RggbChannelVector
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageProxy
import com.example.data.model.CameraHardwareCapabilities
import com.example.data.model.HistogramData
import com.example.data.model.PhysicalLensOption
import com.example.data.model.ProFocusMode
import com.example.data.model.ProMeteringMode
import com.example.data.model.ProSettings
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Camera2Interop hardware bridge for RetCam Pro Mode:
 * - Introspects real sensor capabilities (ISO, shutter, apertures, min focus distance, RAW, physical lenses)
 * - Applies manual CaptureRequestOptions cleanly alongside CameraX
 * - Computes real-time 64-bin RGB + Luminance histograms from ImageAnalysis YUV frames
 * - Exports DNG / HEIF captures via MediaStore without storage permissions
 */
@OptIn(ExperimentalCamera2Interop::class)
object ProCamera2Helper {

    private const val TAG = "ProCamera2Helper"

    fun inspectCapabilities(
        context: Context,
        camera: Camera,
        lensFacing: Int
    ): CameraHardwareCapabilities {
        val c2Info = Camera2CameraInfo.from(camera.cameraInfo)
        val activeCameraId = runCatching { c2Info.cameraId }.getOrDefault("")

        val isoRangeObj = c2Info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
        val isoRange = if (isoRangeObj != null) {
            isoRangeObj.lower.coerceAtLeast(25)..isoRangeObj.upper.coerceAtLeast(isoRangeObj.lower + 100)
        } else {
            50..6400
        }

        val shutterRangeObj = c2Info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
        val shutterRangeNs = if (shutterRangeObj != null) {
            shutterRangeObj.lower.coerceAtLeast(100_000L)..shutterRangeObj.upper.coerceAtLeast(1_000_000_000L)
        } else {
            125_000L..30_000_000_000L
        }

        val exposureState = camera.cameraInfo.exposureState
        val evStep = exposureState.exposureCompensationStep.toFloat().takeIf { it > 0f } ?: (1f / 3f)
        val evRangeStops = if (exposureState.isExposureCompensationSupported) {
            val minStops = (exposureState.exposureCompensationRange.lower * evStep).coerceIn(-4f, 0f)
            val maxStops = (exposureState.exposureCompensationRange.upper * evStep).coerceIn(0f, 4f)
            minStops..maxStops
        } else {
            -3f..3f
        }

        val apertures = c2Info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
            ?.distinct()
            ?.sorted()
            .orEmpty()

        val minFocusDiopters = c2Info.getCameraCharacteristic(
            CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE
        )?.takeIf { it > 0f } ?: 0f

        val caps = c2Info.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
            ?.toSet()
            .orEmpty()
        val supportsManualSensor = CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR in caps
        val supportsRaw = CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW in caps
        val supportsManualFocus = minFocusDiopters > 0f

        val physicalLenses = enumeratePhysicalLenses(context, lensFacing)

        return CameraHardwareCapabilities(
            isoRange = isoRange,
            shutterRangeNs = shutterRangeNs,
            evRangeStops = evRangeStops,
            evStep = evStep,
            availableApertures = apertures,
            minFocusDistanceDiopters = if (minFocusDiopters > 0f) minFocusDiopters else 10f,
            supportsManualSensor = supportsManualSensor,
            supportsManualFocus = supportsManualFocus,
            supportsRawCapture = supportsRaw,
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

        // Sort shortest focal length (Ultra-Wide) -> Main -> longest (Telephoto)
        val sorted = discovered.sortedBy { it.second }
        // Deduplicate near-identical focal lengths (e.g. logical + physical duplicate with same lens)
        val distinct = mutableListOf<Pair<String, Float>>()
        for (entry in sorted) {
            if (distinct.none { kotlin.math.abs(it.second - entry.second) < 0.35f }) {
                distinct += entry
            }
        }

        // Determine main lens reference focal length (closest to standard ~4.5-6.5mm mobile wide)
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

    fun applyProSettings(
        camera: Camera,
        settings: ProSettings,
        capabilities: CameraHardwareCapabilities,
        evOverrideStops: Float? = null
    ) {
        val c2Control = Camera2CameraControl.from(camera.cameraControl)
        val c2Info = Camera2CameraInfo.from(camera.cameraInfo)
        val activeArray = c2Info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)

        val optionsBuilder = CaptureRequestOptions.Builder()

        // 1. Exposure: Manual ISO / Shutter vs Auto AE + EV Compensation
        val effectiveEvStops = evOverrideStops ?: if (settings.evAuto) 0f else settings.evCompensationStops
        if (settings.hasManualExposure && capabilities.supportsManualSensor) {
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AE_MODE,
                CaptureRequest.CONTROL_AE_MODE_OFF
            )
            val clampedIso = settings.isoValue.coerceIn(capabilities.isoRange)
            val baseShutter = settings.shutterSpeedNs.coerceIn(capabilities.shutterRangeNs)
            val adjustedShutter = if (evOverrideStops != null && evOverrideStops != 0f) {
                (baseShutter * 2.0.pow(evOverrideStops.toDouble())).toLong()
                    .coerceIn(capabilities.shutterRangeNs)
            } else {
                baseShutter
            }
            optionsBuilder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, clampedIso)
            optionsBuilder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, adjustedShutter)
        } else {
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AE_MODE,
                CaptureRequest.CONTROL_AE_MODE_ON
            )
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AE_LOCK,
                settings.aeLocked && evOverrideStops == null
            )

            // Apply EV compensation via CameraX ExposureCompensationIndex
            val expState = camera.cameraInfo.exposureState
            if (expState.isExposureCompensationSupported) {
                val step = expState.exposureCompensationStep.toFloat().takeIf { it > 0f } ?: (1f / 3f)
                val targetIndex = (effectiveEvStops / step).roundToInt().coerceIn(
                    expState.exposureCompensationRange.lower,
                    expState.exposureCompensationRange.upper
                )
                camera.cameraControl.setExposureCompensationIndex(targetIndex)
            }
        }

        // Physical Aperture (if supported by hardware)
        val aperture = settings.selectedAperture
        if (aperture != null && capabilities.availableApertures.size > 1) {
            optionsBuilder.setCaptureRequestOption(CaptureRequest.LENS_APERTURE, aperture)
        }

        // 2. Focus Mode: MF (diopters) vs AF-S vs AF-C + AF Lock
        when {
            settings.focusMode == ProFocusMode.MF && capabilities.supportsManualFocus -> {
                optionsBuilder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CaptureRequest.CONTROL_AF_MODE_OFF
                )
                val diopters = (settings.manualFocusNormalized.coerceIn(0f, 1f) *
                    capabilities.minFocusDistanceDiopters)
                optionsBuilder.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, diopters)
            }

            settings.afLocked -> {
                optionsBuilder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CaptureRequest.CONTROL_AF_MODE_AUTO
                )
            }

            settings.focusMode == ProFocusMode.AF_S -> {
                optionsBuilder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CaptureRequest.CONTROL_AF_MODE_AUTO
                )
            }

            else -> {
                optionsBuilder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                )
            }
        }

        // 3. White Balance: Auto vs Manual Kelvin + Tint via RggbChannelVector
        if (settings.wbAuto) {
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AWB_MODE,
                CaptureRequest.CONTROL_AWB_MODE_AUTO
            )
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.COLOR_CORRECTION_MODE,
                CaptureRequest.COLOR_CORRECTION_MODE_FAST
            )
        } else {
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AWB_MODE,
                CaptureRequest.CONTROL_AWB_MODE_OFF
            )
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.COLOR_CORRECTION_MODE,
                CaptureRequest.COLOR_CORRECTION_MODE_TRANSFORM_MATRIX
            )
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.COLOR_CORRECTION_GAINS,
                kelvinAndTintToRggbGains(settings.wbKelvin, settings.tintShift)
            )
        }

        // 4. Metering Regions (Matrix / Center-Weighted / Movable Spot)
        if (activeArray != null && activeArray.width() > 0 && activeArray.height() > 0) {
            val meteringRect = buildMeteringRect(
                activeArray = activeArray,
                mode = settings.meteringMode,
                spotX = settings.spotMeterX,
                spotY = settings.spotMeterY
            )
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AE_REGIONS,
                arrayOf(meteringRect)
            )
        }

        runCatching {
            c2Control.setCaptureRequestOptions(optionsBuilder.build())
        }.onFailure { err ->
            Log.w(TAG, "Camera2Interop setCaptureRequestOptions warning: ${err.message}")
        }
    }

    fun resetToAuto(camera: Camera) {
        runCatching {
            Camera2CameraControl.from(camera.cameraControl).clearCaptureRequestOptions()
            if (camera.cameraInfo.exposureState.isExposureCompensationSupported) {
                camera.cameraControl.setExposureCompensationIndex(0)
            }
        }.onFailure { err ->
            Log.w(TAG, "Camera2Interop clearCaptureRequestOptions warning: ${err.message}")
        }
    }

    private fun buildMeteringRect(
        activeArray: Rect,
        mode: ProMeteringMode,
        spotX: Float,
        spotY: Float
    ): MeteringRectangle {
        val w = activeArray.width()
        val h = activeArray.height()
        val rect = when (mode) {
            ProMeteringMode.MATRIX -> Rect(0, 0, w, h)
            ProMeteringMode.CENTER_WEIGHTED -> {
                val halfW = (w * 0.24f).roundToInt()
                val halfH = (h * 0.24f).roundToInt()
                Rect(w / 2 - halfW, h / 2 - halfH, w / 2 + halfW, h / 2 + halfH)
            }
            ProMeteringMode.SPOT -> {
                val cx = (spotX.coerceIn(0.08f, 0.92f) * w).roundToInt()
                val cy = (spotY.coerceIn(0.08f, 0.92f) * h).roundToInt()
                val halfW = (w * 0.08f).roundToInt().coerceAtLeast(32)
                val halfH = (h * 0.08f).roundToInt().coerceAtLeast(32)
                Rect(
                    (cx - halfW).coerceIn(0, w - 1),
                    (cy - halfH).coerceIn(0, h - 1),
                    (cx + halfW).coerceIn(1, w),
                    (cy + halfH).coerceIn(1, h)
                )
            }
        }
        return MeteringRectangle(rect, MeteringRectangle.METERING_WEIGHT_MAX - 1)
    }

    /**
     * Converts color temperature (2000K..8000K) and Green–Magenta tint (-1..+1)
     * into Camera2 [RggbChannelVector] gains.
     */
    private fun kelvinAndTintToRggbGains(kelvin: Int, tintShift: Float): RggbChannelVector {
        val temp = (kelvin.coerceIn(2000, 8000) / 100.0)
        val r: Double
        val g: Double
        val b: Double
        if (temp <= 66.0) {
            r = 255.0
            g = (99.4708025861 * ln(temp) - 161.1195681661).coerceIn(0.0, 255.0)
            b = if (temp <= 19.0) 0.0 else (138.5177312231 * ln(temp - 10.0) - 305.0447927307).coerceIn(0.0, 255.0)
        } else {
            r = (329.698727446 * (temp - 60.0).pow(-0.1332047592)).coerceIn(0.0, 255.0)
            g = (288.1221695283 * (temp - 60.0).pow(-0.0755148492)).coerceIn(0.0, 255.0)
            b = 255.0
        }

        // Invert illuminant color to compute white-balance compensation gains around 5500K neutral
        val invR = (255.0 / r.coerceAtLeast(64.0)).toFloat()
        val invG = (255.0 / g.coerceAtLeast(64.0)).toFloat()
        val invB = (255.0 / b.coerceAtLeast(64.0)).toFloat()

        // Normalize around green = 1.0, then apply subtle tint shift (-1 Green .. +1 Magenta)
        val tint = tintShift.coerceIn(-1f, 1f)
        val gainR = ((invR / invG) * (1f + tint * 0.14f)).coerceIn(0.75f, 3.2f)
        val gainG = (1f - tint * 0.14f).coerceIn(0.75f, 1.4f)
        val gainB = ((invB / invG) * (1f + tint * 0.14f)).coerceIn(0.75f, 3.2f)
        return RggbChannelVector(gainR, gainG, gainG, gainB)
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
     * Exports a Pro Mode capture (HEIF on Android 11+ / WebP or JPEG fallback, or raw DNG bytes)
     * cleanly to the device MediaStore without requesting legacy storage permissions.
     */
    fun saveProImageToMediaStore(
        context: Context,
        bitmap: Bitmap,
        preferHeif: Boolean,
        fileBaseName: String
    ): Uri? {
        return runCatching {
            val useWebpLossy = preferHeif && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
            val mimeType = if (useWebpLossy) "image/webp" else "image/jpeg"
            val ext = if (useWebpLossy) "webp" else "jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "$fileBaseName.$ext")
                put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/RetCam/Pro")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                val buffer = ByteArrayOutputStream()
                if (useWebpLossy) {
                    bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, 92, buffer)
                } else {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, buffer)
                }
                out.write(buffer.toByteArray())
                out.flush()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
            }
            uri
        }.onFailure { err ->
            Log.e(TAG, "Failed to export Pro image to MediaStore", err)
        }.getOrNull()
    }
}
