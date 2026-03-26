package com.tioow.ailink

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.tioow.ailink.ui.chat.ChatScreen
import com.tioow.ailink.ui.chat.ChatViewModel
import com.tioow.ailink.ui.endpoint.EndpointScreen
import com.tioow.ailink.ui.endpoint.EndpointViewModel
import com.tioow.ailink.ui.history.HistoryScreen
import com.tioow.ailink.ui.history.HistoryViewModel
import com.tioow.ailink.ui.navigation.Screen
import com.tioow.ailink.ui.settings.SettingsScreen
import com.tioow.ailink.ui.settings.SettingsViewModel
import com.tioow.ailink.ui.theme.AILinkTheme

private data class BottomNavItem(
    val screen: Screen,
    val label: String,
    val icon: ImageVector
)

private val bottomNavItems = listOf(
    BottomNavItem(Screen.Chat, "Chat", Icons.Default.Chat),
    BottomNavItem(Screen.Endpoints, "Endpoints", Icons.Default.Cloud),
    BottomNavItem(Screen.History, "History", Icons.Default.History),
    BottomNavItem(Screen.Settings, "Settings", Icons.Default.Settings)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as AILinkApplication

        setContent {
            AILinkTheme {
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                val chatViewModel: ChatViewModel = viewModel(
                    factory = ChatViewModel.Factory(
                        app.chatRepository,
                        app.endpointRepository,
                        app.credentialStore
                    )
                )
                val endpointViewModel: EndpointViewModel = viewModel(
                    factory = EndpointViewModel.Factory(app.endpointRepository)
                )
                val historyViewModel: HistoryViewModel = viewModel(
                    factory = HistoryViewModel.Factory(app.chatRepository)
                )
                val settingsViewModel: SettingsViewModel = viewModel(
                    factory = SettingsViewModel.Factory(app.endpointRepository, app.credentialStore)
                )

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        NavigationBar {
                            bottomNavItems.forEach { item ->
                                NavigationBarItem(
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    label = { Text(item.label) },
                                    selected = currentRoute == item.screen.route,
                                    onClick = {
                                        navController.navigate(item.screen.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = Screen.Chat.route,
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable(Screen.Chat.route) {
                            ChatScreen(viewModel = chatViewModel)
                        }
                        composable(Screen.Endpoints.route) {
                            EndpointScreen(viewModel = endpointViewModel)
                        }
                        composable(Screen.History.route) {
                            HistoryScreen(
                                viewModel = historyViewModel,
                                onChatSelected = { chatId ->
                                    chatViewModel.loadChat(chatId)
                                    navController.navigate(Screen.Chat.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }
                        composable(Screen.Settings.route) {
                            SettingsScreen(viewModel = settingsViewModel)
                        }
                    }
                }
            }
        }
    }
}
