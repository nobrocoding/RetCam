package com.example.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.RetCamContainer
import com.example.ui.camera.CameraScreen
import com.example.ui.camera.CameraViewModel
import com.example.ui.gallery.GalleryScreen
import com.example.ui.gallery.GalleryViewModel
import com.example.ui.gallery.PrintDetailScreen

object RetCamRoutes {
    const val ROUTE_CAMERA = "camera"
    const val ROUTE_GALLERY = "gallery"
    const val ARG_PRINT_ID = "printId"
    const val ROUTE_PRINT_DETAIL = "print_detail/{$ARG_PRINT_ID}"

    fun printDetailRoute(printId: Long): String = "print_detail/$printId"
}

@Composable
fun RetCamNavHost(container: RetCamContainer) {
    val cameraViewModel: CameraViewModel = viewModel(
        factory = CameraViewModel.Factory(
            filmPackRepository = container.filmPackRepository,
            filmPreviewCache = container.filmPreviewCache,
            printRepository = container.printRepository,
            cameraPrefsStore = container.cameraPrefsStore
        )
    )

    val galleryViewModel: GalleryViewModel = viewModel(
        factory = GalleryViewModel.Factory(
            printRepository = container.printRepository,
            cameraPrefsStore = container.cameraPrefsStore
        )
    )

    var isGalleryOpen by rememberSaveable { mutableStateOf(false) }
    var selectedPrintId by rememberSaveable { mutableStateOf<Long?>(null) }
    var lastViewedPrintId by remember { mutableStateOf<Long?>(null) }
    if (selectedPrintId != null) {
        lastViewedPrintId = selectedPrintId
    }

    // Keep CameraScreen mounted persistently underneath Gallery so pull-down
    // gestures reveal the live viewfinder cleanly instead of a blank screen.
    Box(modifier = Modifier.fillMaxSize()) {
        CameraScreen(
            viewModel = cameraViewModel,
            isGalleryOpen = isGalleryOpen,
            onOpenGallery = { isGalleryOpen = true }
        )

        AnimatedVisibility(
            visible = isGalleryOpen,
            enter = slideInVertically(
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                initialOffsetY = { it }
            ) + fadeIn(animationSpec = tween(durationMillis = 160)),
            exit = slideOutVertically(
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                targetOffsetY = { it }
            ) + fadeOut(animationSpec = tween(durationMillis = 160)),
            modifier = Modifier.fillMaxSize()
        ) {
            // Declared before GalleryScreen so GalleryScreen's Recycle Bin BackHandler takes priority
            BackHandler(enabled = isGalleryOpen && selectedPrintId == null) {
                isGalleryOpen = false
            }
            GalleryScreen(
                viewModel = galleryViewModel,
                onBack = { isGalleryOpen = false },
                onOpenPrint = { printId -> selectedPrintId = printId }
            )
        }

        AnimatedVisibility(
            visible = selectedPrintId != null,
            enter = fadeIn(animationSpec = tween(durationMillis = 200)) +
                slideInVertically(
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                    initialOffsetY = { it / 10 }
                ),
            exit = fadeOut(animationSpec = tween(durationMillis = 170)) +
                slideOutVertically(
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                    targetOffsetY = { it / 10 }
                ),
            modifier = Modifier.fillMaxSize()
        ) {
            BackHandler(enabled = selectedPrintId != null) {
                selectedPrintId = null
            }
            val printIdToRender = selectedPrintId ?: lastViewedPrintId
            if (printIdToRender != null) {
                PrintDetailScreen(
                    printId = printIdToRender,
                    viewModel = galleryViewModel,
                    onBack = { selectedPrintId = null }
                )
            }
        }
    }
}
