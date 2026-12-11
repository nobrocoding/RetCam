package com.example.ui.components

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PrintMediaExporter
import com.example.ui.theme.LocalRetCamPalette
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
 * Sleek auto-dismissing floating pill displayed at the bottom of camera/gallery screens.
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
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current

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
        enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
        modifier = modifier
    ) {
        when (val active = popup) {
            is ActionPopupState.OpenInGallery -> {
                Surface(
                    onClick = {
                        PrintMediaExporter.openInSystemGallery(context, active.mediaUri)
                        onDismiss()
                    },
                    shape = CircleShape,
                    color = colorScheme.surface,
                    border = BorderStroke(1.dp, palette.accentAmber.copy(alpha = 0.6f)),
                    shadowElevation = 10.dp,
                    modifier = Modifier.testTag("open_in_gallery_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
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
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = stringResource(R.string.open_in_gallery),
                            tint = palette.accentAmber.copy(alpha = 0.9f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            is ActionPopupState.Message -> {
                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = colorScheme.surface,
                    border = BorderStroke(1.dp, colorScheme.outline),
                    shadowElevation = 8.dp,
                    modifier = Modifier.testTag("action_message_pill")
                ) {
                    Text(
                        text = active.text,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }

            null -> Unit
        }
    }
}
