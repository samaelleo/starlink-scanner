package com.starlinks.scanner.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.starlinks.scanner.data.local.ScoringConfigManager
import com.starlinks.scanner.data.model.WifiNetwork
import com.starlinks.scanner.scanner.WifiDistanceEstimator
import com.starlinks.scanner.ui.components.SpatialGlassCard
import com.starlinks.scanner.ui.components.SpatialPillBadge
import com.starlinks.scanner.ui.components.SpatialScreenHeader
import com.starlinks.scanner.ui.theme.*
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ProximityScreen(networks: List<WifiNetwork>) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    var selectedBssid by remember { mutableStateOf<String?>(null) }
    var basePressure by remember { mutableStateOf<Float?>(null) }
    var currentPressure by remember { mutableStateOf<Float?>(null) }

    // Barometer Listener
    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val baro = sm.getDefaultSensor(Sensor.TYPE_PRESSURE)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event?.values?.firstOrNull()?.let { p ->
                    if (basePressure == null) basePressure = p
                    currentPressure = p
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (baro != null) {
            sm.registerListener(listener, baro, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose {
            sm.unregisterListener(listener)
        }
    }

    val scoringConfig by ScoringConfigManager.config.collectAsState()
    val minScoreThreshold = scoringConfig.minScore

    val selectedNetwork = remember(networks, selectedBssid, minScoreThreshold) {
        networks.find { it.bssid == selectedBssid }
            ?: networks.firstOrNull { it.score >= minScoreThreshold }
            ?: networks.firstOrNull()
    }

    // Rotating Radar Sweep & Blip Pulse
    val infiniteTransition = rememberInfiniteTransition(label = "SpatialRadar")
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweepAngle"
    )
    val blipPulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "blipPulse"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SpatialScreenHeader(
            title = "رادار فضایی مجاورت",
            subtitle = "تخمین فاصله و ارتفاع بر اساس قدرت سیگنال و فشارسنج",
            icon = Icons.Default.Radar,
            accentColor = StarlinkCyan,
            trailing = {
                SpatialPillBadge(
                    text = "${networks.size} سیگنال",
                    color = StarlinkCyan
                )
            }
        )

        // Interactive Target Selector Pills
        if (networks.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(networks.take(8), key = { it.bssid }) { net ->
                    val isSelected = net.bssid == selectedNetwork?.bssid
                    val isStarlink = net.score >= minScoreThreshold
                    val pillAccent = if (isStarlink) StarlinkCyan else StarlinkGreen

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (isSelected) pillAccent.copy(alpha = 0.24f)
                                else Color.White.copy(alpha = 0.06f)
                            )
                            .border(
                                width = if (isSelected) 1.dp else 0.7.dp,
                                color = if (isSelected) pillAccent.copy(alpha = 0.85f) else SpatialRimMid,
                                shape = CircleShape
                            )
                            .clickable { selectedBssid = net.bssid }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isStarlink) "🛰 ${net.ssid}" else net.ssid,
                            color = if (isSelected) pillAccent else StarlinkTextSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Holographic Spatial Radar Glass Dome
        Box(
            modifier = Modifier
                .size(274.dp)
                .shadow(
                    elevation = 24.dp,
                    shape = CircleShape,
                    ambientColor = StarlinkCyan.copy(alpha = 0.40f),
                    spotColor = StarlinkCyan.copy(alpha = 0.50f)
                )
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xB80D1B36),
                            Color(0xE0050B18)
                        )
                    )
                )
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            StarlinkCyan.copy(alpha = 0.75f),
                            SpatialRimBright,
                            StarlinkCyan.copy(alpha = 0.25f)
                        )
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.width / 2f

                // Concentric glass sonar rings
                for (step in 1..4) {
                    val r = radius * (step / 4f)
                    drawCircle(
                        color = StarlinkCyan.copy(alpha = if (step == 4) 0.28f else 0.14f),
                        radius = r,
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                // Subtle crosshairs
                drawLine(
                    color = StarlinkCyan.copy(alpha = 0.14f),
                    start = Offset(center.x, 0f),
                    end = Offset(center.x, size.height),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = StarlinkCyan.copy(alpha = 0.14f),
                    start = Offset(0f, center.y),
                    end = Offset(size.width, center.y),
                    strokeWidth = 1.dp.toPx()
                )

                // Holographic rotating sweep gradient cone
                rotate(degrees = sweepAngle, pivot = center) {
                    drawCircle(
                        brush = Brush.sweepGradient(
                            0.0f to Color.Transparent,
                            0.74f to Color.Transparent,
                            0.94f to StarlinkCyan.copy(alpha = 0.22f),
                            1.0f to StarlinkCyan.copy(alpha = 0.55f),
                            center = center
                        ),
                        radius = radius,
                        center = center
                    )
                    // Leading edge beam
                    drawLine(
                        color = StarlinkCyan.copy(alpha = 0.9f),
                        start = center,
                        end = Offset(center.x + radius, center.y),
                        strokeWidth = 2.dp.toPx()
                    )
                }

                // Center user emitter dot
                drawCircle(
                    color = StarlinkCyan.copy(alpha = 0.25f),
                    radius = 9.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = StarlinkCyan,
                    radius = 3.5.dp.toPx(),
                    center = center
                )

                // Signal blips with soft spatial glow
                networks.take(12).forEach { net ->
                    val distFraction = (net.estimatedDistanceMeters / 50.0).coerceIn(0.14, 0.92).toFloat()
                    val blipAngle = Math.toRadians(((net.bssid.hashCode() % 360) + 360) % 360.0)
                    val bx = center.x + (radius * distFraction) * cos(blipAngle).toFloat()
                    val by = center.y + (radius * distFraction) * sin(blipAngle).toFloat()
                    val blipPos = Offset(bx, by)

                    val isTarget = net.bssid == selectedNetwork?.bssid
                    val blipColor = when {
                        net.score >= minScoreThreshold -> StarlinkGreen
                        isTarget -> StarlinkCyan
                        else -> Color(0xFF94A3B8)
                    }

                    if (isTarget) {
                        drawCircle(
                            color = blipColor.copy(alpha = 0.22f),
                            radius = (7.dp.toPx() * blipPulse),
                            center = blipPos
                        )
                    }

                    drawCircle(
                        color = blipColor.copy(alpha = 0.35f),
                        radius = if (isTarget) 8.dp.toPx() else 5.5.dp.toPx(),
                        center = blipPos
                    )
                    drawCircle(
                        color = blipColor,
                        radius = if (isTarget) 5.dp.toPx() else 3.2.dp.toPx(),
                        center = blipPos
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Spatial Telemetry Card
        if (selectedNetwork != null) {
            val isStarlink = selectedNetwork.score >= minScoreThreshold
            SpatialGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                accentColor = if (isStarlink) StarlinkGreen else StarlinkCyan,
                elevated = true,
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isStarlink) "🛰 ${selectedNetwork.ssid}" else selectedNetwork.ssid,
                            color = StarlinkTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = selectedNetwork.bssid,
                            color = StarlinkTextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    SpatialPillBadge(
                        text = "${selectedNetwork.score}% ${selectedNetwork.confidence.name}",
                        color = Color(selectedNetwork.confidence.colorHex)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Hero Distance Display
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "~${selectedNetwork.estimatedDistanceMeters} متر",
                        color = StarlinkGreen,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "محدوده تخمینی: ${selectedNetwork.distanceMin} تا ${selectedNetwork.distanceMax} متر",
                        color = StarlinkTextSecondary,
                        fontSize = 12.sp
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Bottom Telemetry Sub-Pills (Signal & Barometer Height)
                val diff = (currentPressure ?: 0f) - (basePressure ?: 0f)
                val floorEst = WifiDistanceEstimator.estimateHeightDifference(diff)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SpatialGlassInner)
                            .border(0.7.dp, SpatialRimSubtle, RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.SignalCellularAlt,
                            contentDescription = null,
                            tint = StarlinkCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text("قدرت سیگنال", color = StarlinkTextSecondary, fontSize = 10.sp)
                            Text(
                                "${selectedNetwork.signalStrength} dBm",
                                color = StarlinkTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SpatialGlassInner)
                            .border(0.7.dp, SpatialRimSubtle, RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Height,
                            contentDescription = null,
                            tint = StarlinkGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text("اختلاف ارتفاع", color = StarlinkTextSecondary, fontSize = 10.sp)
                            Text(
                                floorEst,
                                color = StarlinkCyan,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        } else {
            SpatialGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(20.dp)
            ) {
                Text(
                    text = "هنوز سیگنالی برای ردیابی دریافت نشده است. از تب اسکنر، اسکن زنده را فعال کنید.",
                    color = StarlinkTextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(106.dp))
    }
}
