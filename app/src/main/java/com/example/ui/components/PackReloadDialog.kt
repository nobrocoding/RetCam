package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraRoll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.local.CameraPrefs
import com.example.ui.theme.LocalRetCamPalette
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShutterCoral
import com.example.ui.theme.WarningLed

@Composable
fun PackReloadDialog(
    remainingShots: Int,
    maxShots: Int = CameraPrefs.MAX_SHOTS_PER_PACK,
    activePackName: String,
    onReloadConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val isEmpty = remainingShots == 0
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, colorScheme.outline, RoundedCornerShape(20.dp))
                .testTag("pack_reload_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colorScheme.surfaceVariant)
                            .border(1.dp, colorScheme.outline, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraRoll,
                            contentDescription = null,
                            tint = if (isEmpty) WarningLed else palette.accentAmber,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                if (isEmpty) R.string.pack_empty_title else R.string.pack_reload_title
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = "$activePackName · $remainingShots/$maxShots LEFT",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isEmpty) WarningLed else palette.accentAmber
                        )
                    }
                }

                // Visual exposure cartridge indicator strip (8 slots standard, 4 for Photo Booth)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(maxShots) { index ->
                        val isFilled = index < remainingShots
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isFilled) palette.accentAmber else colorScheme.outline
                                )
                        )
                    }
                }

                Text(
                    text = stringResource(
                        if (isEmpty) R.string.pack_empty_subtitle else R.string.pack_reload_subtitle
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("pack_reload_cancel_button")
                    ) {
                        Text(
                            text = stringResource(R.string.pack_reload_cancel),
                            style = MaterialTheme.typography.labelLarge,
                            color = colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.size(8.dp))

                    Button(
                        onClick = onReloadConfirm,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ShutterCoral,
                            contentColor = PureWhite
                        ),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("pack_reload_confirm_button")
                    ) {
                        Text(
                            text = stringResource(R.string.pack_reload_confirm),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}
