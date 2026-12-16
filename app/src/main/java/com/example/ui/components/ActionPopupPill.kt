package com.example.ui.components

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PrintMediaExporter
import com.example.ui.theme.LocalRetCamPalette
import com.example.ui.theme.ShutterRed
import kotlinx.coroutines.delay

/**
 * Lightweight, non-blocking floating action pop-up pill state.
 */
sealed interface ActionPopupState {
    val id: Long

    /** Tappable pill that opens the newly saved MediaStore photo directly in the system Gallery app. */
    data class OpenInGallery(
        val mediaUri: Uri,
        override val id: Long = System.nanoTime()
    ) : ActionPopupState

    /** Brief lightweight toast-style floating pill for routine feedback (no modal OK button). */
    data class Message(
        val text: String,
        val isError: Boolean = false,
        override val id: Long = System.nanoTime()
    ) : ActionPopupState
}

/**
 * Sleek auto-dismissing Liquid Glass floating pill displayed at the bottom of camera/gallery screens.
 * - For [ActionPopupState.OpenInGallery], tapping opens the saved photo via Intent.ACTION_VIEW.
 * - For [ActionPopupState.Message], tapping dismisses it early.
 */
@Composable
fun FloatingActionPopupPill(
    popup: ActionPopupState?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalRetCamPalette.current
    val neutralTint = if (palette.isDark) {
        Color(0xFF282A30).copy(alpha = 0.86f)
    } else {
        Color(0xFFFDFCFA).copy(alpha = 0.90f)
    }

    LaunchedEffect(popup?.id) {
        if (popup != null) {
            val timeoutMs = when (popup) {
                is ActionPopupState.OpenInGallery -> 4_200L
                is ActionPopupState.Message -> if (popup.isError) 3_600L else 2_400L
            }
            delay(timeoutMs)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = popup != null,
        enter = slideInVertically(
            initialOffsetY = { it / 2 },
            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
        ) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
        modifier = modifier
    ) {
        when (val active = popup) {
            is ActionPopupState.OpenInGallery -> {
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (isPressed) 0.94f else 1f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
                    label = "open_gallery_pill_scale"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .retCamLiquidGlass(
                            shape = CircleShape,
                            tint = neutralTint,
                            isDark = palette.isDark,
                            accentRimColor = palette.accentAmber,
                            shadowRadius = if (isPressed) 4.dp else 10.dp,
                            shadowAlpha = if (palette.isDark) 0.38f else 0.16f
                        )
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Button
                        ) {
                            PrintMediaExporter.openInSystemGallery(context, active.mediaUri)
                            onDismiss()
                        }
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                        .testTag("open_in_gallery_pill")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = palette.accentAmber,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = stringResource(R.string.open_in_gallery),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.settingsInk,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = stringResource(R.string.open_in_gallery),
                            tint = palette.accentAmber.copy(alpha = 0.92f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            is ActionPopupState.Message -> {
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (isPressed) 0.95f else 1f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
                    label = "action_message_pill_scale"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .retCamLiquidGlass(
                            shape = CircleShape,
                            tint = neutralTint,
                            isDark = palette.isDark,
                            accentRimColor = if (active.isError) ShutterRed else null,
                            shadowRadius = if (isPressed) 4.dp else 9.dp,
                            shadowAlpha = if (palette.isDark) 0.36f else 0.14f
                        )
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Button,
                            onClick = onDismiss
                        )
                        .padding(horizontal = 18.dp, vertical = 11.dp)
                        .testTag("action_message_pill")
                ) {
                    Text(
                        text = active.text,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = palette.settingsInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            null -> Unit
        }
    }
}
