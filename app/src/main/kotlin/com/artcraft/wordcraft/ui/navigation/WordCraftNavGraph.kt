package com.artcraft.wordcraft.ui.navigation

import android.net.Uri
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.artcraft.wordcraft.di.AppContainer
import com.artcraft.wordcraft.ui.editor.EditorScreen
import com.artcraft.wordcraft.ui.editor.EditorViewModel
import com.artcraft.wordcraft.ui.home.HomeScreen
import com.artcraft.wordcraft.ui.home.HomeViewModel
import com.artcraft.wordcraft.ui.settings.SettingsScreen
import com.artcraft.wordcraft.ui.settings.SettingsViewModel

sealed class Route(val path: String) {
    data object Home : Route("home")
    data object Settings : Route("settings")
    data object Editor : Route("editor/{docId}?isNew={isNew}&recover={recover}") {
        fun build(docId: String, isNew: Boolean = false, recover: Boolean = false): String =
            "editor/${Uri.encode(docId)}?isNew=$isNew&recover=$recover"
    }
}

@Composable
fun WordCraftNavGraph(
    container: AppContainer,
    widthSizeClass: WindowWidthSizeClass,
    initialDocId: String?,
    initialIsNew: Boolean,
    onConsumedInitialDoc: () -> Unit
) {
    val navController = rememberNavController()

    LaunchedEffect(initialDocId) {
        if (initialDocId != null) {
            navController.navigate(Route.Editor.build(initialDocId, isNew = initialIsNew))
            onConsumedInitialDoc()
        }
    }

    NavHost(navController = navController, startDestination = Route.Home.path) {
        composable(Route.Home.path) {
            val vm: HomeViewModel = viewModel(
                factory = HomeViewModel.Factory(
                    container.documentRepository,
                    container.settingsRepository,
                    container.autosaveManager
                )
            )
            HomeScreen(
                viewModel = vm,
                widthSizeClass = widthSizeClass,
                onOpenDocument = { docId, isNew ->
                    navController.navigate(Route.Editor.build(docId, isNew = isNew))
                },
                onRecoverSession = {
                    navController.navigate(Route.Editor.build("recover", isNew = true, recover = true))
                },
                onOpenSettings = {
                    navController.navigate(Route.Settings.path)
                }
            )
        }

        composable(
            route = Route.Editor.path,
            arguments = listOf(
                navArgument("docId") { type = NavType.StringType },
                navArgument("isNew") { type = NavType.BoolType; defaultValue = false },
                navArgument("recover") { type = NavType.BoolType; defaultValue = false }
            )
        ) { backStackEntry ->
            val docId = backStackEntry.arguments?.getString("docId") ?: ""
            val isNew = backStackEntry.arguments?.getBoolean("isNew") ?: false
            val recover = backStackEntry.arguments?.getBoolean("recover") ?: false

            val vm: EditorViewModel = viewModel(
                factory = EditorViewModel.Factory(
                    container.documentRepository,
                    container.settingsRepository,
                    container.autosaveManager
                )
            )

            LaunchedEffect(docId, recover) {
                if (recover) {
                    vm.loadRecoveredSession()
                } else if (docId.isNotEmpty()) {
                    vm.loadDocument(docId, startInEditMode = isNew)
                }
            }

            EditorScreen(
                viewModel = vm,
                widthSizeClass = widthSizeClass,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Route.Settings.path) {
            val vm: SettingsViewModel = viewModel(
                factory = SettingsViewModel.Factory(
                    container.settingsRepository,
                    container.documentRepository
                )
            )
            SettingsScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
