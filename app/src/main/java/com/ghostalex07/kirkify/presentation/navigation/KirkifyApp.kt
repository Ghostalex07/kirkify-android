package com.ghostalex07.kirkify.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ghostalex07.kirkify.core.di.AppContainer
import com.ghostalex07.kirkify.presentation.about.AboutRoute
import com.ghostalex07.kirkify.presentation.casting.CastingRoute

object KirkifyRoutes {
    const val Home = "home"
    const val About = "about"
}

@Composable
fun KirkifyApp(container: AppContainer) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = KirkifyRoutes.Home,
        modifier = Modifier.fillMaxSize(),
    ) {
        composable(KirkifyRoutes.Home) {
            CastingRoute(
                photoPreparer = container.photoPreparer,
                cameraCaptureStore = container.cameraCaptureStore,
                effectRepository = container.effectRepository,
                localPhotoProcessor = container.localPhotoProcessor,
                resultStore = container.resultStore,
                resultExporter = container.resultExporter,
                onOpenAbout = {
                    if (navController.currentDestination?.route != KirkifyRoutes.About) {
                        navController.navigate(KirkifyRoutes.About)
                    }
                },
            )
        }
        composable(KirkifyRoutes.About) {
            AboutRoute(
                serverConfig = container.serverConfig,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
