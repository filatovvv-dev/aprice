package ru.aprice.android.ui

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

/** Маршруты навигации. */
object Routes {
    const val SPEC_INPUT = "spec_input"
    const val TASK_PROGRESS = "task_progress"
    const val RESULTS = "results"
    const val SETTINGS = "settings"
}

/** Граф навигации: ввод параметров -> выполнение -> результаты; настройки — с первого экрана. */
@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    val activity = LocalContext.current as? Activity
    // «Назад» с корневого экрана закрывает приложение
    val goBack: () -> Unit = {
        if (!navController.popBackStack()) activity?.finish()
    }

    NavHost(navController = navController, startDestination = Routes.SPEC_INPUT) {
        composable(Routes.SPEC_INPUT) {
            SpecInputScreen(
                onStart = { navController.navigate(Routes.TASK_PROGRESS) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onBack = goBack,
            )
        }
        composable(Routes.TASK_PROGRESS) {
            TaskProgressScreen(
                onShowResults = { navController.navigate(Routes.RESULTS) },
                onBack = goBack,
            )
        }
        composable(Routes.RESULTS) { ResultsScreen(onBack = goBack) }
        composable(Routes.SETTINGS) { SettingsScreen(onBack = goBack) }
    }
}
