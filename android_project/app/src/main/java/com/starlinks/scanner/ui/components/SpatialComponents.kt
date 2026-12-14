package com.starlinks.scanner.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.starlinks.scanner.ui.theme.*

/**
 * Full-screen Spatial ambient canvas with deep space gradient and breathing aurora light orbs.
 */
@Composable
fun SpatialBackdrop(
    isScanning: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "SpatialAmbient")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isScanning) 2600 else 5500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambientPulse"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        SpatialVoidBg,
                        SpatialDeepBg,
                        Color(0xFF060B18)
                    )
                )
            )
    ) {
        // Ambient radial light orbs behind glass layers
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Top-right cyan/aurora glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (isScanning) StarlinkCyan else SpatialAuroraTeal).copy(alpha = if (isScanning) 0.24f else 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.85f, h * 0.10f),
                    radius = w * 0.72f * pulse
                ),
                radius = w * 0.72f * pulse,
                center = Offset(w * 0.85f, h * 0.10f)
            )

            // Mid-left deep nebula indigo glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SpatialNebulaIndigo.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.12f, h * 0.48f),
                    radius = w * 0.68f
                ),
                radius = w * 0.68f,
                center = Offset(w * 0.12f, h * 0.48f)
            )

            // Bottom emerald/cyan horizon glow behind floating dock
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (isScanning) StarlinkGreen else StarlinkCyan).copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.55f, h * 0.94f),
                    radius = w * 0.65f * pulse
                ),
                radius = w * 0.65f * pulse,
                center = Offset(w * 0.55f, h * 0.94f)
            )
        }

        content()
    }
}

/**
 * Translucent Spatial Glass surface with top-lit specular hairline border and ambient depth shadow.
 */
@Composable
fun SpatialGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    accentColor: Color? = null,
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape: Shape = RoundedCornerShape(cornerRadius)

    val fillBrush = if (accentColor != null) {
        Brush.verticalGradient(
            colors = listOf(
                accentColor.copy(alpha = if (elevated) 0.20f else 0.14f),
                SpatialGlassFillBottom
            )
        )
    } else if (elevated) {
        Brush.verticalGradient(
            colors = listOf(SpatialGlassElevatedTop, SpatialGlassElevatedBottom)
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(SpatialGlassFillTop, SpatialGlassFillBottom)
        )
    }

    val rimBrush = if (accentColor != null) {
        Brush.linearGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.72f),
                SpatialRimMid,
                accentColor.copy(alpha = 0.24f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                SpatialRimBright,
                SpatialRimMid,
                SpatialRimSubtle
            )
        )
    }

    val shadowColor = accentColor ?: Color.Black

    Box(
        modifier = modifier
            .shadow(
                elevation = if (elevated) 14.dp else 8.dp,
                shape = shape,
                ambientColor = shadowColor.copy(alpha = 0.35f),
                spotColor = shadowColor.copy(alpha = 0.45f)
            )
            .clip(shape)
            .background(fillBrush)
            .border(width = 1.dp, brush = rimBrush, shape = shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Frosted glass pill badge for scores, confidence, and status indicators.
 */
@Composable
fun SpatialPillBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f))
            .border(
                width = 0.8.dp,
                brush = Brush.linearGradient(
                    listOf(color.copy(alpha = 0.65f), color.copy(alpha = 0.18f))
                ),
                shape = CircleShape
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/**
 * Luminous Spatial Pill Button with specular top rim and optional active glow.
 */
@Composable
fun SpatialPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentColor: Color = StarlinkCyan,
    filled: Boolean = true,
    enabled: Boolean = true,
    contentColor: Color = if (filled) Color(0xFF04121A) else StarlinkTextPrimary
) {
    val bgBrush = if (filled) {
        Brush.horizontalGradient(
            colors = listOf(
                accentColor.copy(alpha = if (enabled) 0.95f else 0.4f),
                accentColor.copy(alpha = if (enabled) 0.78f else 0.3f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.12f),
                Color.White.copy(alpha = 0.05f)
            )
        )
    }

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            if (filled) Color.White.copy(alpha = 0.55f) else accentColor.copy(alpha = 0.50f),
            Color.White.copy(alpha = 0.12f)
        )
    )

    Row(
        modifier = modifier
            .shadow(
                elevation = if (filled && enabled) 12.dp else 4.dp,
                shape = CircleShape,
                ambientColor = accentColor.copy(alpha = 0.45f),
                spotColor = accentColor.copy(alpha = 0.55f)
            )
            .clip(CircleShape)
            .background(bgBrush)
            .border(width = 1.dp, brush = borderBrush, shape = CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            color = contentColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/**
 * Spatial Screen Header with glowing glass icon medallion.
 */
@Composable
fun SpatialScreenHeader(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    accentColor: Color = StarlinkCyan,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .shadow(
                        elevation = 10.dp,
                        shape = CircleShape,
                        ambientColor = accentColor.copy(alpha = 0.45f),
                        spotColor = accentColor.copy(alpha = 0.55f)
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(accentColor.copy(alpha = 0.30f), SpatialGlassFillBottom)
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(listOf(accentColor.copy(alpha = 0.7f), SpatialRimSubtle)),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Text(
                    text = title,
                    color = StarlinkTextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        color = StarlinkTextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }

        if (trailing != null) {
            trailing()
        }
    }
}

/**
 * Floating Spatial Modal Container for dialogs (ADB Connect, Turbo Guide).
 */
@Composable
fun SpatialDialogContainer(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = modifier
            .shadow(
                elevation = 24.dp,
                shape = shape,
                ambientColor = StarlinkCyan.copy(alpha = 0.35f),
                spotColor = StarlinkCyan.copy(alpha = 0.45f)
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xF0111B33),
                        Color(0xF5070D1D)
                    )
                )
            )
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        StarlinkCyan.copy(alpha = 0.65f),
                        SpatialRimMid,
                        Color.White.copy(alpha = 0.12f)
                    )
                ),
                shape = shape
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            content = content
        )
    }
}
