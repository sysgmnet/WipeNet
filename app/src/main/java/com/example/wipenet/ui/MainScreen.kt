package com.example.wipenet.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.wipenet.Screen
import com.example.wipenet.ui.screens.*

@Composable
fun MainScreen() {
    var selectedScreen by remember { mutableStateOf<Screen>(Screen.AllTools) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                val items = listOf(
                    Screen.AllTools,
                    Screen.On,
                    Screen.Multitool,
                    Screen.Configs,
                    Screen.Settings
                )

                items.forEach { screen ->
                    NavigationBarItem(
                        selected = selectedScreen == screen,
                        onClick = { selectedScreen = screen },
                        label = { Text(screen.title) },
                        icon = {}
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedScreen) {
                Screen.AllTools -> AllToolsScreen()
                Screen.On -> OnScreen()
                Screen.Multitool -> MultitoolScreen()
                Screen.Configs -> ConfigsScreen()
                Screen.Settings -> SettingsScreen()
            }
        }
    }
}