package com.example.ui.gallery

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.PrintMediaExporter
import com.example.ui.components.ActionPopupState
import com.example.ui.components.FloatingActionPopupPill
import com.example.ui.components.PolaroidPrintCard
import com.example.ui.components.PrintActionButtonsRow
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRetCamPalette
import com.example.ui.theme.ShutterRed
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun PrintDetailScreen(
    printId: Long,
    viewModel: GalleryViewModel,
    onBack: () -> Unit
) {
    val galleryState by viewModel.uiState.collectAsStateWithLifecycle()
    val prints = galleryState.prints
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var hasAlignedInitialPage by remember(printId) { mutableStateOf(false) }
    val initialIndex = remember(printId, prints) {
        prints.indexOfFirst { it.id == printId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = initialIndex,
        pageCount = { prints.size }
    )

    // Align pager once when Room emits the prints list for the opened printId
    LaunchedEffect(prints.size, printId) {
        if (!hasAlignedInitialPage && prints.isNotEmpty()) {
            val idx = prints.indexOfFirst { it.id == printId }
            if (idx >= 0) {
                pagerState.scrollToPage(idx)
            }
            hasAlignedInitialPage = true
        }
    }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var actionPopup by remember { mutableStateOf<ActionPopupState?>(null) }

    val activePrint = prints.getOrNull(pagerState.currentPage)
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalRetCamPalette.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Consistent tactile rounded header with Back and swipe page counter
            Surface(
                color = palette.headerSurface,
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onBack)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("detail_back_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back_button_desc),
                            tint = palette.headerText,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.gallery_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.headerText,
                            maxLines = 1,
                            softWrap = false,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }

                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.weight(1f))

                    if (prints.isNotEmpty()) {
                        Text(
                            text = "${(pagerState.currentPage + 1).coerceAtMost(prints.size)} / ${prints.size}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.headerMuted,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .testTag("gallery_pager_counter")
                        )
                    }
                }
            }

            if (prints.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // HorizontalPager enabling smooth left/right swiping between saved prints
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        pageSpacing = 20.dp,
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        key = { index -> prints.getOrNull(index)?.id ?: index.toLong() },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("gallery_detail_pager")
                    ) { page ->
                        val pagePrint = prints[page]
                        BoxWithConstraints(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            val format = pagePrint.resolvedAspectFormat
                            val maxCardW = minOf(maxWidth * 0.96f, 380.dp)
                            val heightBoundW = maxHeight * format.frameAspectRatio
                            val fittedW = minOf(maxCardW, heightBoundW)

                            PolaroidPrintCard(
                                imagePath = pagePrint.imagePath,
                                filmPackName = pagePrint.filmPackName,
                                createdAt = pagePrint.createdAt,
                                developmentProgress = 1f,
                                aspectFormat = format,
                                modifier = Modifier.width(fittedW)
                            )
                        }
                    }

                    // Action buttons below the card: Delete (red), Share, Save
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 400.dp)
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (prints.size > 1) {
                            Text(
                                text = "Swipe left or right to browse prints",
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                        PrintActionButtonsRow(
                            onDelete = { if (activePrint != null) showDeleteConfirm = true },
                            onShare = {
                                val target = activePrint ?: return@PrintActionButtonsRow
                                val compositeFile = File(target.compositePath)
                                val shareFile = if (compositeFile.exists()) compositeFile else File(target.imagePath)
                                if (shareFile.exists()) {
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        shareFile
                                    )
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/jpeg"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, "Share Polaroid Print")
                                    )
                                }
                            },
                            onSave = {
                                val target = activePrint ?: return@PrintActionButtonsRow
                                coroutineScope.launch {
                                    val savedUri = PrintMediaExporter.saveCompositeToGallery(context, target)
                                    if (savedUri != null) {
                                        if (galleryState.actionPopupsEnabled) {
                                            actionPopup = ActionPopupState.OpenInGallery(mediaUri = savedUri)
                                        }
                                    } else {
                                        actionPopup = ActionPopupState.Message(
                                            text = "Unable to export print",
                                            isError = true
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }

        FloatingActionPopupPill(
            popup = actionPopup,
            onDismiss = { actionPopup = null },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 22.dp, start = 20.dp, end = 20.dp)
        )
    }

    if (showDeleteConfirm && activePrint != null) {
        val targetPrint = activePrint
        val isLastPrint = prints.size <= 1
        val useRecycleBin = galleryState.recycleBinEnabled
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colorScheme.surface,
            titleContentColor = colorScheme.onSurface,
            textContentColor = colorScheme.onSurfaceVariant,
            title = {
                Text(
                    text = stringResource(
                        if (useRecycleBin) R.string.delete_confirm_title
                        else R.string.permanent_delete_confirm_title
                    )
                )
            },
            text = {
                Text(
                    text = stringResource(
                        if (useRecycleBin) R.string.delete_confirm_message
                        else R.string.permanent_delete_confirm_message
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deletePrint(
                            print = targetPrint,
                            onDeleted = {
                                if (isLastPrint) {
                                    onBack()
                                } else if (galleryState.actionPopupsEnabled) {
                                    actionPopup = ActionPopupState.Message(
                                        if (useRecycleBin) "Moved to Recycle Bin (10 days)"
                                        else "Photo deleted"
                                    )
                                }
                            }
                        )
                    },
                    modifier = Modifier.testTag("confirm_delete_button")
                ) {
                    Text(
                        text = stringResource(
                            if (useRecycleBin) R.string.delete_confirm_action
                            else R.string.action_delete_permanently
                        ),
                        color = ShutterRed
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }
        )
    }
}
