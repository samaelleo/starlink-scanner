package com.starlinks.scanner.ui.screens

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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.starlinks.scanner.service.ShellStatusHelper
import com.starlinks.scanner.ui.components.SpatialDialogContainer
import com.starlinks.scanner.ui.components.SpatialGlassCard
import com.starlinks.scanner.ui.components.SpatialPillBadge
import com.starlinks.scanner.ui.components.SpatialPillButton
import com.starlinks.scanner.ui.theme.*

@Composable
fun TurboGuideDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SpatialDialogContainer(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.88f)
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
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            tint = StarlinkCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "راهنمای فعال‌سازی اسکن توربو",
                        color = StarlinkTextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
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

            Text(
                text = "اندروید به صورت پیش‌فرض سرعت اسکن وای‌فای را به ۴ بار در هر ۲ دقیقه محدود می‌کند. با انجام یکی از روش‌های زیر، این محدودیت برداشته شده و امواج استارلینک هر ۱ ثانیه دریافت می‌شوند:",
                color = StarlinkTextSecondary,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(top = 10.dp, bottom = 12.dp)
            )

            HorizontalDivider(color = Color.White.copy(alpha = 0.10f), thickness = 0.7.dp)

            // Scrollable Content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GuideMethodCard(
                    methodNumber = "روش ۱ (سریع‌ترین - بدون نیاز به کامپیوتر)",
                    badge = "پیشنهادی ⭐",
                    badgeColor = StarlinkGreen,
                    icon = Icons.Default.SettingsSuggest,
                    steps = listOf(
                        "۱. وارد «تنظیمات گوشی» (Settings) شوید.",
                        "۲. به بخش «درباره تلفن» (About Phone) رفته و ۷ مرتبه روی «شماره ساخت» (Build Number) ضربه بزنید تا Developer Options فعال شود.",
                        "۳. وارد «گزینه‌های توسعه‌دهنده» (Developer Options) شوید.",
                        "۴. گزینه «کاهش سرعت اسکن Wi-Fi» (Wi-Fi scan throttling) را خاموش (Disable) کنید."
                    ),
                    actionButtonText = "🚀 رفتن مستقیم به Developer Options",
                    onAction = { ShellStatusHelper.openDeveloperOptions(context) }
                )

                GuideMethodCard(
                    methodNumber = "روش ۲ (اشکال‌زدایی بی‌سیم و Shizuku - UID 2000)",
                    badge = "بی‌سیم 📶",
                    badgeColor = StarlinkCyan,
                    icon = Icons.Default.Sensors,
                    steps = listOf(
                        "۱. در اندروید ۱۱ و بالاتر، در منوی Developer Options گزینه «اشکال‌زدایی بی‌سیم» (Wireless Debugging) را فعال کنید.",
                        "۲. اپلیکیشن رایگان Shizuku را نصب کرده و آن را با کد جفت‌سازی (Pairing Code) راه‌اندازی کنید.",
                        "۳. با اجرای Shizuku، دسترسی کامل کاربر shell (شناسه UID 2000) در پس‌زمینه برقرار می‌شود و اپلیکیشن محدودیت را خودکار خنثی می‌کند."
                    )
                )

                GuideMethodCard(
                    methodNumber = "روش ۳ (دستور تک‌خطی ADB با کابل یا لپ‌تاپ)",
                    badge = "ADB 💻",
                    badgeColor = StarlinkAmber,
                    icon = Icons.Default.Terminal,
                    steps = listOf(
                        "گوشی را با کابل به کامپیوتر متصل کرده و دستور زیر را اجرا کنید:"
                    ),
                    codeSnippet = ShellStatusHelper.ADB_CMD_DISABLE_THROTTLE,
                    actionButtonText = "📋 کپی دستور ADB",
                    onAction = {
                        ShellStatusHelper.copyToClipboard(
                            context,
                            "ADB Command",
                            ShellStatusHelper.ADB_CMD_DISABLE_THROTTLE
                        )
                    }
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            SpatialPillButton(
                text = "متوجه شدم و بررسی وضعیت",
                accentColor = StarlinkCyan,
                filled = true,
                contentColor = Color(0xFF04121A),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun GuideMethodCard(
    methodNumber: String,
    badge: String,
    badgeColor: Color,
    icon: ImageVector,
    steps: List<String>,
    codeSnippet: String? = null,
    actionButtonText: String? = null,
    onAction: (() -> Unit)? = null
) {
    SpatialGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        accentColor = badgeColor,
        contentPadding = PaddingValues(14.dp)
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
                Icon(icon, contentDescription = null, tint = badgeColor, modifier = Modifier.size(19.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = methodNumber,
                    color = StarlinkTextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            SpatialPillBadge(text = badge, color = badgeColor)
        }

        Spacer(modifier = Modifier.height(8.dp))

        steps.forEach { step ->
            Text(
                text = step,
                color = StarlinkTextSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }

        if (codeSnippet != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xB8040812))
                    .border(0.7.dp, SpatialRimMid, RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                Text(
                    text = codeSnippet,
                    color = StarlinkCyan,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (actionButtonText != null && onAction != null) {
            Spacer(modifier = Modifier.height(10.dp))
            SpatialPillButton(
                text = actionButtonText,
                accentColor = StarlinkCyan,
                filled = false,
                contentColor = StarlinkCyan,
                onClick = onAction,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
