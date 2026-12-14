package com.starlinks.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.starlinks.scanner.data.local.AppDatabase
import com.starlinks.scanner.data.local.ScoringConfigManager
import com.starlinks.scanner.service.ScanForegroundService
import com.starlinks.scanner.ui.components.SpatialBackdrop
import com.starlinks.scanner.ui.screens.HistoryScreen
import com.starlinks.scanner.ui.screens.ProximityScreen
import com.starlinks.scanner.ui.screens.ScanScreen
import com.starlinks.scanner.ui.screens.SettingsScreen
import com.starlinks.scanner.ui.theme.*
import kotlinx.coroutines.launch

sealed class Screen(val title: String, val icon: ImageVector) {
    object Scanner : Screen("اسکنر", Icons.Default.Wifi)
    object Radar : Screen("رادار", Icons.Default.Radar)
    object History : Screen("تاریخچه", Icons.Default.History)
    object Settings : Screen("تنظیمات", Icons.Default.Settings)
}

class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        // Permissions handled
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        checkAndRequestPermissions()
        ScoringConfigManager.init(this)

        val db = AppDatabase.getDatabase(this)

        setContent {
            StarlinkScannerTheme {
                val coroutineScope = rememberCoroutineScope()
                var currentScreen by remember { mutableStateOf<Screen>(Screen.Scanner) }

                val networks by ScanForegroundService.networks.collectAsState()
                val isScanning by ScanForegroundService.isRunning.collectAsState()
                val scanCount by ScanForegroundService.scanCount.collectAsState()
                val savedHistory by db.savedStarlinkDao().getAllStarlinks().collectAsState(initial = emptyList())

                SpatialBackdrop(isScanning = isScanning) {
                    // Main spatial content layer
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                    ) {
                        AnimatedContent(
                            targetState = currentScreen,
                            transitionSpec = {
                                (fadeIn(animationSpec = tween(260)) +
                                    scaleIn(
                                        initialScale = 0.96f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )) togetherWith fadeOut(animationSpec = tween(180))
                            },
                            label = "SpatialScreenTransition"
                        ) { screen ->
                            when (screen) {
                                Screen.Scanner -> ScanScreen(
                                    networks = networks,
                                    isScanning = isScanning,
                                    scanCount = scanCount,
                                    onStartScan = { ScanForegroundService.start(this@MainActivity) },
                                    onStopScan = { ScanForegroundService.stop(this@MainActivity) },
                                    onPinNetwork = { _ ->
                                        coroutineScope.launch {
                                            // Pin network action
                                        }
                                    }
                                )
                                Screen.Radar -> ProximityScreen(networks = networks)
                                Screen.History -> HistoryScreen(
                                    savedList = savedHistory,
                                    onDelete = { id ->
                                        coroutineScope.launch {
                                            db.savedStarlinkDao().deleteById(id)
                                        }
                                    },
                                    onClearAll = {
                                        coroutineScope.launch {
                                            db.savedStarlinkDao().clearAll()
                                        }
                                    }
                                )
                                Screen.Settings -> SettingsScreen()
                            }
                        }
                    }

                    // Floating Spatial Navigation Dock hovering at bottom
                    SpatialFloatingDock(
                        currentScreen = currentScreen,
                        onSelectScreen = { currentScreen = it },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    )
                }
            }
        }
    }

    private fun checkAndRequestPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
            permissions.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }

        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }
}

@Composable
private fun SpatialFloatingDock(
    currentScreen: Screen,
    onSelectScreen: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf(Screen.Scanner, Screen.Radar, Screen.History, Screen.Settings)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 20.dp,
                shape = CircleShape,
                ambientColor = StarlinkCyan.copy(alpha = 0.28f),
                spotColor = Color.Black.copy(alpha = 0.85f)
            )
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xD916223C),
                        SpatialDockFill
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        SpatialRimBright,
                        SpatialRimMid,
                        StarlinkCyan.copy(alpha = 0.25f)
                    )
                ),
                shape = CircleShape
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { screen ->
            val isSelected = currentScreen == screen
            val scale by animateFloatAsState(
                targetValue = if (isSelected) 1.04f else 0.96f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "dockItemScale"
            )
            val contentColor by animateColorAsState(
                targetValue = if (isSelected) StarlinkCyan else StarlinkTextSecondary,
                animationSpec = tween(220),
                label = "dockItemColor"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .scale(scale)
                    .clip(CircleShape)
                    .then(
                        if (isSelected) {
                            Modifier
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            StarlinkCyan.copy(alpha = 0.24f),
                                            StarlinkCyan.copy(alpha = 0.10f)
                                        )
                                    )
                                )
                                .border(
                                    width = 0.8.dp,
                                    brush = Brush.linearGradient(
                                        listOf(StarlinkCyan.copy(alpha = 0.7f), SpatialRimSubtle)
                                    ),
                                    shape = CircleShape
                                )
                        } else {
                            Modifier
                        }
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onSelectScreen(screen) }
                    )
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = screen.icon,
                        contentDescription = screen.title,
                        tint = contentColor,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = screen.title,
                        color = contentColor,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
