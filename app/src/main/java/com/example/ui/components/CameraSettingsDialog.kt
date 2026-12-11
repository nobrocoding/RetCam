package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.FilmPack
import com.example.data.model.ThemeMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRetCamPalette
import java.util.Locale

private const val RETCAM_GITHUB_URL = "https://github.com/nobrocoding/RetCam"

/**
 * Tactile Settings bottom sheet adapting cleanly to Light and Dark themes:
 * - Theme Mode selector (System / Dark / Light)
 * - Action Pop-ups ("Open in Gallery" & floating action pills) toggle
 * - 10-Day Recycle Bin toggle (immediate delete when OFF)
 * - Mechanical Sounds toggle
 * - Customize Film Scroller checklist for all film packs
 * - About section with affiliation disclaimer, clickable GitHub Repository link, and creator tag
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraSettingsDialog(
    themeMode: ThemeMode,
    isSoundMuted: Boolean,
    actionPopupsEnabled: Boolean,
    recycleBinEnabled: Boolean,
    allFilmPacks: List<FilmPack>,
    hiddenFilmPackIds: Set<String>,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleMute: (Boolean) -> Unit,
    onToggleActionPopups: (Boolean) -> Unit,
    onToggleRecycleBin: (Boolean) -> Unit,
    onToggleFilmPackVisibility: (String, Boolean) -> Unit,
    onShowAllFilmPacks: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current
    val soundsEnabled = !isSoundMuted
    val visibleCount = allFilmPacks.count { it.id !in hiddenFilmPackIds }
    var isFilmSelectorExpanded by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.background,
        contentColor = colorScheme.onBackground,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colorScheme.outline)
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
                    color = colorScheme.onBackground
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
                        color = palette.accentAmber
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
                    .weight(1f, fill = false)
            ) {
                // 0. Theme Mode (System / Dark / Light)
                item(key = "setting_theme_mode") {
                    ThemeModeSelectorCard(
                        selectedMode = themeMode,
                        onSelectMode = onSelectThemeMode
                    )
                }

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

                // 4. Collapsible Customize Film Scroller Card
                item(key = "setting_film_scroller") {
                    CollapsibleFilmScrollerCard(
                        expanded = isFilmSelectorExpanded,
                        allFilmPacks = allFilmPacks,
                        hiddenFilmPackIds = hiddenFilmPackIds,
                        visibleCount = visibleCount,
                        onToggleExpand = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isFilmSelectorExpanded = !isFilmSelectorExpanded
                        },
                        onToggleFilmPackVisibility = onToggleFilmPackVisibility,
                        onShowAllFilmPacks = onShowAllFilmPacks
                    )
                }

                // 5. About section: GitHub Repository link, disclaimer, and creator tag
                item(key = "setting_about_section") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = palette.accentAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.settings_about_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 19.sp,
                                color = colorScheme.onBackground
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, colorScheme.outline, RoundedCornerShape(14.dp))
                                .testTag("settings_about_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Clickable GitHub Repository link row
                                Surface(
                                    onClick = {
                                        runCatching {
                                            val intent = Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse(RETCAM_GITHUB_URL)
                                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            context.startActivity(intent)
                                        }
                                    },
                                    shape = RoundedCornerShape(11.dp),
                                    color = colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, colorScheme.outline, RoundedCornerShape(11.dp))
                                        .testTag("settings_github_repo_link")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Code,
                                                contentDescription = null,
                                                tint = palette.accentAmber,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                Text(
                                                    text = stringResource(R.string.settings_github_repo),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    lineHeight = 18.sp,
                                                    color = colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "github.com/nobrocoding/RetCam",
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontSize = 10.sp,
                                                    lineHeight = 13.sp,
                                                    color = colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = stringResource(R.string.settings_github_repo),
                                            tint = colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = stringResource(R.string.settings_about_disclaimer),
                                    style = MaterialTheme.typography.bodySmall,
                                    lineHeight = 18.sp,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // 6. Centered App Logo + Credit Footer
                item(key = "setting_brand_footer") {
                    SettingsBrandFooter()
                }
            }
        }
    }
}

@Composable
private fun SettingsBrandFooter() {
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp, bottom = 8.dp)
            .testTag("settings_brand_footer"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // App Logo + "Built with ❤️ in India"
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .border(
                        width = 0.75.dp,
                        color = colorScheme.outline.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(6.dp)
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_retcam_app_icon),
                    contentDescription = stringResource(R.string.settings_footer_logo_desc),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_footer_built_with),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 20.sp,
                    color = colorScheme.onBackground,
                    maxLines = 1,
                    softWrap = false
                )
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = Color(0xFFF43F5E),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.settings_footer_in_india),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 20.sp,
                    color = colorScheme.onBackground,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.settings_footer_open_source),
            style = MaterialTheme.typography.bodySmall,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = stringResource(R.string.settings_made_by_tag),
            style = MaterialTheme.typography.bodySmall,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("settings_made_by_tag")
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Clean monospace version badge pill
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = colorScheme.surface,
            modifier = Modifier
                .border(1.dp, colorScheme.outline, RoundedCornerShape(10.dp))
                .testTag("settings_version_badge")
        ) {
            Text(
                text = "v${BuildConfig.VERSION_NAME}-stable",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.4.sp,
                color = colorScheme.onSurface.copy(alpha = 0.88f),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun ThemeModeSelectorCard(
    selectedMode: ThemeMode,
    onSelectMode: (ThemeMode) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colorScheme.outline, RoundedCornerShape(14.dp))
            .testTag("theme_mode_selector_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = palette.accentAmber,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_theme_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 19.sp,
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.settings_theme_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        lineHeight = 17.sp,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 3-option segmented selector: System | Dark | Light
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(colorScheme.surfaceVariant)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ThemeOptionSegment(
                    label = stringResource(R.string.theme_mode_system),
                    icon = Icons.Rounded.BrightnessAuto,
                    selected = selectedMode == ThemeMode.SYSTEM,
                    onClick = { onSelectMode(ThemeMode.SYSTEM) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("theme_option_system")
                )
                ThemeOptionSegment(
                    label = stringResource(R.string.theme_mode_dark),
                    icon = Icons.Rounded.DarkMode,
                    selected = selectedMode == ThemeMode.DARK,
                    onClick = { onSelectMode(ThemeMode.DARK) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("theme_option_dark")
                )
                ThemeOptionSegment(
                    label = stringResource(R.string.theme_mode_light),
                    icon = Icons.Rounded.LightMode,
                    selected = selectedMode == ThemeMode.LIGHT,
                    onClick = { onSelectMode(ThemeMode.LIGHT) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("theme_option_light")
                )
            }
        }
    }
}

@Composable
private fun ThemeOptionSegment(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) colorScheme.surface else Color.Transparent)
            .then(
                if (selected) {
                    Modifier.border(1.dp, colorScheme.outline, RoundedCornerShape(8.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 9.dp, horizontal = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) palette.accentAmber else colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                lineHeight = 14.sp,
                color = if (selected) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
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
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colorScheme.outline, RoundedCornerShape(14.dp))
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
                    .background(colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) palette.accentAmber else colorScheme.onSurfaceVariant,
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
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    lineHeight = 17.sp,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colorScheme.onSecondary,
                    checkedTrackColor = palette.accentAmber,
                    uncheckedThumbColor = colorScheme.onSurfaceVariant,
                    uncheckedTrackColor = colorScheme.surfaceVariant,
                    uncheckedBorderColor = colorScheme.outline
                ),
                modifier = Modifier.testTag(switchTestTag)
            )
        }
    }
}

@Composable
private fun CollapsibleFilmScrollerCard(
    expanded: Boolean,
    allFilmPacks: List<FilmPack>,
    hiddenFilmPackIds: Set<String>,
    visibleCount: Int,
    onToggleExpand: () -> Unit,
    onToggleFilmPackVisibility: (String, Boolean) -> Unit,
    onShowAllFilmPacks: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "film_scroller_chevron_rotation"
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colorScheme.outline, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Tappable header row that expands/collapses the film checklist
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("settings_film_scroller_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ViewCarousel,
                        contentDescription = null,
                        tint = palette.accentAmber,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_customize_scroller),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 19.sp,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (expanded) {
                            if (visibleCount <= 1) {
                                stringResource(R.string.settings_min_one_film)
                            } else {
                                stringResource(R.string.settings_customize_scroller_subtitle)
                            }
                        } else {
                            stringResource(
                                R.string.settings_film_scroller_collapsed_hint,
                                visibleCount,
                                allFilmPacks.size
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        lineHeight = 17.sp,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Compact count pill + animated expand chevron
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colorScheme.surfaceVariant)
                            .border(1.dp, colorScheme.outline, CircleShape)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "$visibleCount/${allFilmPacks.size}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.accentAmber,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = stringResource(
                            if (expanded) R.string.settings_film_scroller_collapse_desc
                            else R.string.settings_film_scroller_expand_desc
                        ),
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(tween(durationMillis = 180)),
                exit = shrinkVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                ) + fadeOut(tween(durationMillis = 130))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    HorizontalDivider(
                        color = colorScheme.outlineVariant,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )

                    if (visibleCount < allFilmPacks.size) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = onShowAllFilmPacks,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.testTag("settings_show_all_films_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_show_all_films),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.accentAmber
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp)
                            .padding(top = if (visibleCount < allFilmPacks.size) 2.dp else 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        allFilmPacks.forEach { pack ->
                            val isVisible = pack.id !in hiddenFilmPackIds
                            val canToggleOff = visibleCount > 1 || !isVisible

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isVisible) colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                else colorScheme.surfaceVariant.copy(alpha = 0.28f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = 1.dp,
                                        color = if (isVisible) colorScheme.outline.copy(alpha = 0.85f)
                                        else colorScheme.outline.copy(alpha = 0.35f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = canToggleOff) {
                                        onToggleFilmPackVisibility(pack.id, !isVisible)
                                    }
                                    .testTag("film_scroller_item_${pack.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = pack.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            lineHeight = 18.sp,
                                            color = if (isVisible) colorScheme.onSurface
                                            else colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = pack.category.uppercase(Locale.US),
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 9.5.sp,
                                            lineHeight = 12.sp,
                                            letterSpacing = 0.5.sp,
                                            color = colorScheme.onSurfaceVariant.copy(
                                                alpha = if (isVisible) 0.9f else 0.55f
                                            ),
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
                                            checkedColor = palette.accentAmber,
                                            uncheckedColor = colorScheme.onSurfaceVariant,
                                            checkmarkColor = colorScheme.onSecondary,
                                            disabledCheckedColor = palette.accentAmber.copy(alpha = 0.45f)
                                        ),
                                        modifier = Modifier.testTag("film_scroller_checkbox_${pack.id}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
