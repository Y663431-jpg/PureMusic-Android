package com.personal.puremusic

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.personal.puremusic.ui.screens.FullPlayerScreen
import com.personal.puremusic.ui.screens.HomeScreen
import com.personal.puremusic.ui.screens.LibraryScreen
import com.personal.puremusic.ui.screens.MiniPlayerBar
import com.personal.puremusic.ui.screens.SettingsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        val app = application as PureMusicApplication

        setContent {
            PureMusicTheme {
                MainShell(app)
            }
        }
    }
}

@Composable
private fun PureMusicTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF0A84FF),
            background = Color.Black,
            surface = Color(0xFF14161D),
            onPrimary = Color.White,
            onBackground = Color.White,
            onSurface = Color.White
        ),
        content = content
    )
}

@Composable
private fun MainShell(app: PureMusicApplication) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showFullPlayer by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Scaffold(
            containerColor = Color.Black,
            bottomBar = {
                Column(modifier = Modifier.background(Color(0xE60B0C10))) {
                    MiniPlayerBar(
                        controller = app.playerController,
                        onOpenFullPlayer = { showFullPlayer = true }
                    )
                    NavigationBar(containerColor = Color.Transparent, contentColor = Color.White) {
                        val tabs = listOf(
                            Triple("主页", Icons.Rounded.Home, 0),
                            Triple("音乐库", Icons.Rounded.LibraryMusic, 1),
                            Triple("设置", Icons.Rounded.Settings, 2)
                        )
                        tabs.forEach { (label, icon, idx) ->
                            NavigationBarItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color(0xFF0A84FF),
                                    selectedTextColor = Color(0xFF0A84FF),
                                    unselectedIconColor = Color.White.copy(alpha = 0.62f),
                                    unselectedTextColor = Color.White.copy(alpha = 0.62f),
                                    indicatorColor = Color(0xFF0A84FF).copy(alpha = 0.16f)
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(innerPadding)
            ) {
                when (selectedTab) {
                    0 -> HomeScreen(
                        sourceEngine = app.sourceEngine,
                        controller = app.playerController,
                        library = app.libraryRepository,
                        onOpenPlayer = { showFullPlayer = true }
                    )
                    1 -> LibraryScreen(
                        controller = app.playerController,
                        library = app.libraryRepository,
                        onOpenPlayer = { showFullPlayer = true }
                    )
                    else -> SettingsScreen(
                        controller = app.playerController,
                        library = app.libraryRepository
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showFullPlayer,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            FullPlayerScreen(
                controller = app.playerController,
                library = app.libraryRepository,
                onDismiss = { showFullPlayer = false }
            )
        }
    }
}
