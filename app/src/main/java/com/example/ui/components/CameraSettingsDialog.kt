package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Theaters
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SettingsStripeOrange
import com.example.ui.theme.SettingsStripeRed
import com.example.ui.theme.SettingsStripeTeal
import com.example.ui.theme.SettingsStripeYellow
import com.example.ui.theme.ShutterRed
import java.util.Locale

private const val RETCAM_GITHUB_URL = "https://github.com/nobrocoding/RetCam"
private const val RETCAM_RELEASES_URL = "https://github.com/nobrocoding/RetCam/releases"
private const val RETCAM_ISSUES_URL = "https://github.com/nobrocoding/RetCam/issues"
private const val RETCAM_MIT_LICENSE_URL = "https://github.com/nobrocoding/RetCam/blob/main/LICENSE-MIT"
private const val RETCAM_APACHE_LICENSE_URL = "https://github.com/nobrocoding/RetCam/blob/main/LICENSE-APACHE"

/**
 * Full-screen tactile RetCam Settings screen adapting seamlessly to Light, Dark, and System themes:
 * - Top 4-color warm retro rainbow stripe, back arrow, and centered geometric SETTINGS wordmark
 * - APPEARANCE: 3-option segmented pill selector (System | Dark | Light)
 * - CAMERA & FEEDBACK: Mechanical Sounds, Action Pop-ups (Open in Gallery), 10-Day Recycle Bin
 * - FILM PACKS: Expandable "Customize Film Scroller" checklist
 * - ABOUT: GitHub Repository, Releases, Issues, MIT & Apache 2.0 License links, creator badge & disclaimer
 */
@Composable
fun CameraSettingsDialog(
    themeMode: ThemeMode,
    isSoundMuted: Boolean,
    actionPopupsEnabled: Boolean,
    recycleBinEnabled: Boolean,
    recycleBinRetentionDays: Int,
    allFilmPacks: List<FilmPack>,
    hiddenFilmPackIds: Set<String>,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleMute: (Boolean) -> Unit,
    onToggleActionPopups: (Boolean) -> Unit,
    onToggleRecycleBin: (Boolean) -> Unit,
    onSelectRecycleBinRetentionDays: (Int) -> Unit,
    onToggleFilmPackVisibility: (String, Boolean) -> Unit,
    onShowAllFilmPacks: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val palette = LocalRetCamPalette.current
    val soundsEnabled = !isSoundMuted
    val visibleCount = allFilmPacks.count { it.id !in hiddenFilmPackIds }
    var isFilmSelectorExpanded by remember { mutableStateOf(false) }

    BackHandler(onBack = onDismiss)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.settingsBackground)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .testTag("camera_settings_dialog")
    ) {
        // 1. Top 4-color rainbow stripe spanning the status bar safe area
        SettingsRainbowStripe()

        // 2. Crisp top header bar with back arrow and centered geometric SETTINGS wordmark
        SettingsHeaderBar(onBack = onDismiss)

        // 3. Scrollable settings content constrained for tablets/foldables
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 20.dp,
                    bottom = 28.dp
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .navigationBarsPadding()
            ) {
                // APPEARANCE
                item(key = "section_appearance") {
                    SettingsSectionHeader(title = stringResource(R.string.settings_section_appearance))
                    Spacer(modifier = Modifier.height(8.dp))
                    AppearanceSegmentedCard(
                        selectedMode = themeMode,
                        onSelectMode = onSelectThemeMode
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                }

                // CAMERA & FEEDBACK
                item(key = "section_camera_feedback") {
                    SettingsSectionHeader(title = stringResource(R.string.settings_section_camera_feedback))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsElevatedCard {
                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_mechanical_sounds),
                            checked = soundsEnabled,
                            onCheckedChange = { enabled -> onToggleMute(!enabled) },
                            switchTestTag = "sound_mute_switch"
                        )
                        HorizontalDivider(color = palette.settingsDivider, thickness = 1.dp)
                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_action_popups),
                            checked = actionPopupsEnabled,
                            onCheckedChange = onToggleActionPopups,
                            switchTestTag = "action_popups_switch"
                        )
                        HorizontalDivider(color = palette.settingsDivider, thickness = 1.dp)
                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_recycle_bin_dynamic, recycleBinRetentionDays),
                            checked = recycleBinEnabled,
                            onCheckedChange = onToggleRecycleBin,
                            switchTestTag = "recycle_bin_switch"
                        )
                        androidx.compose.animation.AnimatedVisibility(
                            visible = recycleBinEnabled,
                            enter = fadeIn(tween(150)) + expandVertically(tween(180)),
                            exit = fadeOut(tween(120)) + shrinkVertically(tween(160))
                        ) {
                            RecycleBinRetentionSelectorRow(
                                selectedDays = recycleBinRetentionDays,
                                onSelectDays = onSelectRecycleBinRetentionDays
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(22.dp))
                }

                // FILM PACKS
                item(key = "section_film_packs") {
                    SettingsSectionHeader(title = stringResource(R.string.settings_section_film_packs))
                    Spacer(modifier = Modifier.height(8.dp))
                    FilmScrollerSettingsCard(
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
                    Spacer(modifier = Modifier.height(22.dp))
                }

                // ABOUT
                item(key = "section_about") {
                    SettingsSectionHeader(title = stringResource(R.string.settings_section_about))
                    Spacer(modifier = Modifier.height(8.dp))
                    AboutSettingsCard(
                        onOpenUrl = { url -> openExternalUrl(context, url) }
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                }

                // Bottom Disclaimer
                item(key = "section_disclaimer") {
                    Text(
                        text = stringResource(R.string.settings_about_disclaimer),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp,
                        color = palette.settingsMutedInk,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("settings_disclaimer_text")
                    )
                }

                // Centered App Logo + Credit Footer (Built with ❤️ in India / Fully Open Source / Made by @nobrocoding / v1.0-stable)
                item(key = "section_brand_footer") {
                    SettingsBrandFooter(
                        onOpenGitHub = { openExternalUrl(context, RETCAM_GITHUB_URL) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsRainbowStripe() {
    val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val totalHeight = maxOf(statusTopDp, 16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(totalHeight)
            .testTag("settings_rainbow_stripe")
    ) {
        listOf(
            SettingsStripeRed,
            SettingsStripeOrange,
            SettingsStripeYellow,
            SettingsStripeTeal
        ).forEach { stripeColor ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(stripeColor)
            )
        }
    }
}

@Composable
private fun SettingsHeaderBar(onBack: () -> Unit) {
    val palette = LocalRetCamPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.settingsHeader)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("settings_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back_button_desc),
                    tint = palette.settingsInk,
                    modifier = Modifier.size(24.dp)
                )
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_settings_wordmark),
                    contentDescription = stringResource(R.string.settings_title),
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(palette.settingsInk),
                    modifier = Modifier
                        .widthIn(max = 190.dp)
                        .height(23.dp)
                        .testTag("settings_header_wordmark")
                )
            }

            // Equal-width right spacer keeps SETTINGS centered
            Spacer(modifier = Modifier.size(48.dp))
        }
        HorizontalDivider(color = palette.settingsDivider, thickness = 1.dp)
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    val palette = LocalRetCamPalette.current
    Text(
        text = title,
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.1.sp,
        lineHeight = 18.sp,
        color = palette.settingsMutedInk,
        modifier = Modifier.padding(start = 2.dp)
    )
}

@Composable
private fun SettingsElevatedCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalRetCamPalette.current
    val shape = RoundedCornerShape(16.dp)
    Surface(
        shape = shape,
        color = palette.settingsCard,
        shadowElevation = if (palette.isDark) 2.dp else 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, palette.settingsBorder, shape)
            .clip(shape)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun AppearanceSegmentedCard(
    selectedMode: ThemeMode,
    onSelectMode: (ThemeMode) -> Unit
) {
    val palette = LocalRetCamPalette.current

    SettingsElevatedCard(modifier = Modifier.testTag("theme_mode_selector_card")) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(palette.settingsWell)
                    .border(1.dp, palette.settingsBorder, CircleShape)
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppearanceSegmentPill(
                    label = stringResource(R.string.theme_mode_system),
                    selected = selectedMode == ThemeMode.SYSTEM,
                    onClick = { onSelectMode(ThemeMode.SYSTEM) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("theme_option_system")
                )
                AppearanceSegmentPill(
                    label = stringResource(R.string.theme_mode_dark),
                    selected = selectedMode == ThemeMode.DARK,
                    onClick = { onSelectMode(ThemeMode.DARK) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("theme_option_dark")
                )
                AppearanceSegmentPill(
                    label = stringResource(R.string.theme_mode_light),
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
private fun AppearanceSegmentPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetCamPalette.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) palette.settingsAccent else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "theme_pill_bg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) PureWhite else palette.settingsInk,
        animationSpec = tween(durationMillis = 180),
        label = "theme_pill_text"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 42.dp)
            .then(
                if (selected) {
                    Modifier.shadow(
                        elevation = 3.dp,
                        shape = CircleShape,
                        ambientColor = palette.settingsAccent.copy(alpha = 0.4f),
                        spotColor = palette.settingsAccent.copy(alpha = 0.4f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(CircleShape)
            .background(bgColor)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 14.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            lineHeight = 18.sp,
            color = textColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RecycleBinRetentionSelectorRow(
    selectedDays: Int,
    onSelectDays: (Int) -> Unit
) {
    val palette = LocalRetCamPalette.current
    val options = listOf(
        10 to stringResource(R.string.settings_retention_10_days),
        30 to stringResource(R.string.settings_retention_30_days),
        90 to stringResource(R.string.settings_retention_90_days)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
            .testTag("recycle_bin_retention_selector"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_recycle_bin_retention_label),
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            color = palette.settingsMutedInk
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(palette.settingsWell)
                .border(1.dp, palette.settingsBorder, CircleShape)
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { (days, label) ->
                val isSelected = selectedDays == days
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) palette.settingsAccent else Color.Transparent,
                    animationSpec = tween(durationMillis = 180),
                    label = "retention_pill_bg_$days"
                )
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) PureWhite else palette.settingsInk,
                    animationSpec = tween(durationMillis = 180),
                    label = "retention_pill_text_$days"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 38.dp)
                        .then(
                            if (isSelected) {
                                Modifier.shadow(
                                    elevation = 2.dp,
                                    shape = CircleShape,
                                    ambientColor = palette.settingsAccent.copy(alpha = 0.4f),
                                    spotColor = palette.settingsAccent.copy(alpha = 0.4f)
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clip(CircleShape)
                        .background(bgColor)
                        .clickable(role = Role.RadioButton) { onSelectDays(days) }
                        .padding(horizontal = 6.dp, vertical = 8.dp)
                        .testTag("recycle_retention_$days")
                ) {
                    Text(
                        text = label,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        lineHeight = 16.sp,
                        color = textColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String
) {
    val palette = LocalRetCamPalette.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(switchTestTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = title,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 20.sp,
            color = palette.settingsInk,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        TactilePillSwitch(checked = checked)
    }
}

@Composable
private fun TactilePillSwitch(checked: Boolean) {
    val palette = LocalRetCamPalette.current
    val trackWidth = 52.dp
    val trackHeight = 30.dp

    val trackColor by animateColorAsState(
        targetValue = if (checked) palette.settingsAccent else palette.settingsSwitchOffTrack,
        animationSpec = tween(durationMillis = 180),
        label = "switch_track_color"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) palette.settingsAccent else palette.settingsSwitchOffBorder,
        animationSpec = tween(durationMillis = 180),
        label = "switch_border_color"
    )
    val thumbSize by animateDpAsState(
        targetValue = if (checked) 22.dp else 18.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "switch_thumb_size"
    )
    val thumbOffsetX by animateDpAsState(
        targetValue = if (checked) 25.dp else 5.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "switch_thumb_offset"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) PureWhite else palette.settingsSwitchOffThumb,
        animationSpec = tween(durationMillis = 180),
        label = "switch_thumb_color"
    )

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .size(width = trackWidth, height = trackHeight)
            .clip(CircleShape)
            .background(trackColor)
            .border(
                width = if (checked) 1.dp else 1.8.dp,
                color = borderColor,
                shape = CircleShape
            )
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffsetX)
                .size(thumbSize)
                .then(
                    if (checked) {
                        Modifier.shadow(elevation = 2.dp, shape = CircleShape)
                    } else {
                        Modifier
                    }
                )
                .clip(CircleShape)
                .background(thumbColor)
        )
    }
}

@Composable
private fun FilmScrollerSettingsCard(
    expanded: Boolean,
    allFilmPacks: List<FilmPack>,
    hiddenFilmPackIds: Set<String>,
    visibleCount: Int,
    onToggleExpand: () -> Unit,
    onToggleFilmPackVisibility: (String, Boolean) -> Unit,
    onShowAllFilmPacks: () -> Unit
) {
    val palette = LocalRetCamPalette.current
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "film_scroller_chevron"
    )

    SettingsElevatedCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("settings_film_scroller_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Theaters,
                contentDescription = null,
                tint = palette.settingsMutedInk,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = stringResource(R.string.settings_customize_scroller),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 20.sp,
                color = palette.settingsInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = stringResource(
                    if (expanded) R.string.settings_film_scroller_collapse_desc
                    else R.string.settings_film_scroller_expand_desc
                ),
                tint = palette.settingsMutedInk,
                modifier = Modifier
                    .size(22.dp)
                    .rotate(chevronRotation)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(tween(180)),
            exit = shrinkVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            ) + fadeOut(tween(130))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                HorizontalDivider(color = palette.settingsDivider, thickness = 1.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (visibleCount <= 1) {
                            stringResource(R.string.settings_min_one_film)
                        } else {
                            stringResource(
                                R.string.settings_film_scroller_collapsed_hint,
                                visibleCount,
                                allFilmPacks.size
                            )
                        },
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = palette.settingsMutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (visibleCount < allFilmPacks.size) {
                        TextButton(
                            onClick = onShowAllFilmPacks,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.testTag("settings_show_all_films_button")
                        ) {
                            Text(
                                text = stringResource(R.string.settings_show_all_films),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.settingsAccent
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allFilmPacks.forEach { pack ->
                        val isVisible = pack.id !in hiddenFilmPackIds
                        val canToggleOff = visibleCount > 1 || !isVisible
                        val itemShape = RoundedCornerShape(10.dp)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(itemShape)
                                .background(
                                    if (isVisible) palette.settingsWell
                                    else palette.settingsWell.copy(alpha = 0.45f)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isVisible) palette.settingsBorder
                                    else palette.settingsBorder.copy(alpha = 0.5f),
                                    shape = itemShape
                                )
                                .clickable(enabled = canToggleOff) {
                                    onToggleFilmPackVisibility(pack.id, !isVisible)
                                }
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                                .testTag("film_scroller_item_${pack.id}"),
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
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    lineHeight = 18.sp,
                                    color = if (isVisible) palette.settingsInk else palette.settingsMutedInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = pack.category.uppercase(Locale.US),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 9.5.sp,
                                    lineHeight = 12.sp,
                                    letterSpacing = 0.5.sp,
                                    color = palette.settingsMutedInk.copy(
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
                                    checkedColor = palette.settingsAccent,
                                    uncheckedColor = palette.settingsMutedInk,
                                    checkmarkColor = PureWhite,
                                    disabledCheckedColor = palette.settingsAccent.copy(alpha = 0.45f)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AboutSettingsCard(
    onOpenUrl: (String) -> Unit
) {
    val palette = LocalRetCamPalette.current

    SettingsElevatedCard(modifier = Modifier.testTag("settings_about_card")) {
        AboutNavigationRow(
            icon = Icons.Rounded.Code,
            title = stringResource(R.string.settings_github_repo),
            onClick = { onOpenUrl(RETCAM_GITHUB_URL) },
            testTag = "settings_github_repo_link"
        )
        HorizontalDivider(
            color = palette.settingsDivider,
            thickness = 1.dp,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        AboutNavigationRow(
            icon = Icons.Rounded.Download,
            title = stringResource(R.string.settings_download_release),
            onClick = { onOpenUrl(RETCAM_RELEASES_URL) },
            testTag = "settings_releases_link"
        )
        HorizontalDivider(
            color = palette.settingsDivider,
            thickness = 1.dp,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        AboutNavigationRow(
            icon = Icons.Outlined.BugReport,
            title = stringResource(R.string.settings_report_issues),
            onClick = { onOpenUrl(RETCAM_ISSUES_URL) },
            testTag = "settings_issues_link"
        )
        HorizontalDivider(
            color = palette.settingsDivider,
            thickness = 1.dp,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        // Licensed under MIT & Apache 2.0 + two clickable license chips
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp)
        ) {
            AboutNavigationRow(
                icon = Icons.Outlined.Description,
                title = stringResource(R.string.settings_licensed_under),
                onClick = { onOpenUrl(RETCAM_MIT_LICENSE_URL) },
                testTag = "settings_license_row"
            )
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 50.dp, end = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LicensePillChip(
                    label = stringResource(R.string.settings_license_mit),
                    onClick = { onOpenUrl(RETCAM_MIT_LICENSE_URL) },
                    testTag = "settings_mit_license_link"
                )
                LicensePillChip(
                    label = stringResource(R.string.settings_license_apache),
                    onClick = { onOpenUrl(RETCAM_APACHE_LICENSE_URL) },
                    testTag = "settings_apache_license_link"
                )
            }
        }
    }
}

@Composable
private fun SettingsBrandFooter(
    onOpenGitHub: () -> Unit
) {
    val palette = LocalRetCamPalette.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp, bottom = 10.dp)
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
                        color = palette.settingsBorder,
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
                    color = palette.settingsInk,
                    maxLines = 1,
                    softWrap = false
                )
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = ShutterRed,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.settings_footer_in_india),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 20.sp,
                    color = palette.settingsInk,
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
            color = palette.settingsMutedInk,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = stringResource(R.string.settings_made_by_tag),
            style = MaterialTheme.typography.bodySmall,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            color = palette.settingsMutedInk,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onOpenGitHub)
                .padding(horizontal = 6.dp, vertical = 2.dp)
                .testTag("settings_made_by_tag")
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Clean monospace version badge pill
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = palette.settingsCard,
            shadowElevation = if (palette.isDark) 1.dp else 2.dp,
            modifier = Modifier
                .border(1.dp, palette.settingsBorder, RoundedCornerShape(10.dp))
                .testTag("settings_version_badge")
        ) {
            Text(
                text = "v${BuildConfig.VERSION_NAME}-stable",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.4.sp,
                color = palette.settingsInk.copy(alpha = 0.88f),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun AboutNavigationRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalRetCamPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.settingsMutedInk,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 19.sp,
            color = palette.settingsInk,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = title,
            tint = palette.settingsMutedInk,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun LicensePillChip(
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalRetCamPalette.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(CircleShape)
            .background(palette.settingsChipBg)
            .border(1.dp, palette.settingsBorder, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 16.sp,
            color = palette.settingsMutedInk,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun openExternalUrl(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
