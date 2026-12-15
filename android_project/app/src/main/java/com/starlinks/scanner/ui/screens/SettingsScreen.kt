package com.starlinks.scanner.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.starlinks.scanner.data.local.ScoringConfig
import com.starlinks.scanner.data.local.ScoringConfigManager
import com.starlinks.scanner.scanner.StarlinkScorer
import com.starlinks.scanner.service.AdbConnectionManager
import com.starlinks.scanner.service.ScanForegroundService
import com.starlinks.scanner.service.ShellStatusHelper
import com.starlinks.scanner.service.ThrottlingStatus
import com.starlinks.scanner.ui.components.SpatialGlassCard
import com.starlinks.scanner.ui.components.SpatialPillBadge
import com.starlinks.scanner.ui.components.SpatialPillButton
import com.starlinks.scanner.ui.components.SpatialScreenHeader
import com.starlinks.scanner.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    var soundEnabled by remember { mutableStateOf(ScanForegroundService.soundEnabled) }
    var vibrationEnabled by remember { mutableStateOf(ScanForegroundService.vibrationEnabled) }
    var scanIntervalSeconds by remember { mutableStateOf((ScanForegroundService.scanIntervalMs / 1000).toFloat()) }

    var showGuideDialog by remember { mutableStateOf(false) }
    var showAdbDialog by remember { mutableStateOf(false) }
    var throttlingStatus by remember { mutableStateOf(ShellStatusHelper.getScanThrottlingStatus(context)) }
    var privilegeLevel by remember { mutableStateOf(ShellStatusHelper.getShellPrivilegeLevel()) }
    val scoringConfig by ScoringConfigManager.config.collectAsState()

    if (showGuideDialog) {
        TurboGuideDialog(
            onDismiss = {
                showGuideDialog = false
                throttlingStatus = ShellStatusHelper.getScanThrottlingStatus(context)
                privilegeLevel = ShellStatusHelper.getShellPrivilegeLevel()
            }
        )
    }

    if (showAdbDialog) {
        AdbConnectDialog(
            onDismiss = {
                showAdbDialog = false
                throttlingStatus = ShellStatusHelper.getScanThrottlingStatus(context)
                privilegeLevel = ShellStatusHelper.getShellPrivilegeLevel()
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SpatialScreenHeader(
            title = "مرکز کنترل و تنظیمات",
            subtitle = "پیکربندی اسکنر، هشدارها و اشکال‌زدایی بی‌سیم",
            icon = Icons.Default.Settings,
            accentColor = StarlinkCyan
        )

        // 1. Turbo / ADB Status Spatial Panel
        val turboEnabled = throttlingStatus == ThrottlingStatus.DISABLED
        val turboAccent = if (turboEnabled) StarlinkGreen else StarlinkAmber
        SpatialGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp,
            accentColor = turboAccent,
            elevated = true,
            contentPadding = PaddingValues(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = turboAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "وضعیت سرعت اسکن (Turbo / ADB)",
                        color = StarlinkTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.7.dp, SpatialRimMid, CircleShape)
                        .clickable {
                            throttlingStatus = ShellStatusHelper.getScanThrottlingStatus(context)
                            privilegeLevel = ShellStatusHelper.getShellPrivilegeLevel()
                            Toast.makeText(context, "وضعیت سیستم به‌روزرسانی شد", Toast.LENGTH_SHORT).show()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "بررسی مجدد",
                        tint = StarlinkCyan,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Throttling Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "محدودیت سرعت اسکن:",
                    color = StarlinkTextSecondary,
                    fontSize = 12.sp
                )
                SpatialPillBadge(
                    text = throttlingStatus.label,
                    color = turboAccent
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Privilege Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "سطح دسترسی پردازش:",
                    color = StarlinkTextSecondary,
                    fontSize = 12.sp
                )
                SpatialPillBadge(
                    text = privilegeLevel.title,
                    color = if (privilegeLevel.isElevated) StarlinkCyan else StarlinkTextSecondary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Primary ADB Connect Pill Button
            val adbConnected = AdbConnectionManager.isConnected()
            SpatialPillButton(
                text = if (adbConnected) "مدیریت اتصال ADB (متصل به شل ✅)" else "اتصال خودکار به Wireless Debugging (ADB)",
                icon = Icons.Default.Terminal,
                accentColor = if (adbConnected) StarlinkGreen else StarlinkBlue,
                filled = true,
                contentColor = Color(0xFF04121A),
                onClick = { showAdbDialog = true },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Secondary Action Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpatialPillButton(
                    text = "راهنمای فعال‌سازی",
                    icon = Icons.Default.MenuBook,
                    accentColor = StarlinkCyan,
                    filled = false,
                    contentColor = StarlinkCyan,
                    onClick = { showGuideDialog = true },
                    modifier = Modifier.weight(1f)
                )

                SpatialPillButton(
                    text = "Dev Options",
                    icon = Icons.Default.SettingsSuggest,
                    accentColor = StarlinkTextSecondary,
                    filled = false,
                    contentColor = StarlinkTextPrimary,
                    onClick = { ShellStatusHelper.openDeveloperOptions(context) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 2. Alert Settings Spatial Card
        SpatialSettingsCard(
            title = "هشدارهای کشف استارلینک",
            icon = Icons.Default.Notifications
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("پخش آلارم صوتی", color = StarlinkTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("پخش بوق هشدار در لحظه شناسایی روتر استارلینک", color = StarlinkTextSecondary, fontSize = 11.sp)
                }
                Switch(
                    checked = soundEnabled,
                    onCheckedChange = {
                        soundEnabled = it
                        ScanForegroundService.soundEnabled = it
                    }
                )
            }

            HorizontalDivider(
                color = Color.White.copy(alpha = 0.10f),
                thickness = 0.7.dp,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("لرزش دستگاه (ویبره)", color = StarlinkTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("لرزش گوشی هنگام دریافت سیگنال استارلینک", color = StarlinkTextSecondary, fontSize = 11.sp)
                }
                Switch(
                    checked = vibrationEnabled,
                    onCheckedChange = {
                        vibrationEnabled = it
                        ScanForegroundService.vibrationEnabled = it
                    }
                )
            }
        }

        // 3. Scan Timing Spatial Card
        SpatialSettingsCard(
            title = "بازه زمانی اسکن",
            icon = Icons.Default.Speed
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "فاصله بین اسکن‌ها:",
                    color = StarlinkTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                SpatialPillBadge(
                    text = "${scanIntervalSeconds.toInt()} ثانیه",
                    color = StarlinkCyan
                )
            }
            Slider(
                value = scanIntervalSeconds,
                onValueChange = {
                    scanIntervalSeconds = it
                    ScanForegroundService.scanIntervalMs = (it * 1000).toLong()
                },
                valueRange = 2f..15f,
                steps = 12
            )
            Text(
                text = if (turboEnabled)
                    "⚡ حالت توربو فعال است: می‌توانید بازه اسکن را روی ۲ الی ۳ ثانیه تنظیم کنید تا امواج به صورت زنده ثبت شوند."
                else
                    "💡 کاهش سرعت اسکن وای‌فای فعال است (محدود به ۴ اسکن در ۲ دقیقه). برای سرعت بالا از بخش «وضعیت سرعت اسکن» راهنما را مطالعه کنید.",
                color = if (turboEnabled) StarlinkGreen else StarlinkTextSecondary,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        }

        // 4. Scoring Weights & Minimum Threshold Spatial Card
        SpatialSettingsCard(
            title = "امتیازدهی پارامترها و حداقل امتیاز تشخیص",
            icon = Icons.Default.Tune
        ) {
            val weights = scoringConfig.weights

            // Minimum Score Threshold Highlight Box
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(StarlinkCyan.copy(alpha = 0.10f))
                    .border(0.8.dp, StarlinkCyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "حداقل امتیاز تشخیص استارلینک",
                            color = StarlinkTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "شبکه‌هایی با امتیاز مساوی یا بیشتر به عنوان استارلینک ثبت می‌شوند",
                            color = StarlinkTextSecondary,
                            fontSize = 10.5.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    SpatialPillBadge(
                        text = "${scoringConfig.minScore} امتیاز",
                        color = StarlinkGreen
                    )
                }

                Slider(
                    value = scoringConfig.minScore.toFloat(),
                    onValueChange = { value ->
                        ScoringConfigManager.updateConfig(
                            context,
                            scoringConfig.copy(minScore = value.roundToInt())
                        )
                    },
                    valueRange = 10f..120f,
                    steps = 21
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Individual Parameter Weight Sliders
            SpatialWeightSliderRow(
                label = "تطابق مک‌آدرس SpaceX (OUI Match)",
                value = weights.ouiMatch,
                range = 0f..100f,
                onValueChange = { v ->
                    ScoringConfigManager.updateConfig(
                        context,
                        scoringConfig.copy(weights = weights.copy(ouiMatch = v))
                    )
                }
            )
            SpatialWeightSliderRow(
                label = "تگ سخت‌افزاری (Vendor IE)",
                value = weights.vendorIE,
                range = 0f..50f,
                onValueChange = { v ->
                    ScoringConfigManager.updateConfig(
                        context,
                        scoringConfig.copy(weights = weights.copy(vendorIE = v))
                    )
                }
            )
            SpatialWeightSliderRow(
                label = "پشتیبانی HT / VHT (سرعت بالا)",
                value = weights.htVht,
                range = 0f..50f,
                onValueChange = { v ->
                    ScoringConfigManager.updateConfig(
                        context,
                        scoringConfig.copy(weights = weights.copy(htVht = v))
                    )
                }
            )
            SpatialWeightSliderRow(
                label = "پشتیبانی Wi-Fi 6 (802.11ax HE)",
                value = weights.he,
                range = 0f..50f,
                onValueChange = { v ->
                    ScoringConfigManager.updateConfig(
                        context,
                        scoringConfig.copy(weights = weights.copy(he = v))
                    )
                }
            )
            SpatialWeightSliderRow(
                label = "شبکه مخفی (Hidden SSID)",
                value = weights.hidden,
                range = 0f..50f,
                onValueChange = { v ->
                    ScoringConfigManager.updateConfig(
                        context,
                        scoringConfig.copy(weights = weights.copy(hidden = v))
                    )
                }
            )
            SpatialWeightSliderRow(
                label = "کانال متداول استارلینک",
                value = weights.starlinkChannel,
                range = 0f..50f,
                onValueChange = { v ->
                    ScoringConfigManager.updateConfig(
                        context,
                        scoringConfig.copy(weights = weights.copy(starlinkChannel = v))
                    )
                }
            )
            SpatialWeightSliderRow(
                label = "خوشه فرستنده‌ها (BSSID Cluster)",
                value = weights.cluster,
                range = 0f..50f,
                onValueChange = { v ->
                    ScoringConfigManager.updateConfig(
                        context,
                        scoringConfig.copy(weights = weights.copy(cluster = v))
                    )
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            HorizontalDivider(
                color = Color.White.copy(alpha = 0.10f),
                thickness = 0.7.dp,
                modifier = Modifier.padding(bottom = 10.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpatialPillBadge(
                    text = "حداکثر امتیاز کل: ${scoringConfig.maxPossibleScore}",
                    color = StarlinkCyan
                )
                SpatialPillButton(
                    text = "بازنشانی پیش‌فرض",
                    icon = Icons.Default.RestartAlt,
                    accentColor = StarlinkAmber,
                    filled = false,
                    contentColor = StarlinkAmber,
                    onClick = {
                        ScoringConfigManager.resetDefaults(context)
                        Toast.makeText(context, "امتیازها به حالت پیش‌فرض بازگشت", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }

        // 5. SpaceX Active OUIs Spatial Card
        SpatialSettingsCard(
            title = "پیشوندهای مک‌آدرس SpaceX (OUIs)",
            icon = Icons.Default.Router
        ) {
            Text(
                text = "پیشوندهای فعال سخت‌افزاری SpaceX که در شناسایی استفاده می‌شوند:",
                color = StarlinkTextSecondary,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(10.dp))

            val ouis = StarlinkScorer.DEFAULT_SPACEX_OUIS.toList()
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ouis.chunked(3).forEach { rowOuis ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowOuis.forEach { oui ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SpatialGlassInner)
                                    .border(0.7.dp, StarlinkCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = oui,
                                    color = StarlinkCyan,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. About & Version Info Spatial Card
        SpatialSettingsCard(
            title = "درباره و شناسه پکیج",
            icon = Icons.Default.Info
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "com.starlinks.scanner",
                    color = StarlinkTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                SpatialPillBadge(text = "v1.1.4 Spatial UI", color = StarlinkGreen)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "نسخه Spatial UI اپلیکیشن Starlink Scanner با رابط شیشه‌ای چندلایه، رادار هولوگرافیک مجاورت، ماژول پایش اسکن توربو و کلاینت داخلی اشکال‌زدایی بی‌سیم (ADB / UID 2000).",
                color = StarlinkTextSecondary,
                fontSize = 11.sp,
                lineHeight = 17.sp
            )
        }

        Spacer(modifier = Modifier.height(104.dp))
    }
}

@Composable
fun SpatialSettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    SpatialGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(StarlinkCyan.copy(alpha = 0.16f))
                    .border(0.7.dp, StarlinkCyan.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = StarlinkCyan, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(title, color = StarlinkCyan, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        content()
    }
}

@Composable
private fun SpatialWeightSliderRow(
    label: String,
    value: Int,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = StarlinkTextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            SpatialPillBadge(
                text = "$value pt",
                color = if (value > 0) StarlinkCyan else Color(0xFF64748B)
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange((it / 5f).roundToInt() * 5) },
            valueRange = range,
            steps = ((range.endInclusive - range.start) / 5f).toInt() - 1
        )
    }
}
