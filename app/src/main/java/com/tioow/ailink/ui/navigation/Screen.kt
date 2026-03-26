package com.tioow.ailink.ui.navigation

sealed class Screen(val route: String) {
    data object Chat : Screen("chat")
    data object Endpoints : Screen("endpoints")
    data object History : Screen("history")
    data object Settings : Screen("settings")
}
