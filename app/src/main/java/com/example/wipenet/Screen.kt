package com.example.wipenet

sealed class Screen(val route: String, val title: String) {
    object AllTools : Screen("all_tools", "All Tools")
    object On : Screen("on", "On")
    object Multitool : Screen("multitool", "Multitool")
    object Configs : Screen("configs", "Configs")
    object Settings : Screen("settings", "Settings")
}