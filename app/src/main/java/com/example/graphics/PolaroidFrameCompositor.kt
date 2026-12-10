package com.example.graphics

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.data.model.AspectFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Final stage of the image pipeline: composites GPU-graded frames onto authentic instant-film
 * paper frames matching the selected [AspectFormat], including the 1x4 vertical Photo Booth strip,
 * and burns the film stock name and capture date onto the bottom chin for sharing & export.
 */
object PolaroidFrameCompositor {

    data class PhotoBoothResult(
        val innerStripBitmap: Bitmap,
        val fullCompositeBitmap: Bitmap
    )

    suspend fun composite(
        gradedPhoto: Bitmap,
        aspectFormat: AspectFormat = AspectFormat.SQUARE_1_1,
        filmPackName: String = "",
        createdAt: Long = System.currentTimeMillis()
    ): Bitmap = withContext(Dispatchers.Default) {
        val frameWidth = aspectFormat.compositeWidth
        val frameHeight = aspectFormat.compositeHeight

        val output = Bitmap.createBitmap(frameWidth, frameHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        drawPaperBase(canvas, frameWidth, frameHeight)

        val margin = (frameWidth * aspectFormat.sideMarginRatio).roundToInt()
        val photoWidth = frameWidth - margin * 2
        val photoHeight = (photoWidth / aspectFormat.photoAspectRatio).roundToInt()
            .coerceAtMost(frameHeight - margin * 2)
        val photoRect = Rect(margin, margin, margin + photoWidth, margin + photoHeight)

        drawPhotoInWindow(canvas, gradedPhoto, photoRect)
        if (filmPackName.isNotBlank()) {
            drawChinStamp(
                canvas = canvas,
                frameWidth = frameWidth,
                frameHeight = frameHeight,
                photoBottomY = photoRect.bottom,
                sideMargin = margin,
                aspectFormat = aspectFormat,
                filmPackName = filmPackName,
                createdAt = createdAt
            )
        }
        drawOuterPaperBorder(canvas, frameWidth, frameHeight)

        output
    }

    /**
     * Composites 4 GPU-graded frames into a single vertical 1x4 Photo Booth strip:
     * - [PhotoBoothResult.innerStripBitmap]: the 4 stacked frames separated by crisp cream bands
     *   (used inside the interactive developing card window).
     * - [PhotoBoothResult.fullCompositeBitmap]: the full 640x1980 framed Photo Booth strip JPEG
     *   with film stock name & capture date burned onto the bottom chin for export/sharing.
     */
    suspend fun compositePhotoBoothStrip(
        frames: List<Bitmap>,
        filmPackName: String = "Photo Booth (4-Shot Strip)",
        createdAt: Long = System.currentTimeMillis()
    ): PhotoBoothResult =
        withContext(Dispatchers.Default) {
            require(frames.isNotEmpty()) { "Photo booth strip requires at least one frame" }
            val normalizedFrames = List(4) { index -> frames[index.coerceAtMost(frames.lastIndex)] }

            val stripW = 640
            val stripH = 2040
            val margin = 44
            val gap = 20
            val frameW = stripW - margin * 2 // 552
            val frameH = 392                 // crisp 4-panel strip proportions
            val innerTotalH = frameH * 4 + gap * 3 // 1628 (leaves 368px bottom chin)

            // 1. Inner 1x4 emulsion strip (4 frames + thin warm cream separators)
            val innerStrip = Bitmap.createBitmap(frameW, innerTotalH, Bitmap.Config.ARGB_8888)
            val innerCanvas = Canvas(innerStrip)
            innerCanvas.drawColor(Color.parseColor("#F4F1EA"))

            normalizedFrames.forEachIndexed { idx, frame ->
                val top = idx * (frameH + gap)
                val destRect = Rect(0, top, frameW, top + frameH)
                drawPhotoInWindow(innerCanvas, frame, destRect)
            }

            // 2. Full framed 1x4 Photo Booth strip with warm paper border & stamped bottom chin
            val fullComposite = Bitmap.createBitmap(stripW, stripH, Bitmap.Config.ARGB_8888)
            val fullCanvas = Canvas(fullComposite)
            drawPaperBase(fullCanvas, stripW, stripH)

            normalizedFrames.forEachIndexed { idx, frame ->
                val top = margin + idx * (frameH + gap)
                val destRect = Rect(margin, top, margin + frameW, top + frameH)
                drawPhotoInWindow(fullCanvas, frame, destRect)
            }

            if (filmPackName.isNotBlank()) {
                drawChinStamp(
                    canvas = fullCanvas,
                    frameWidth = stripW,
                    frameHeight = stripH,
                    photoBottomY = margin + innerTotalH,
                    sideMargin = margin,
                    aspectFormat = AspectFormat.PHOTO_BOOTH_STRIP,
                    filmPackName = filmPackName,
                    createdAt = createdAt
                )
            }

            drawOuterPaperBorder(fullCanvas, stripW, stripH)

            PhotoBoothResult(
                innerStripBitmap = innerStrip,
                fullCompositeBitmap = fullComposite
            )
        }

    private const val CREDIT_WATERMARK = "Clicked using RetCam, made by @nobrocoding"

    /**
     * Burns the film stock name, capture date, and understated bottom-right credit line
     * neatly onto the Polaroid bottom chin with automatic sizing so labels never clip or overlap.
     */
    private fun drawChinStamp(
        canvas: Canvas,
        frameWidth: Int,
        frameHeight: Int,
        photoBottomY: Int,
        sideMargin: Int,
        aspectFormat: AspectFormat,
        filmPackName: String,
        createdAt: Long
    ) {
        val chinTop = photoBottomY.toFloat()
        val chinHeight = (frameHeight - photoBottomY).toFloat().coerceAtLeast(64f)

        val stockLabel = filmPackName.trim().uppercase(Locale.US)
        val dateLabel = SimpleDateFormat("MMM dd · yyyy", Locale.US)
            .format(Date(createdAt))
            .uppercase(Locale.US)

        val monoBold = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        val monoRegular = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)

        // Understated dark-translucent (#1E1E20 @ ~50% alpha) credit line paint
        val creditMaxWidth = (frameWidth - sideMargin * 2 - 12).toFloat().coerceAtLeast(100f)
        val creditPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(128, 0x1E, 0x1E, 0x20)
            typeface = monoRegular
            textAlign = Paint.Align.RIGHT
            letterSpacing = 0.02f
            textSize = if (aspectFormat == AspectFormat.PHOTO_BOOTH_STRIP) {
                14.5f
            } else {
                (frameWidth * 0.015f).coerceIn(14f, 19f)
            }
        }
        while (creditPaint.measureText(CREDIT_WATERMARK) > creditMaxWidth && creditPaint.textSize > 10f) {
            creditPaint.textSize -= 0.5f
        }

        if (aspectFormat == AspectFormat.PHOTO_BOOTH_STRIP) {
            // Centered two-line imprint inside the generous 368px bottom chin + bottom-right credit
            val maxTextWidth = (frameWidth - sideMargin * 2 - 16).toFloat()
            val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#57524A")
                typeface = monoBold
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.08f
                textSize = 30f
            }
            while (namePaint.measureText(stockLabel) > maxTextWidth && namePaint.textSize > 16f) {
                namePaint.textSize -= 1f
            }
            val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#857F75")
                typeface = monoRegular
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.09f
                textSize = 24f
            }
            val centerX = frameWidth / 2f
            val stampCenterY = chinTop + chinHeight * 0.43f
            canvas.drawText(stockLabel, centerX, stampCenterY - 10f, namePaint)
            canvas.drawText(dateLabel, centerX, stampCenterY + 34f, datePaint)

            val creditBaselineY = frameHeight - 28f
            canvas.drawText(CREDIT_WATERMARK, frameWidth - sideMargin - 4f, creditBaselineY, creditPaint)
            return
        }

        // Standard / Mini / Wide horizontal layout: film stock on left, capture date on right, credit bottom-right
        val padX = sideMargin + 8f
        val availableWidth = (frameWidth - padX * 2f).coerceAtLeast(100f)
        val baseSize = (frameWidth * 0.026f).coerceIn(22f, 34f)

        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#857F75")
            typeface = monoRegular
            textAlign = Paint.Align.RIGHT
            letterSpacing = 0.06f
            textSize = baseSize * 0.88f
        }
        val dateWidth = datePaint.measureText(dateLabel)
        val gapBetween = 28f
        val maxNameWidth = (availableWidth - dateWidth - gapBetween).coerceAtLeast(120f)

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#57524A")
            typeface = monoBold
            textAlign = Paint.Align.LEFT
            letterSpacing = 0.07f
            textSize = baseSize
        }
        while (namePaint.measureText(stockLabel) > maxNameWidth && namePaint.textSize > 16f) {
            namePaint.textSize -= 1f
        }

        val fm = namePaint.fontMetrics
        val stampCenterY = chinTop + chinHeight * 0.40f
        val baselineY = stampCenterY - (fm.ascent + fm.descent) / 2f

        canvas.drawText(stockLabel, padX, baselineY, namePaint)
        canvas.drawText(dateLabel, frameWidth - padX, baselineY, datePaint)

        val creditBaselineY = frameHeight - (chinHeight * 0.13f).coerceIn(22f, 34f)
        canvas.drawText(CREDIT_WATERMARK, frameWidth - padX, creditBaselineY, creditPaint)
    }

    private fun drawPaperBase(canvas: Canvas, width: Int, height: Int) {
        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f,
                width.toFloat(), height.toFloat(),
                Color.parseColor("#F4F1EA"),
                Color.parseColor("#ECE8DF"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paperPaint)
    }

    private fun drawPhotoInWindow(canvas: Canvas, photo: Bitmap, photoRect: Rect) {
        val bezelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D8D3C7")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRect(
            RectF(
                photoRect.left - 1.5f,
                photoRect.top - 1.5f,
                photoRect.right + 1.5f,
                photoRect.bottom + 1.5f
            ),
            bezelPaint
        )

        val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(photo, null, photoRect, imagePaint)

        val topPocketShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, photoRect.top.toFloat(),
                0f, photoRect.top + 14f,
                Color.argb(42, 0, 0, 0),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(
            photoRect.left.toFloat(),
            photoRect.top.toFloat(),
            photoRect.right.toFloat(),
            photoRect.top + 14f,
            topPocketShadow
        )
    }

    private fun drawOuterPaperBorder(canvas: Canvas, width: Int, height: Int) {
        val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E0DBD0")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRect(1f, 1f, width - 1f, height - 1f, edgePaint)
    }
}
