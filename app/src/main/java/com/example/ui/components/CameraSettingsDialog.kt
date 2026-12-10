package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.FilmPack
import com.example.ui.theme.CameraBezel
import com.example.ui.theme.CameraBodyDark
import com.example.ui.theme.CameraDeckSurface
import com.example.ui.theme.EtchedLabel
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LedAmber
import com.example.ui.theme.PolaroidPaper
import java.util.Locale

/**
 * Analog-styled Settings bottom sheet housing:
 * - Mechanical Sounds toggle
 * - Action Pop-ups ("Open in Gallery" & floating action pills) toggle
 * - 10-Day Recycle Bin toggle (immediate delete when OFF)
 * - Customize Film Scroller checklist for all film packs
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraSettingsDialog(
    isSoundMuted: Boolean,
    actionPopupsEnabled: Boolean,
    recycleBinEnabled: Boolean,
    allFilmPacks: List<FilmPack>,
    hiddenFilmPackIds: Set<String>,
    onToggleMute: (Boolean) -> Unit,
    onToggleActionPopups: (Boolean) -> Unit,
    onToggleRecycleBin: (Boolean) -> Unit,
    onToggleFilmPackVisibility: (String, Boolean) -> Unit,
    onShowAllFilmPacks: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val soundsEnabled = !isSoundMuted
    val visibleCount = allFilmPacks.count { it.id !in hiddenFilmPackIds }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CameraBodyDark,
        contentColor = PolaroidPaper,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(CameraBezel)
            )
        },
        modifier = Modifier.testTag("camera_settings_dialog")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            // Sheet Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineSmall,
                    lineHeight = 28.sp,
                    color = PolaroidPaper
                )
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("settings_done_button")
                ) {
                    Text(
                        text = stringResource(R.string.keep_in_gallery),
                        style = MaterialTheme.typography.labelLarge,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LedAmber
                    )
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(
                    start = 22.dp,
                    end = 22.dp,
                    bottom = 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 580.dp)
            ) {
                // 1. Action Pop-ups Toggle
                item(key = "setting_action_popups") {
                    SettingsToggleCard(
                        icon = if (actionPopupsEnabled) {
                            Icons.Rounded.NotificationsActive
                        } else {
                            Icons.Rounded.NotificationsOff
                        },
                        title = stringResource(R.string.settings_action_popups),
                        subtitle = stringResource(
                            if (actionPopupsEnabled) R.string.settings_action_popups_on
                            else R.string.settings_action_popups_off
                        ),
                        checked = actionPopupsEnabled,
                        onCheckedChange = onToggleActionPopups,
                        switchTestTag = "action_popups_switch"
                    )
                }

                // 2. 10-Day Recycle Bin Toggle
                item(key = "setting_recycle_bin") {
                    SettingsToggleCard(
                        icon = Icons.Rounded.DeleteOutline,
                        title = stringResource(R.string.settings_recycle_bin),
                        subtitle = stringResource(
                            if (recycleBinEnabled) R.string.settings_recycle_bin_on
                            else R.string.settings_recycle_bin_off
                        ),
                        checked = recycleBinEnabled,
                        onCheckedChange = onToggleRecycleBin,
                        switchTestTag = "recycle_bin_switch"
                    )
                }

                // 3. Mechanical Sounds Toggle
                item(key = "setting_mechanical_sounds") {
                    SettingsToggleCard(
                        icon = if (soundsEnabled) {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        },
                        title = stringResource(R.string.settings_mechanical_sounds),
                        subtitle = stringResource(
                            if (soundsEnabled) R.string.settings_sounds_on_subtitle
                            else R.string.settings_sounds_muted_subtitle
                        ),
                        checked = soundsEnabled,
                        onCheckedChange = { enabled -> onToggleMute(!enabled) },
                        switchTestTag = "sound_mute_switch"
                    )
                }

                // 4. Customize Film Scroller Header
                item(key = "setting_scroller_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ViewCarousel,
                                    contentDescription = null,
                                    tint = LedAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.settings_customize_scroller),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PolaroidPaper
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "$visibleCount/${allFilmPacks.size}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LedAmber
                                )
                                if (visibleCount < allFilmPacks.size) {
                                    TextButton(
                                        onClick = onShowAllFilmPacks,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.testTag("settings_show_all_films_button")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.settings_show_all_films),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = LedAmber
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = if (visibleCount <= 1) {
                                stringResource(R.string.settings_min_one_film)
                            } else {
                                stringResource(R.string.settings_customize_scroller_subtitle)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = EtchedLabel
                        )
                    }
                }

                // Checklist of all film packs
                items(
                    items = allFilmPacks,
                    key = { pack -> "film_check_${pack.id}" }
                ) { pack ->
                    val isVisible = pack.id !in hiddenFilmPackIds
                    val canToggleOff = visibleCount > 1 || !isVisible

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CameraDeckSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = if (isVisible) CameraBezel else CameraBezel.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = canToggleOff) {
                                onToggleFilmPackVisibility(pack.id, !isVisible)
                            }
                            .testTag("film_scroller_item_${pack.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = pack.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    lineHeight = 19.sp,
                                    color = if (isVisible) PolaroidPaper else EtchedLabel,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = pack.category.uppercase(Locale.US),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 9.5.sp,
                                    lineHeight = 12.sp,
                                    letterSpacing = 0.5.sp,
                                    color = EtchedLabel.copy(alpha = if (isVisible) 0.9f else 0.55f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Checkbox(
                                checked = isVisible,
                                enabled = canToggleOff,
                                onCheckedChange = { checked ->
                                    if (checked || canToggleOff) {
                                        onToggleFilmPackVisibility(pack.id, checked)
                                    }
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = LedAmber,
                                    uncheckedColor = EtchedLabel,
                                    checkmarkColor = CameraBodyDark,
                                    disabledCheckedColor = LedAmber.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier.testTag("film_scroller_checkbox_${pack.id}")
                            )
                        }
                    }
                }

                // 5. About & Affiliation Disclaimer
                item(key = "setting_about_section") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = LedAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.settings_about_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 19.sp,
                                color = PolaroidPaper
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = CameraDeckSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, CameraBezel, RoundedCornerShape(14.dp))
                                .testTag("settings_about_card")
                        ) {
                            Text(
                                text = stringResource(R.string.settings_about_disclaimer),
                                style = MaterialTheme.typography.bodySmall,
                                lineHeight = 18.sp,
                                color = EtchedLabel,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CameraDeckSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CameraBezel, RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(CameraBodyDark),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) LedAmber else EtchedLabel,
                    modifier = Modifier.size(19.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 19.sp,
                    color = PolaroidPaper,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    lineHeight = 17.sp,
                    color = EtchedLabel,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = CameraBodyDark,
                    checkedTrackColor = LedAmber,
                    uncheckedThumbColor = EtchedLabel,
                    uncheckedTrackColor = CameraBodyDark,
                    uncheckedBorderColor = CameraBezel
                ),
                modifier = Modifier.testTag(switchTestTag)
            )
        }
    }
}
