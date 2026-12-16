package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.AspectFormat
import com.example.ui.theme.CameraBezel
import com.example.ui.theme.CameraBodyDark
import com.example.ui.theme.CameraDeckSurface
import com.example.ui.theme.EtchedLabel
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRetCamPalette
import com.example.ui.theme.MilkyDevelopBottom
import com.example.ui.theme.MilkyDevelopTop
import com.example.ui.theme.PaperMutedInk
import com.example.ui.theme.PolaroidPaper
import com.example.ui.theme.PolaroidPaperBottom
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShutterRed
import androidx.compose.foundation.clickable
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Classic 3.5" x 4.2" Polaroid ratio (~1 : 1.21). */
const val POLAROID_ASPECT_RATIO = 3.5f / 4.23f

/** Equal top, left, right border ratio (~5.6% of total frame width). */
const val POLAROID_MARGIN_RATIO = 0.056f

/**
 * Tactile instant-film Polaroid print card displaying the graded image, chemical milky-to-clear
 * developing transition ([developmentProgress] 0f..1f), and the film stock name + capture date
 * stamped cleanly on the bottom chin.
 */
@Composable
fun PolaroidPrintCard(
    imagePath: String,
    filmPackName: String,
    createdAt: Long,
    developmentProgress: Float,
    modifier: Modifier = Modifier,
    aspectFormat: AspectFormat = AspectFormat.SQUARE_1_1,
    pendingBitmap: Bitmap? = null
) {
    val clampedTarget = developmentProgress.coerceIn(0f, 1f)
    // Frame-level smoothing eliminates discrete timer/shake jumps during the 10-second chemical reveal
    val smoothProgress by animateFloatAsState(
        targetValue = clampedTarget,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "polaroid_dev_smooth"
    )
    // Organic S-curve mirrors real instant-film opacifier clearing (slow start -> rich mid-rise -> gentle finish)
    val easedReveal = smoothProgress * smoothProgress * (3f - 2f * smoothProgress)
    val context = LocalContext.current

    // Emulsion emerges gradually from muted, low-saturation haze to full graded instant film
    val emulsionColorFilter = remember(easedReveal) {
        if (easedReveal >= 0.992f) {
            null
        } else {
            val sat = (0.08f + easedReveal * 0.92f).coerceIn(0f, 1f)
            val matrix = ColorMatrix().apply { setToSaturation(sat) }
            ColorFilter.colorMatrix(matrix)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(aspectFormat.frameAspectRatio)
            .shadow(
                elevation = 18.dp,
                shape = RoundedCornerShape(4.dp),
                ambientColor = Color.Black.copy(alpha = 0.65f),
                spotColor = Color.Black.copy(alpha = 0.65f)
            )
            .clip(RoundedCornerShape(4.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(PolaroidPaper, PolaroidPaperBottom)
                )
            )
            .border(1.dp, Color(0xFFE0DBD0), RoundedCornerShape(4.dp))
            .testTag("polaroid_card")
    ) {
        val margin = maxWidth * aspectFormat.sideMarginRatio
        val isPhotoBooth = aspectFormat == AspectFormat.PHOTO_BOOTH_STRIP

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = margin,
                    end = margin,
                    top = margin,
                    bottom = if (isPhotoBooth) margin * 0.28f else margin * 0.42f
                )
        ) {
            // Instant Film Window matching the captured AspectFormat (1:1, 3:4, 4:3, or 1x4 strip)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspectFormat.photoAspectRatio)
                    .background(MilkyDevelopBottom)
                    .border(0.75.dp, Color(0xFFD2CCC0))
            ) {
                if (imagePath.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(File(imagePath))
                            .crossfade(420)
                            .build(),
                        contentDescription = "Instant print captured with $filmPackName",
                        contentScale = ContentScale.Crop,
                        colorFilter = emulsionColorFilter,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = (0.10f + easedReveal * 0.90f).coerceIn(0f, 1f)
                            }
                    )
                } else if (pendingBitmap != null && !pendingBitmap.isRecycled) {
                    Image(
                        bitmap = pendingBitmap.asImageBitmap(),
                        contentDescription = "Developing instant print",
                        contentScale = ContentScale.Crop,
                        colorFilter = emulsionColorFilter,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = (0.08f + easedReveal * 0.44f).coerceIn(0f, 0.52f)
                            }
                    )
                }

                // Milky instant-film opacifier veil that gradually clears along the chemical S-curve
                if (easedReveal < 0.996f) {
                    val inv = 1f - easedReveal
                    val milkyOpacity = inv * (0.78f + inv * 0.22f)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        MilkyDevelopTop.copy(alpha = (milkyOpacity * 0.97f).coerceIn(0f, 0.97f)),
                                        MilkyDevelopBottom.copy(alpha = (milkyOpacity * 0.91f).coerceIn(0f, 0.91f))
                                    )
                                )
                            )
                    )
                    // Subtle warm-white chemical wash that lifts smoothly in the final half of development
                    val bloomAlpha = (inv * inv * 0.38f).coerceIn(0f, 0.38f)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFF3F4F2).copy(alpha = bloomAlpha))
                    )
                }

                // Subtle recessed pocket top shadow
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.16f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }

            // Classic Polaroid bottom chin: film stock name + capture date cleanly separated from credit line
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(
                        top = if (isPhotoBooth) 4.dp else 7.dp,
                        start = 2.dp,
                        end = 2.dp
                    ),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                if (isPhotoBooth) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                    ) {
                        Text(
                            text = filmPackName.uppercase(Locale.US),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp,
                            lineHeight = 9.5.sp,
                            letterSpacing = 0.5.sp,
                            color = PaperMutedInk,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            softWrap = true,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatShortDate(createdAt),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 7.sp,
                            lineHeight = 8.5.sp,
                            color = PaperMutedInk.copy(alpha = 0.80f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = filmPackName.uppercase(Locale.US),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            lineHeight = 13.sp,
                            letterSpacing = 0.9.sp,
                            color = PaperMutedInk,
                            maxLines = 2,
                            softWrap = true,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatShortDate(createdAt),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.sp,
                            lineHeight = 12.sp,
                            color = PaperMutedInk.copy(alpha = 0.78f),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // Understated dark-translucent credit line in bottom-right corner
                Text(
                    text = stringResource(R.string.polaroid_credit_line),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = if (isPhotoBooth) 5.2.sp else 7.sp,
                    lineHeight = if (isPhotoBooth) 6.5.sp else 9.sp,
                    letterSpacing = 0.15.sp,
                    color = CameraBodyDark.copy(alpha = 0.50f),
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("polaroid_credit_line")
                )
            }
        }
    }
}

/**
 * Row of 3 circular Liquid Glass action buttons below a developed/viewed print:
 * Delete (red), Share, Save.
 */
@Composable
fun PrintActionButtonsRow(
    onDelete: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetCamPalette.current
    val neutralTint = if (palette.isDark) {
        Color(0xFF282A30).copy(alpha = 0.78f)
    } else {
        Color(0xFFFDFCFA).copy(alpha = 0.80f)
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularPrintActionButton(
            icon = Icons.Rounded.DeleteOutline,
            label = stringResource(R.string.action_delete),
            glassTint = ShutterRed.copy(alpha = 0.88f),
            iconTint = PureWhite,
            accentRimColor = ShutterRed,
            isDestructive = true,
            onClick = onDelete,
            testTag = "action_delete_button"
        )
        CircularPrintActionButton(
            icon = Icons.Rounded.Share,
            label = stringResource(R.string.action_share),
            glassTint = neutralTint,
            iconTint = palette.settingsInk,
            accentRimColor = null,
            isDestructive = false,
            onClick = onShare,
            testTag = "action_share_button"
        )
        CircularPrintActionButton(
            icon = Icons.Rounded.Download,
            label = stringResource(R.string.action_save),
            glassTint = neutralTint,
            iconTint = palette.settingsInk,
            accentRimColor = null,
            isDestructive = false,
            onClick = onSave,
            testTag = "action_save_button"
        )
    }
}

@Composable
private fun CircularPrintActionButton(
    icon: ImageVector,
    label: String,
    glassTint: Color,
    iconTint: Color,
    accentRimColor: Color?,
    isDestructive: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalRetCamPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.91f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "print_action_scale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(54.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .retCamLiquidGlass(
                    shape = CircleShape,
                    tint = glassTint,
                    isDark = if (isDestructive) false else palette.isDark,
                    accentRimColor = accentRimColor,
                    blurRadius = 12.dp,
                    refractionHeight = 8.dp,
                    refractionAmount = 14.dp,
                    shadowRadius = if (isPressed) 3.dp else 9.dp,
                    shadowAlpha = when {
                        isDestructive -> 0.28f
                        palette.isDark -> 0.34f
                        else -> 0.12f
                    },
                    highlightAlpha = when {
                        isDestructive -> 0.65f
                        palette.isDark -> 0.44f
                        else -> 0.78f
                    }
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                )
                .testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Medium,
            color = palette.settingsMutedInk,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatShortDate(timestamp: Long): String {
    val sdf = SimpleDateFormat("MMM dd · yyyy", Locale.US)
    return sdf.format(Date(timestamp)).uppercase(Locale.US)
}
