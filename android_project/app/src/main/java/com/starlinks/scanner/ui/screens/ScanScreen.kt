package com.starlinks.scanner.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.starlinks.scanner.data.local.ScoringConfigManager
import com.starlinks.scanner.data.model.WifiNetwork
import com.starlinks.scanner.service.ScanForegroundService
import com.starlinks.scanner.service.ShellStatusHelper
import com.starlinks.scanner.service.ThrottlingStatus
import com.starlinks.scanner.ui.components.SpatialGlassCard
import com.starlinks.scanner.ui.components.SpatialPillBadge
import com.starlinks.scanner.ui.components.SpatialPillButton
import com.starlinks.scanner.ui.components.SpatialScreenHeader
import com.starlinks.scanner.ui.theme.*

@Composable
fun ScanScreen(
    networks: List<WifiNetwork>,
    isScanning: Boolean,
    scanCount: Int,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onPinNetwork: (WifiNetwork) -> Unit
) {
    var starlinkOnly by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var showGuideDialog by remember { mutableStateOf(false) }
    var showAdbDialog by remember { mutableStateOf(false) }
    var throttlingStatus by remember { mutableStateOf(ShellStatusHelper.getScanThrottlingStatus(context)) }
    val isUsingAdbScan by ScanForegroundService.isUsingAdbScan.collectAsState()
    val scoringConfig by ScoringConfigManager.config.collectAsState()
    val minScoreThreshold = scoringConfig.minScore
    val maxPossibleScore = scoringConfig.maxPossibleScore

    if (showGuideDialog) {
        TurboGuideDialog(
            onDismiss = {
                showGuideDialog = false
                throttlingStatus = ShellStatusHelper.getScanThrottlingStatus(context)
            }
        )
    }

    if (showAdbDialog) {
        AdbConnectDialog(
            onDismiss = {
                showAdbDialog = false
                throttlingStatus = ShellStatusHelper.getScanThrottlingStatus(context)
            }
        )
    }

    val filtered = remember(networks, starlinkOnly, minScoreThreshold) {
        if (starlinkOnly) networks.filter { it.score >= minScoreThreshold } else networks
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        // 1. Spatial Header
        SpatialScreenHeader(
            title = "اسکنر استارلینک",
            subtitle = when {
                isScanning && isUsingAdbScan -> "در حال اسکن مستقیم از طریق ADB (بدون نیاز به Location)"
                isScanning -> "در حال پایش زنده امواج بی‌سیم..."
                else -> "آماده برای اسکن محیط"
            },
            icon = Icons.Default.SatelliteAlt,
            accentColor = if (isScanning) StarlinkGreen else StarlinkCyan,
            trailing = {
                SpatialPillBadge(
                    text = when {
                        isScanning && isUsingAdbScan -> "ADB LIVE ⚡"
                        isScanning -> "LIVE"
                        else -> "IDLE"
                    },
                    color = when {
                        isScanning && isUsingAdbScan -> StarlinkCyan
                        isScanning -> StarlinkGreen
                        else -> StarlinkTextSecondary
                    }
                )
            }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // 2. Spatial Glass Stats Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SpatialStatTile(
                label = "کل شبکه‌ها",
                value = networks.size.toString(),
                modifier = Modifier.weight(1f),
                accentColor = null
            )
            SpatialStatTile(
                label = "استارلینک",
                value = networks.count { it.score >= minScoreThreshold }.toString(),
                modifier = Modifier.weight(1f),
                valueColor = StarlinkCyan,
                accentColor = if (networks.any { it.score >= minScoreThreshold }) StarlinkCyan else null
            )
            SpatialStatTile(
                label = "اسکن #",
                value = scanCount.toString(),
                modifier = Modifier.weight(1f),
                valueColor = StarlinkGreen,
                accentColor = null
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 3. Spatial Glass Turbo / ADB Status Pill Banner
        val turboEnabled = throttlingStatus == ThrottlingStatus.DISABLED
        val turboColor = if (turboEnabled) StarlinkGreen else StarlinkAmber
        SpatialGlassCard(
            cornerRadius = 16.dp,
            accentColor = turboColor,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
            onClick = { showAdbDialog = true }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = turboColor,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (turboEnabled)
                            "اسکن توربو فعال است (بی‌وقفه)"
                        else
                            "اسکن استاندارد (محدود به ۴ اسکن/۲دقیقه)",
                        color = turboColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                SpatialPillBadge(text = "اتصال ADB ⚡", color = StarlinkCyan)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 4. Spatial Floating Control Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SpatialPillButton(
                text = if (isScanning) "توقف اسکن" else "شروع اسکن زنده",
                icon = if (isScanning) Icons.Default.Stop else Icons.Default.PlayArrow,
                accentColor = if (isScanning) StarlinkRed else StarlinkGreen,
                filled = true,
                contentColor = if (isScanning) Color.White else Color(0xFF041C14),
                onClick = { if (isScanning) onStopScan() else onStartScan() }
            )

            // Spatial Glass Filter Toggle Pill
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (starlinkOnly) StarlinkCyan.copy(alpha = 0.22f)
                        else Color.White.copy(alpha = 0.07f)
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            if (starlinkOnly) listOf(StarlinkCyan.copy(alpha = 0.8f), StarlinkCyan.copy(alpha = 0.25f))
                            else listOf(SpatialRimBright, SpatialRimSubtle)
                        ),
                        shape = CircleShape
                    )
                    .clickable { starlinkOnly = !starlinkOnly }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.FilterList,
                    contentDescription = null,
                    tint = if (starlinkOnly) StarlinkCyan else StarlinkTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "فقط استارلینک",
                    color = if (starlinkOnly) StarlinkCyan else StarlinkTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (starlinkOnly) FontWeight.Bold else FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 5. Network Cards List
        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 96.dp),
                contentAlignment = Alignment.Center
            ) {
                SpatialGlassCard(
                    cornerRadius = 24.dp,
                    contentPadding = PaddingValues(24.dp),
                    modifier = Modifier.fillMaxWidth(0.9f)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Wifi,
                            contentDescription = null,
                            tint = StarlinkCyan.copy(alpha = 0.7f),
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (networks.isEmpty())
                                "دکمه «شروع اسکن زنده» را برای دریافت امواج لمس کنید."
                            else
                                "هیچ شبکه استارلینکی با فیلتر فعلی یافت نشد.",
                            color = StarlinkTextSecondary,
                            fontSize = 13.sp,
                            lineHeight = 20.sp
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 2.dp, bottom = 106.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.bssid }) { net ->
                    ExpandableNetworkCard(
                        net = net,
                        minScoreThreshold = minScoreThreshold,
                        maxPossibleScore = maxPossibleScore,
                        onPin = { onPinNetwork(net) }
                    )
                }
            }
        }
    }
}

@Composable
fun SpatialStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = StarlinkTextPrimary,
    accentColor: Color? = null
) {
    SpatialGlassCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        accentColor = accentColor,
        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 6.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                color = StarlinkTextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = value,
                color = valueColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ExpandableNetworkCard(
    net: WifiNetwork,
    minScoreThreshold: Int = 40,
    maxPossibleScore: Int = 135,
    onPin: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val isStarlink = net.score >= minScoreThreshold
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "arrowRotation"
    )

    SpatialGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessLow
                )
            ),
        cornerRadius = 22.dp,
        accentColor = if (isStarlink) StarlinkCyan else null,
        elevated = expanded || isStarlink,
        onClick = { expanded = !expanded },
        contentPadding = PaddingValues(15.dp)
    ) {
        // Header Row: Score Pill + SSID + Expand Chevron
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val badgeColor = Color(net.confidence.colorHex)
            SpatialPillBadge(
                text = "${net.score}% ${net.confidence.name}",
                color = badgeColor
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp)
            ) {
                Text(
                    text = if (isStarlink) "🛰 ${net.ssid}" else net.ssid,
                    color = if (isStarlink) StarlinkCyan else StarlinkTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = if (expanded) "بستن جزئیات" else "مشاهده تفکیک امتیاز",
                        tint = StarlinkTextSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(arrowRotation)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Specs Row
        Text(
            text = "BSSID: ${net.bssid}  •  CH ${net.channel}  •  ${net.frequency} MHz",
            color = StarlinkTextSecondary,
            fontSize = 11.5.sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Glowing Spatial Signal Bar
        val signalFraction = ((net.signalStrength + 100) / 70f).coerceIn(0.05f, 1f)
        val barColor = if (isStarlink) StarlinkCyan else StarlinkGreen
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(7.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(signalFraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(barColor.copy(alpha = 0.65f), barColor)
                            )
                        )
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "${net.signalStrength} dBm",
                color = barColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Footer: Distance + Spatial Pin Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "فاصله تقریبی: ~${net.estimatedDistanceMeters} متر",
                color = StarlinkTextSecondary,
                fontSize = 12.sp
            )

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.09f))
                    .border(0.8.dp, SpatialRimMid, CircleShape)
                    .clickable(onClick = onPin)
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (net.isPinned) "حذف نشان" else "📌 نشان کردن",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = StarlinkTextPrimary
                )
            }
        }

        // EXPANDABLE SPATIAL BREAKDOWN ACCORDION
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            ) {
                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.12f),
                    thickness = 0.8.dp,
                    modifier = Modifier.padding(bottom = 10.dp)
                )

                // Breakdown Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "تفکیک پارامترهای امتیازی (Breakdown)",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = StarlinkCyan
                    )
                    SpatialPillBadge(
                        text = "مجموع: ${net.score} / $maxPossibleScore",
                        color = if (isStarlink) StarlinkGreen else StarlinkTextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (net.factors.isEmpty()) {
                    Text(
                        text = "اطلاعات تفکیکی برای این اسکن موجود نیست.",
                        color = StarlinkTextSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        net.factors.forEach { factor ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (factor.matched) StarlinkCyan.copy(alpha = 0.10f)
                                        else SpatialGlassInner
                                    )
                                    .border(
                                        width = 0.7.dp,
                                        color = if (factor.matched) StarlinkCyan.copy(alpha = 0.45f)
                                        else Color.White.copy(alpha = 0.06f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (factor.matched) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Matched",
                                            tint = StarlinkGreen,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Cancel,
                                            contentDescription = "Not matched",
                                            tint = Color(0xFF64748B),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = factor.name,
                                        fontSize = 12.sp,
                                        color = if (factor.matched) StarlinkTextPrimary else StarlinkTextSecondary,
                                        fontWeight = if (factor.matched) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }

                                SpatialPillBadge(
                                    text = "${factor.points}/${factor.maxPoints} pt",
                                    color = if (factor.matched) StarlinkGreen else Color(0xFF64748B)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
