package com.starlinks.scanner.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.starlinks.scanner.data.local.SavedStarlink
import com.starlinks.scanner.ui.components.SpatialGlassCard
import com.starlinks.scanner.ui.components.SpatialPillBadge
import com.starlinks.scanner.ui.components.SpatialPillButton
import com.starlinks.scanner.ui.components.SpatialScreenHeader
import com.starlinks.scanner.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun HistoryScreen(
    savedList: List<SavedStarlink>,
    onDelete: (Long) -> Unit,
    onClearAll: () -> Unit
) {
    val context = LocalContext.current
    val dateFormat = remember { SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        // Spatial Header
        SpatialScreenHeader(
            title = "تاریخچه کشف استارلینک",
            subtitle = "${savedList.size} مورد ثبت‌شده با موقعیت مکانی",
            icon = Icons.Default.History,
            accentColor = StarlinkCyan,
            trailing = {
                if (savedList.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(StarlinkRed.copy(alpha = 0.18f))
                            .border(0.8.dp, StarlinkRed.copy(alpha = 0.55f), CircleShape)
                            .clickable(onClick = onClearAll)
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = null,
                            tint = StarlinkRed,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("پاکسازی کل", fontSize = 11.sp, color = StarlinkRed, fontWeight = FontWeight.Bold)
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (savedList.isEmpty()) {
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
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = StarlinkCyan.copy(alpha = 0.7f),
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "هنوز روتر استارلینکی ثبت نشده است.\nبه محض شناسایی امواج، موقعیت GPS و اطلاعات آن به طور خودکار در اینجا ذخیره می‌شود.",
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
                items(savedList, key = { it.id }) { item ->
                    SpatialGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        accentColor = StarlinkCyan,
                        contentPadding = PaddingValues(15.dp)
                    ) {
                        // Row 1: Timestamp + SSID
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SpatialPillBadge(
                                text = dateFormat.format(Date(item.timestamp)),
                                color = StarlinkTextSecondary
                            )
                            Text(
                                text = "🛰 ${item.ssid}",
                                color = StarlinkCyan,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "BSSID: ${item.bssid}  •  سیگنال: ${item.signalStrength} dBm  •  کانال: ${item.channel}",
                            color = StarlinkTextSecondary,
                            fontSize = 11.5.sp
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        HorizontalDivider(color = Color.White.copy(alpha = 0.10f), thickness = 0.7.dp)

                        Spacer(modifier = Modifier.height(10.dp))

                        // Row 2: GPS Pill + Maps Pill Button + Delete Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (item.latitude != null && item.longitude != null) {
                                SpatialPillBadge(
                                    text = "${"%.5f".format(item.latitude)}, ${"%.5f".format(item.longitude)}",
                                    color = StarlinkGreen,
                                    icon = Icons.Default.LocationOn
                                )

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SpatialPillButton(
                                        text = "نقشه",
                                        icon = Icons.Default.Map,
                                        accentColor = StarlinkGreen,
                                        filled = false,
                                        contentColor = StarlinkGreen,
                                        onClick = {
                                            val uri = Uri.parse(
                                                "geo:${item.latitude},${item.longitude}?q=${item.latitude},${item.longitude}(${Uri.encode(item.ssid)})"
                                            )
                                            val mapIntent = Intent(Intent.ACTION_VIEW, uri)
                                            context.startActivity(mapIntent)
                                        }
                                    )

                                    Spacer(modifier = Modifier.width(6.dp))

                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(StarlinkRed.copy(alpha = 0.14f))
                                            .border(0.7.dp, StarlinkRed.copy(alpha = 0.4f), CircleShape)
                                            .clickable { onDelete(item.id) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "حذف",
                                            tint = StarlinkRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "📍 موقعیت: ثبت نشده",
                                    color = StarlinkTextSecondary,
                                    fontSize = 12.sp
                                )

                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(StarlinkRed.copy(alpha = 0.14f))
                                        .border(0.7.dp, StarlinkRed.copy(alpha = 0.4f), CircleShape)
                                        .clickable { onDelete(item.id) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "حذف",
                                        tint = StarlinkRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
