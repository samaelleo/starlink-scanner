package com.starlinks.scanner.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.starlinks.scanner.service.AdbConnectionManager
import com.starlinks.scanner.service.AdbConnectionState
import com.starlinks.scanner.service.AdbPairingService
import com.starlinks.scanner.service.ShellStatusHelper
import com.starlinks.scanner.ui.components.SpatialDialogContainer
import com.starlinks.scanner.ui.components.SpatialGlassCard
import com.starlinks.scanner.ui.components.SpatialPillButton
import com.starlinks.scanner.ui.theme.*

@Composable
fun AdbConnectDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current

    val connectionState by AdbConnectionManager.connectionState.collectAsState()
    val logs by AdbConnectionManager.logs.collectAsState()
    val isPairingServiceRunning by AdbPairingService.isRunning.collectAsState()
    val discoveredPairPort by AdbPairingService.discoveredPort.collectAsState()

    var activeTab by remember { mutableStateOf(0) } // 0 = Connect, 1 = Pair
    var hostInput by remember { mutableStateOf(AdbConnectionManager.lastHost) }
    var portInput by remember { mutableStateOf(AdbConnectionManager.lastPort.toString()) }
    var pairPortInput by remember { mutableStateOf("") }
    var pairCodeInput by remember { mutableStateOf("") }
    var customCommand by remember { mutableStateOf("") }
    val detectedWifiIp = remember { ShellStatusHelper.getLocalWifiIpAddress() }

    val listState = rememberLazyListState()

    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.size - 1)
        }
    }

    // Auto-switch to Connect tab once pairing succeeds
    LaunchedEffect(connectionState) {
        if (connectionState is AdbConnectionState.Paired) {
            activeTab = 0
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SpatialDialogContainer(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(StarlinkCyan.copy(alpha = 0.18f))
                            .border(0.8.dp, StarlinkCyan.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Terminal,
                            contentDescription = null,
                            tint = StarlinkCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "اشکال‌زدایی بی‌سیم (ADB TLS 1.3)",
                            color = StarlinkTextPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "پشتیبانی کامل از جفت‌سازی و STLS اندروید ۱۱+",
                            color = StarlinkTextSecondary,
                            fontSize = 10.sp
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "بستن",
                        tint = StarlinkTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Spatial Segmented Mode Switcher (Connect vs Pair)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(SpatialGlassInner)
                    .border(0.8.dp, SpatialRimMid, CircleShape)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SpatialModeTab(
                    label = "⚡ اتصال (Connect)",
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    modifier = Modifier.weight(1f)
                )
                SpatialModeTab(
                    label = "🔐 جفت‌سازی (Pair - بار اول)",
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Connection State Banner
            when (val state = connectionState) {
                is AdbConnectionState.Connected -> {
                    SpatialGlassCard(
                        cornerRadius = 14.dp,
                        accentColor = StarlinkGreen,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StarlinkGreen, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                val endpoint = if (state.port > 0) "${state.host}:${state.port}" else state.host
                                Text(
                                    text = "متصل به $endpoint (UID 2000)",
                                    color = StarlinkGreen,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "قطع اتصال",
                                color = StarlinkRed,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(StarlinkRed.copy(alpha = 0.16f))
                                    .clickable { AdbConnectionManager.disconnect() }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                is AdbConnectionState.Connecting, is AdbConnectionState.Pairing -> {
                    SpatialGlassCard(
                        cornerRadius = 14.dp,
                        accentColor = StarlinkCyan,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                color = StarlinkCyan,
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (state is AdbConnectionState.Pairing)
                                    "در حال جفت‌سازی امن SPAKE2..."
                                else
                                    "در حال اتصال امن TLS 1.3 و احراز هویت...",
                                color = StarlinkCyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                is AdbConnectionState.Paired -> {
                    SpatialGlassCard(
                        cornerRadius = 14.dp,
                        accentColor = StarlinkGreen,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Verified, contentDescription = null, tint = StarlinkGreen, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "جفت‌سازی انجام شد! اکنون روی «اتصال خودکار» یا «اتصال و بهینه‌سازی» بزنید.",
                                color = StarlinkGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                is AdbConnectionState.Error -> {
                    SpatialGlassCard(
                        cornerRadius = 14.dp,
                        accentColor = StarlinkRed,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = StarlinkRed, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = state.message,
                                color = StarlinkRed,
                                fontSize = 11.sp,
                                maxLines = 2
                            )
                        }
                    }
                }
                is AdbConnectionState.Disconnected -> {
                    SpatialGlassCard(
                        cornerRadius = 14.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (activeTab == 0)
                                "اگر بار اول است، ابتدا در تب «جفت‌سازی (Pair)» کد ۶ رقمی را وارد کنید؛ سپس اینجا متصل شوید."
                            else
                                "در تنظیمات Wireless Debugging گزینه «Pair device with pairing code» را بزنید و پورت و کد ۶ رقمی را وارد کنید:",
                            color = StarlinkTextSecondary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Quick IP Selector Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("انتخاب سریع IP:", color = StarlinkTextSecondary, fontSize = 10.sp)
                SpatialIpChip(
                    label = "127.0.0.1 (لوکال)",
                    selected = hostInput == "127.0.0.1",
                    onClick = { hostInput = "127.0.0.1" }
                )
                if (detectedWifiIp != null && detectedWifiIp != "127.0.0.1") {
                    SpatialIpChip(
                        label = "$detectedWifiIp (وای‌فای)",
                        selected = hostInput == detectedWifiIp,
                        onClick = { hostInput = detectedWifiIp }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val isBusy = connectionState is AdbConnectionState.Connecting || connectionState is AdbConnectionState.Pairing

            if (activeTab == 0) {
                // CONNECT TAB
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = hostInput,
                        onValueChange = { hostInput = it },
                        label = { Text("آدرس IP", fontSize = 11.sp) },
                        modifier = Modifier.weight(1.3f),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = spatialFieldColors()
                    )

                    OutlinedTextField(
                        value = portInput,
                        onValueChange = { portInput = it.filter { char -> char.isDigit() } },
                        label = { Text("پورت اتصال", fontSize = 11.sp) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = spatialFieldColors()
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SpatialPillButton(
                        text = "اتصال و بهینه‌سازی",
                        icon = Icons.Default.Bolt,
                        accentColor = StarlinkCyan,
                        filled = true,
                        enabled = !isBusy,
                        contentColor = Color(0xFF04121A),
                        onClick = {
                            val port = portInput.toIntOrNull() ?: 5555
                            AdbConnectionManager.connectAndOptimize(context, hostInput.trim(), port)
                        },
                        modifier = Modifier.weight(1.2f)
                    )

                    SpatialPillButton(
                        text = "اتصال خودکار",
                        icon = Icons.Default.Sensors,
                        accentColor = StarlinkGreen,
                        filled = false,
                        enabled = !isBusy,
                        contentColor = StarlinkGreen,
                        onClick = { AdbConnectionManager.autoConnectAndOptimize(context) },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                // PAIR TAB (Android 11+ SPAKE2)
                // Shizuku-style Notification Direct Reply Pairing Button (Best for Redmi/Xiaomi/HyperOS)
                SpatialPillButton(
                    text = if (isPairingServiceRunning)
                        "🔔 سرویس نوتیفیکیشن فعال است (توقف)"
                    else
                        "🔔 جفت‌سازی با نوتیفیکیشن (پیشنهادی Redmi)",
                    icon = if (isPairingServiceRunning) Icons.Default.NotificationsOff else Icons.Default.NotificationsActive,
                    accentColor = if (isPairingServiceRunning) StarlinkAmber else StarlinkCyan,
                    filled = true,
                    contentColor = Color(0xFF04121A),
                    onClick = {
                        if (isPairingServiceRunning) {
                            AdbPairingService.stop(context)
                        } else {
                            AdbPairingService.start(context)
                            ShellStatusHelper.openDeveloperOptions(context)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (discoveredPairPort != null && pairPortInput.isBlank()) {
                    LaunchedEffect(discoveredPairPort) {
                        discoveredPairPort?.let { pairPortInput = it.toString() }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = hostInput,
                        onValueChange = { hostInput = it },
                        label = { Text("آدرس IP", fontSize = 11.sp) },
                        modifier = Modifier.weight(1.2f),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = spatialFieldColors()
                    )

                    OutlinedTextField(
                        value = pairPortInput,
                        onValueChange = { pairPortInput = it.filter { char -> char.isDigit() } },
                        label = { Text("پورت Pair", fontSize = 11.sp) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = spatialFieldColors()
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = pairCodeInput,
                        onValueChange = { pairCodeInput = it.filter { char -> char.isDigit() }.take(6) },
                        label = { Text("کد جفت‌سازی ۶ رقمی", fontSize = 11.sp) },
                        modifier = Modifier.weight(1.1f),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = spatialFieldColors()
                    )

                    SpatialPillButton(
                        text = "جفت‌سازی (Pair)",
                        icon = Icons.Default.Link,
                        accentColor = StarlinkGreen,
                        filled = true,
                        enabled = !isBusy && pairPortInput.isNotBlank() && pairCodeInput.length == 6,
                        contentColor = Color(0xFF041C14),
                        onClick = {
                            val pPort = pairPortInput.toIntOrNull() ?: return@SpatialPillButton
                            AdbConnectionManager.pairDevice(context, hostInput.trim(), pPort, pairCodeInput)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Developer Options shortcut
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "کنسول خروجی دستورات ADB:",
                    color = StarlinkTextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "⚙ تنظیمات توسعه‌دهنده",
                        color = StarlinkCyan,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { ShellStatusHelper.openDeveloperOptions(context) }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                    Text(
                        text = "پاکسازی لاگ",
                        color = StarlinkTextSecondary,
                        fontSize = 10.sp,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { AdbConnectionManager.clearLogs() }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Spatial Glass Console Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xB8040812))
                    .border(0.8.dp, SpatialRimMid, RoundedCornerShape(16.dp))
            ) {
                if (logs.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "هنوز دستوری اجرا نشده است.\nبار اول در تب «جفت‌سازی» کد ۶ رقمی را ثبت کنید، سپس متصل شوید.",
                            color = Color(0xFF475569),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp)
                    ) {
                        items(logs) { log ->
                            Text(
                                text = log,
                                color = when {
                                    log.contains("❌") -> StarlinkRed
                                    log.contains("✅") || log.contains("⚡") || log.contains("🚀") -> StarlinkGreen
                                    log.contains("⚠️") || log.contains("👉") -> StarlinkAmber
                                    else -> Color(0xFFCBD5E1)
                                },
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                lineHeight = 16.sp,
                                modifier = Modifier.padding(vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Custom Command Input Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customCommand,
                    onValueChange = { customCommand = it },
                    placeholder = { Text("مثال: cmd wifi start-scan", fontSize = 11.sp, color = Color(0xFF64748B)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = spatialFieldColors()
                )

                Spacer(modifier = Modifier.width(8.dp))

                SpatialPillButton(
                    text = "ارسال",
                    accentColor = StarlinkCyan,
                    filled = false,
                    contentColor = StarlinkCyan,
                    onClick = {
                        if (customCommand.isNotBlank()) {
                            AdbConnectionManager.executeCustomCommand(customCommand.trim())
                            customCommand = ""
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun spatialFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = StarlinkCyan,
    unfocusedBorderColor = SpatialRimMid,
    focusedTextColor = StarlinkTextPrimary,
    unfocusedTextColor = StarlinkTextPrimary,
    focusedContainerColor = SpatialGlassInner,
    unfocusedContainerColor = SpatialGlassInner
)

@Composable
private fun SpatialModeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) StarlinkCyan.copy(alpha = 0.22f) else Color.Transparent)
            .then(
                if (selected) Modifier.border(0.8.dp, StarlinkCyan.copy(alpha = 0.7f), CircleShape)
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) StarlinkCyan else StarlinkTextSecondary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun SpatialIpChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(
                if (selected) StarlinkCyan.copy(alpha = 0.22f)
                else Color.White.copy(alpha = 0.06f)
            )
            .border(
                width = 0.8.dp,
                color = if (selected) StarlinkCyan.copy(alpha = 0.75f) else SpatialRimMid,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            color = if (selected) StarlinkCyan else StarlinkTextSecondary,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}
