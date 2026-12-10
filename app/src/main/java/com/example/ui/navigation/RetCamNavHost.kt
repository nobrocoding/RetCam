package com.example.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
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
    val navController = rememberNavController()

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

    NavHost(
        navController = navController,
        startDestination = RetCamRoutes.ROUTE_CAMERA
    ) {
        composable(RetCamRoutes.ROUTE_CAMERA) {
            CameraScreen(
                viewModel = cameraViewModel,
                onOpenGallery = {
                    navController.navigate(RetCamRoutes.ROUTE_GALLERY) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(
            route = RetCamRoutes.ROUTE_GALLERY,
            enterTransition = {
                slideInVertically(animationSpec = tween(260)) { it / 4 } + fadeIn(tween(220))
            },
            popExitTransition = {
                slideOutVertically(animationSpec = tween(220)) { it / 2 } + fadeOut(tween(180))
            }
        ) {
            GalleryScreen(
                viewModel = galleryViewModel,
                onBack = { navController.popBackStack() },
                onOpenPrint = { printId ->
                    navController.navigate(RetCamRoutes.printDetailRoute(printId))
                }
            )
        }

        composable(
            route = RetCamRoutes.ROUTE_PRINT_DETAIL,
            arguments = listOf(navArgument(RetCamRoutes.ARG_PRINT_ID) { type = NavType.LongType })
        ) { backStackEntry ->
            val printId = backStackEntry.arguments?.getLong(RetCamRoutes.ARG_PRINT_ID) ?: return@composable
            PrintDetailScreen(
                printId = printId,
                viewModel = galleryViewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
