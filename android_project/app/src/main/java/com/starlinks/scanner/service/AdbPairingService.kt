package com.starlinks.scanner.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import com.starlinks.scanner.MainActivity
import io.github.muntashirakon.adb.android.AdbMdns
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shizuku-style Foreground Service for Android 11+ Wireless Debugging Pairing:
 * - Listens for _adb-tls-pairing._tcp via mDNS so the pairing port is discovered automatically.
 * - Posts a Direct Reply notification (RemoteInput) so users on Redmi/Xiaomi/HyperOS can enter
 *   the 6-digit pairing code directly from the notification shade without leaving Settings.
 */
class AdbPairingService : Service() {

    companion object {
        private const val TAG = "AdbPairingService"
        private const val CHANNEL_ID = "starlink_adb_pairing"
        private const val NOTIF_ID = 2005
        private const val RESULT_NOTIF_ID = 2006

        const val ACTION_START = "com.starlinks.scanner.action.START_PAIRING"
        const val ACTION_STOP = "com.starlinks.scanner.action.STOP_PAIRING"
        const val ACTION_REPLY = "com.starlinks.scanner.action.PAIRING_REPLY"
        const val KEY_PAIRING_CODE = "key_pairing_code"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _discoveredPort = MutableStateFlow<Int?>(null)
        val discoveredPort: StateFlow<Int?> = _discoveredPort.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, AdbPairingService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, AdbPairingService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private var adbMdns: AdbMdns? = null
    @Volatile
    private var currentHost: String = "127.0.0.1"
    @Volatile
    private var currentPort: Int = -1

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopPairingService()
                return START_NOT_STICKY
            }
            ACTION_REPLY -> {
                handleNotificationReply(intent)
                return START_NOT_STICKY
            }
            else -> {
                startPairingDiscovery()
                return START_NOT_STICKY
            }
        }
    }

    private fun startPairingDiscovery() {
        _isRunning.value = true
        _discoveredPort.value = null
        currentPort = -1
        currentHost = "127.0.0.1"

        val notif = buildSearchingNotification()
        startForegroundCompat(notif)

        stopMdns()
        try {
            adbMdns = AdbMdns(this, AdbMdns.SERVICE_TYPE_TLS_PAIRING) { hostAddress, port ->
                if (hostAddress != null && port > 0) {
                    val resolvedHost = hostAddress.hostAddress ?: "127.0.0.1"
                    currentHost = resolvedHost
                    currentPort = port
                    _discoveredPort.value = port
                    Log.d(TAG, "Discovered ADB pairing service: $resolvedHost:$port")
                    updateNotification(buildReplyReadyNotification(resolvedHost, port))
                }
            }
            adbMdns?.start()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start mDNS pairing discovery", e)
        }
    }

    private fun handleNotificationReply(intent: Intent) {
        val remoteInput = RemoteInput.getResultsFromIntent(intent)
        val rawInput = remoteInput?.getCharSequence(KEY_PAIRING_CODE)?.toString()?.trim() ?: ""

        if (rawInput.isBlank()) {
            updateNotification(buildErrorNotification("کدی وارد نشد. دوباره تلاش کنید."))
            return
        }

        // Support either "708577" (when mDNS found port) or "42379:708577" / "42379 708577" (manual fallback)
        var targetHost = currentHost
        var targetPort = currentPort
        var code = rawInput

        val parts = rawInput.split(":", " ", "-", limit = 2).map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size == 2) {
            val p = parts[0].filter { it.isDigit() }.toIntOrNull()
            val c = parts[1].filter { it.isDigit() }
            if (p != null && p in 1..65535 && c.length == 6) {
                targetPort = p
                code = c
            }
        } else {
            code = rawInput.filter { it.isDigit() }
        }

        if (code.length != 6) {
            updateNotification(
                buildErrorNotification("کد جفت‌سازی باید دقیقاً ۶ رقم باشد (یا به فرمت پورت:کد).")
            )
            return
        }

        if (targetPort <= 0) {
            updateNotification(
                buildErrorNotification("پورت هنوز خودکار پیدا نشده؛ لطفاً به فرمت «پورت:کد» وارد کنید (مثلاً 42379:$code).")
            )
            return
        }

        updateNotification(buildProgressNotification("در حال جفت‌سازی با $targetHost:$targetPort..."))

        AdbConnectionManager.pairDevice(
            context = applicationContext,
            host = targetHost,
            pairingPort = targetPort,
            pairingCode = code
        ) { success ->
            if (success) {
                postResultNotification(
                    title = "✅ جفت‌سازی با موفقیت انجام شد!",
                    message = "در حال اتصال خودکار و فعال‌سازی اسکن توربو..."
                )
                // Immediately auto-connect and run optimization commands!
                AdbConnectionManager.autoConnectAndOptimize(applicationContext) { connected ->
                    if (connected) {
                        postResultNotification(
                            title = "🚀 اسکن توربو (ADB) فعال شد!",
                            message = "جفت‌سازی و بهینه‌سازی با موفقیت انجام شد. می‌توانید به برنامه برگردید."
                        )
                    } else {
                        postResultNotification(
                            title = "✅ جفت‌سازی انجام شد!",
                            message = "برای تکمیل اتصال، به برنامه Starlink Scanner برگردید و روی «اتصال خودکار» بزنید."
                        )
                    }
                    stopPairingService()
                }
            } else {
                updateNotification(
                    buildErrorNotification("جفت‌سازی ناموفق بود. مطمئن شوید پنجره کد باز است و کد ۶ رقمی را دوباره بفرستید.")
                )
            }
        }
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "جفت‌سازی بی‌سیم ADB",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "اعلان وارد کردن کد ۶ رقمی اشکال‌زدایی بی‌سیم بدون خروج از تنظیمات"
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun createReplyAction(buttonLabel: String, hintLabel: String): NotificationCompat.Action {
        val remoteInput = RemoteInput.Builder(KEY_PAIRING_CODE)
            .setLabel(hintLabel)
            .build()

        val replyIntent = Intent(this, AdbPairingService::class.java).apply {
            action = ACTION_REPLY
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val replyPendingIntent = PendingIntent.getService(this, 101, replyIntent, flags)

        return NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_send,
            buttonLabel,
            replyPendingIntent
        ).addRemoteInput(remoteInput).build()
    }

    private fun createStopAction(): NotificationCompat.Action {
        val stopIntent = Intent(this, AdbPairingService::class.java).apply {
            action = ACTION_STOP
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val stopPendingIntent = PendingIntent.getService(this, 102, stopIntent, flags)
        return NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_close_clear_cancel,
            "توقف",
            stopPendingIntent
        ).build()
    }

    private fun buildSearchingNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("در انتظار پنجره کد جفت‌سازی (Pair)...")
            .setContentText("در Wireless Debugging روی «Pair device with pairing code» بزنید.")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "۱. در تنظیمات گوشی روی «Pair device with pairing code» بزنید.\n" +
                        "۲. پورت خودکار پیدا می‌شود؛ سپس کد ۶ رقمی را همینجا در نوتیفیکیشن بزنید (یا به فرمت پورت:کد وارد کنید)."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .addAction(createReplyAction("وارد کردن پورت:کد", "مثال: 42379:708577"))
            .addAction(createStopAction())
            .build()
    }

    private fun buildReplyReadyNotification(host: String, port: Int): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("✅ سرویس جفت‌سازی پیدا شد (پورت $port)")
            .setContentText("بدون بستن پنجره کد، روی «وارد کردن کد ۶ رقمی» بزنید.")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "سرویس جفت‌سازی روی $host:$port شناسایی شد!\n" +
                        "بدون خروج از صفحه تنظیمات، دکمه زیر را بزنید و کد ۶ رقمی را ارسال کنید."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .addAction(createReplyAction("🔑 وارد کردن کد ۶ رقمی", "کد ۶ رقمی (مثلاً 708577)"))
            .addAction(createStopAction())
            .build()
    }

    private fun buildProgressNotification(message: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("جفت‌سازی ADB...")
            .setContentText(message)
            .setProgress(0, 0, true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .build()
    }

    private fun buildErrorNotification(error: String): Notification {
        val label = if (currentPort > 0) "🔑 تلاش مجدد (پورت $currentPort)" else "وارد کردن پورت:کد"
        val hint = if (currentPort > 0) "کد ۶ رقمی (مثلاً 708577)" else "فرمت: پورت:کد (مثلاً 42379:708577)"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("❌ خطا در جفت‌سازی")
            .setContentText(error)
            .setStyle(NotificationCompat.BigTextStyle().bigText(error))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .addAction(createReplyAction(label, hint))
            .addAction(createStopAction())
            .build()
    }

    private fun postResultNotification(title: String, message: String) {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pi = PendingIntent.getActivity(this, 103, openIntent, flags)

        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(RESULT_NOTIF_ID, notif)
    }

    private fun updateNotification(notification: Notification) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, notification)
    }

    private fun stopMdns() {
        try {
            adbMdns?.stop()
        } catch (_: Exception) {
        }
        adbMdns = null
    }

    private fun stopPairingService() {
        stopMdns()
        _isRunning.value = false
        _discoveredPort.value = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    override fun onDestroy() {
        stopMdns()
        _isRunning.value = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
