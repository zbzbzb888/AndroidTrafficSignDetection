package com.example.trafficdemo.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.trafficdemo.domain.PipelineMode
import com.example.trafficdemo.ui.camera.CameraScreen
import com.example.trafficdemo.ui.demo.DemoScreen
import com.example.trafficdemo.ui.home.HomeScreen

@Composable
fun TrafficDemoNavHost() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            HomeScreen(onModeSelected = { mode ->
                navController.navigate("demo/${mode.name}")
            })
        }

        composable(
            route = "demo/{mode}",
            arguments = listOf(navArgument("mode") { type = NavType.StringType })
        ) { entry ->
            val mode = PipelineMode.valueOf(
                entry.arguments?.getString("mode") ?: PipelineMode.DEHAZE_ONLY.name
            )
            DemoScreen(
                mode = mode,
                onBack = { navController.popBackStack() },
                onNavigateToCamera = { navController.navigate("camera/${mode.name}") },
            )
        }

        composable(
            route = "camera/{mode}",
            arguments = listOf(navArgument("mode") { type = NavType.StringType })
        ) { entry ->
            val mode = PipelineMode.valueOf(
                entry.arguments?.getString("mode") ?: PipelineMode.DETECT_ONLY.name
            )
            CameraScreen(mode = mode, onBack = { navController.popBackStack() })
        }
    }
}
