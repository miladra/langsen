package com.langsen.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.langsen.ui.cardeditor.CardEditorScreen
import com.langsen.ui.deckdetail.DeckDetailScreen
import com.langsen.ui.decklist.DeckListScreen
import com.langsen.ui.practice.PracticeScreen
import com.langsen.ui.practicehistory.PracticeHistoryScreen
import com.langsen.ui.settings.SettingsScreen
import com.langsen.presentation.camera.CameraViewModel
import com.langsen.ui.translation.TranslateScreen
import org.koin.compose.koinInject

sealed class Screen(val route: String) {
    object Translate : Screen("translate")
    object DeckList : Screen("deck_list")
    object DeckDetail : Screen("deck_detail/{deckId}") {
        fun route(deckId: Long) = "deck_detail/$deckId"
    }
    object CardEditor : Screen("card_editor/{deckId}?cardId={cardId}") {
        fun routeCreate(deckId: Long) = "card_editor/$deckId"
        fun routeEdit(deckId: Long, cardId: Long) = "card_editor/$deckId?cardId=$cardId"
    }
    object Practice : Screen("practice/{deckId}") {
        fun route(deckId: Long) = "practice/$deckId"
    }
    object PracticeHistory : Screen("practice_history/{deckId}") {
        fun route(deckId: Long) = "practice_history/$deckId"
    }
    object Settings : Screen("settings")
    object CameraPreview : Screen("camera/preview")
}

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val selectedTab = if (currentRoute == Screen.DeckList.route) 1 else 0
    val showBottomBar = currentRoute == Screen.Translate.route ||
        currentRoute == Screen.DeckList.route

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = {
                            navController.navigate(Screen.Translate.route) {
                                popUpTo(Screen.Translate.route) { inclusive = true }
                            }
                        },
                        icon = {
                            Icon(
                                if (selectedTab == 0) Icons.Default.Home else Icons.Outlined.Home,
                                contentDescription = null
                            )
                        },
                        label = { Text("Translate") },
                        alwaysShowLabel = true,
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = {
                            navController.navigate(Screen.DeckList.route) {
                                popUpTo(Screen.Translate.route)
                            }
                        },
                        icon = {
                            Icon(
                                if (selectedTab == 1) Icons.Default.List else Icons.Outlined.List,
                                contentDescription = null
                            )
                        },
                        label = { Text("Decks") },
                        alwaysShowLabel = true,
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Translate.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Translate.route) {
                val cameraViewModel: CameraViewModel = koinInject()
                TranslateScreen(
                    onSettingsClick = { navController.navigate(Screen.Settings.route) },
                    onCameraClick = { navController.navigate(Screen.CameraPreview.route) },
                    onGalleryImageReady = { bytes ->
                        cameraViewModel.onPhotoCaptured(bytes)
                        navController.navigate(Screen.CameraPreview.route)
                    }
                )
            }
            composable(Screen.DeckList.route) {
                DeckListScreen(
                    onDeckClick = { deck -> navController.navigate(Screen.DeckDetail.route(deck.id)) },
                    onSettingsClick = { navController.navigate(Screen.Settings.route) }
                )
            }
            composable(
                Screen.DeckDetail.route,
                arguments = listOf(navArgument("deckId") { type = NavType.LongType })
            ) { backStackEntry ->
                val deckId = backStackEntry.arguments!!.getLong("deckId")
                DeckDetailScreen(
                    deckId = deckId,
                    onAddCard = { deck -> navController.navigate(Screen.CardEditor.routeCreate(deck.id)) },
                    onEditCard = { deck, card -> navController.navigate(Screen.CardEditor.routeEdit(deck.id, card.id)) },
                    onStartPractice = { deck -> navController.navigate(Screen.Practice.route(deck.id)) },
                    onOpenPracticeHistory = { deck ->
                        navController.navigate(Screen.PracticeHistory.route(deck.id))
                    },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                Screen.CardEditor.route,
                arguments = listOf(
                    navArgument("deckId") { type = NavType.LongType },
                    navArgument("cardId") { type = NavType.LongType; defaultValue = -1L }
                )
            ) { backStackEntry ->
                val deckId = backStackEntry.arguments!!.getLong("deckId")
                val cardId = backStackEntry.arguments!!.getLong("cardId").takeIf { it != -1L }
                CardEditorScreen(
                    deckId = deckId,
                    cardId = cardId,
                    onSaved = { navController.popBackStack() },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                Screen.Practice.route,
                arguments = listOf(navArgument("deckId") { type = NavType.LongType })
            ) { backStackEntry ->
                val deckId = backStackEntry.arguments!!.getLong("deckId")
                PracticeScreen(
                    deckId = deckId,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                Screen.PracticeHistory.route,
                arguments = listOf(navArgument("deckId") { type = NavType.LongType })
            ) { backStackEntry ->
                PracticeHistoryScreen(
                    deckId = backStackEntry.arguments!!.getLong("deckId"),
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.Settings.route) {
                SettingsScreen(onBack = { navController.popBackStack() })
            }
            cameraRoute(onBack = { navController.popBackStack() })
        }
    }
}
