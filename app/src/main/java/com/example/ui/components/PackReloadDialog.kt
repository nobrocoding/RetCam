package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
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
    val palette = LocalRetCamPalette.current
    val dialogTint = if (palette.isDark) {
        Color(0xFF23252A).copy(alpha = 0.92f)
    } else {
        Color(0xFFFCFBF8).copy(alpha = 0.94f)
    }
    val neutralPillTint = if (palette.isDark) {
        Color(0xFF2E3037).copy(alpha = 0.84f)
    } else {
        Color(0xFFFDFCFA).copy(alpha = 0.88f)
    }

    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .retCamLiquidGlass(
                    shape = RoundedCornerShape(24.dp),
                    tint = dialogTint,
                    isDark = palette.isDark,
                    shadowRadius = 14.dp,
                    shadowAlpha = if (palette.isDark) 0.42f else 0.16f
                )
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
                            .size(46.dp)
                            .retCamLiquidGlass(
                                shape = RoundedCornerShape(14.dp),
                                tint = neutralPillTint,
                                isDark = palette.isDark,
                                accentRimColor = if (isEmpty) WarningLed else palette.accentAmber,
                                shadowRadius = 6.dp
                            ),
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
                            color = palette.settingsInk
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
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (palette.isDark) Color(0xFF16171B).copy(alpha = 0.78f)
                            else Color(0xFFE7E4DC).copy(alpha = 0.76f)
                        )
                        .border(
                            width = 1.dp,
                            color = palette.settingsBorder.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(12.dp)
                        )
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
                                    if (isFilled) palette.accentAmber else palette.settingsBorder
                                )
                        )
                    }
                }

                Text(
                    text = stringResource(
                        if (isEmpty) R.string.pack_empty_subtitle else R.string.pack_reload_subtitle
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.settingsMutedInk
                )

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val cancelInteraction = remember { MutableInteractionSource() }
                    val cancelPressed by cancelInteraction.collectIsPressedAsState()
                    val cancelScale by animateFloatAsState(
                        targetValue = if (cancelPressed) 0.94f else 1f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
                        label = "pack_reload_cancel_scale"
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .graphicsLayer {
                                scaleX = cancelScale
                                scaleY = cancelScale
                            }
                            .retCamLiquidGlass(
                                shape = CircleShape,
                                tint = neutralPillTint,
                                isDark = palette.isDark,
                                shadowRadius = if (cancelPressed) 2.dp else 6.dp
                            )
                            .clickable(
                                interactionSource = cancelInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = onDismiss
                            )
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                            .testTag("pack_reload_cancel_button")
                    ) {
                        Text(
                            text = stringResource(R.string.pack_reload_cancel),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.settingsInk
                        )
                    }

                    Spacer(modifier = Modifier.size(10.dp))

                    val confirmInteraction = remember { MutableInteractionSource() }
                    val confirmPressed by confirmInteraction.collectIsPressedAsState()
                    val confirmScale by animateFloatAsState(
                        targetValue = if (confirmPressed) 0.94f else 1f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
                        label = "pack_reload_confirm_scale"
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .graphicsLayer {
                                scaleX = confirmScale
                                scaleY = confirmScale
                            }
                            .retCamLiquidGlass(
                                shape = CircleShape,
                                tint = ShutterCoral.copy(alpha = 0.92f),
                                isDark = false,
                                accentRimColor = ShutterCoral,
                                shadowRadius = if (confirmPressed) 3.dp else 9.dp,
                                shadowAlpha = 0.28f
                            )
                            .clickable(
                                interactionSource = confirmInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = onReloadConfirm
                            )
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                            .testTag("pack_reload_confirm_button")
                    ) {
                        Text(
                            text = stringResource(R.string.pack_reload_confirm),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                    }
                }
            }
        }
    }
}
