package com.starlinks.scanner.service

import android.content.Context
import android.os.Build
import android.sun.misc.BASE64Encoder
import android.sun.security.provider.X509Factory
import android.sun.security.x509.AlgorithmId
import android.sun.security.x509.CertificateAlgorithmId
import android.sun.security.x509.CertificateExtensions
import android.sun.security.x509.CertificateIssuerName
import android.sun.security.x509.CertificateSerialNumber
import android.sun.security.x509.CertificateSubjectName
import android.sun.security.x509.CertificateValidity
import android.sun.security.x509.CertificateVersion
import android.sun.security.x509.CertificateX509Key
import android.sun.security.x509.KeyIdentifier
import android.sun.security.x509.PrivateKeyUsageExtension
import android.sun.security.x509.SubjectKeyIdentifierExtension
import android.sun.security.x509.X500Name
import android.sun.security.x509.X509CertImpl
import android.sun.security.x509.X509CertInfo
import android.util.Log
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import io.github.muntashirakon.adb.AdbPairingRequiredException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Random
import java.util.concurrent.TimeUnit

sealed class AdbConnectionState {
    object Disconnected : AdbConnectionState()
    object Connecting : AdbConnectionState()
    object Pairing : AdbConnectionState()
    data class Paired(val host: String, val port: Int) : AdbConnectionState()
    data class Connected(val host: String, val port: Int) : AdbConnectionState()
    data class Error(val message: String) : AdbConnectionState()
}

data class AdbScanResult(
    val bssid: String,
    val frequency: Int,
    val level: Int,
    val ssid: String,
    val capabilities: String
)

/**
 * Concrete AbsAdbConnectionManager supporting Android 11+ Wireless Debugging (TLS 1.3 STLS & SPAKE2 Pairing).
 */
private class StarlinkAdbManager(context: Context) : AbsAdbConnectionManager() {
    private val mPrivateKey: PrivateKey
    private val mCertificate: Certificate

    init {
        setApi(Build.VERSION.SDK_INT)
        setTimeout(10, TimeUnit.SECONDS)

        var loadedKey = readPrivateKeyFromFile(context)
        var loadedCert = readCertificateFromFile(context)

        if (loadedKey == null || loadedCert == null) {
            val keyPairGenerator = KeyPairGenerator.getInstance("RSA")
            keyPairGenerator.initialize(2048, SecureRandom())
            val keyPair = keyPairGenerator.generateKeyPair()
            val publicKey = keyPair.public
            val privateKey = keyPair.private

            val subject = "CN=StarlinkScanner"
            val algorithmName = "SHA512withRSA"
            val notBefore = Date()
            val notAfter = Date(System.currentTimeMillis() + 10L * 365 * 24 * 60 * 60 * 1000)

            val extensions = CertificateExtensions()
            extensions.set(
                "SubjectKeyIdentifier",
                SubjectKeyIdentifierExtension(KeyIdentifier(publicKey).identifier)
            )
            extensions.set(
                "PrivateKeyUsage",
                PrivateKeyUsageExtension(notBefore, notAfter)
            )

            val x500Name = X500Name(subject)
            val certInfo = X509CertInfo()
            certInfo.set("version", CertificateVersion(2))
            certInfo.set("serialNumber", CertificateSerialNumber(Random().nextInt() and Int.MAX_VALUE))
            certInfo.set("algorithmID", CertificateAlgorithmId(AlgorithmId.get(algorithmName)))
            certInfo.set("subject", CertificateSubjectName(x500Name))
            certInfo.set("key", CertificateX509Key(publicKey))
            certInfo.set("validity", CertificateValidity(notBefore, notAfter))
            certInfo.set("issuer", CertificateIssuerName(x500Name))
            certInfo.set("extensions", extensions)

            val certImpl = X509CertImpl(certInfo)
            certImpl.sign(privateKey, algorithmName)

            loadedKey = privateKey
            loadedCert = certImpl

            writePrivateKeyToFile(context, privateKey)
            writeCertificateToFile(context, certImpl)
        }

        mPrivateKey = loadedKey!!
        mCertificate = loadedCert!!
    }

    override fun getPrivateKey(): PrivateKey = mPrivateKey

    override fun getCertificate(): Certificate = mCertificate

    override fun getDeviceName(): String = "StarlinkScanner"

    companion object {
        private const val PRIVATE_KEY_FILE = "adb_private.key"
        private const val CERT_FILE = "adb_cert.pem"

        private fun readCertificateFromFile(context: Context): Certificate? {
            return try {
                val file = File(context.filesDir, CERT_FILE)
                if (!file.exists()) return null
                FileInputStream(file).use { fis ->
                    CertificateFactory.getInstance("X.509").generateCertificate(fis)
                }
            } catch (e: Exception) {
                null
            }
        }

        private fun writeCertificateToFile(context: Context, certificate: Certificate) {
            val file = File(context.filesDir, CERT_FILE)
            val encoder = BASE64Encoder()
            FileOutputStream(file).use { os ->
                os.write(X509Factory.BEGIN_CERT.toByteArray(StandardCharsets.UTF_8))
                os.write('\n'.code)
                encoder.encode(certificate.encoded, os)
                os.write('\n'.code)
                os.write(X509Factory.END_CERT.toByteArray(StandardCharsets.UTF_8))
            }
        }

        private fun readPrivateKeyFromFile(context: Context): PrivateKey? {
            return try {
                val file = File(context.filesDir, PRIVATE_KEY_FILE)
                if (!file.exists()) return null
                val bytes = file.readBytes()
                val keyFactory = KeyFactory.getInstance("RSA")
                keyFactory.generatePrivate(PKCS8EncodedKeySpec(bytes))
            } catch (e: Exception) {
                null
            }
        }

        private fun writePrivateKeyToFile(context: Context, privateKey: PrivateKey) {
            val file = File(context.filesDir, PRIVATE_KEY_FILE)
            file.writeBytes(privateKey.encoded)
        }
    }
}

object AdbConnectionManager {

    private const val TAG = "AdbConnectionManager"
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @Volatile
    private var adbManager: StarlinkAdbManager? = null

    private val _connectionState = MutableStateFlow<AdbConnectionState>(AdbConnectionState.Disconnected)
    val connectionState: StateFlow<AdbConnectionState> = _connectionState.asStateFlow()

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    var lastHost: String = "127.0.0.1"
    var lastPort: Int = 5555

    @Synchronized
    private fun getOrCreateManager(context: Context): StarlinkAdbManager {
        return adbManager ?: StarlinkAdbManager(context.applicationContext).also {
            adbManager = it
        }
    }

    fun isConnected(): Boolean {
        return try {
            adbManager?.isConnected == true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * جفت‌سازی اولیه با کد ۶ رقمی (SPAKE2 + TLS 1.3) در اندروید ۱۱ و بالاتر
     */
    fun pairDevice(
        context: Context,
        host: String,
        pairingPort: Int,
        pairingCode: String,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val cleanHost = host.trim().ifEmpty { "127.0.0.1" }
        val cleanCode = pairingCode.trim()
        lastHost = cleanHost

        scope.launch {
            _connectionState.value = AdbConnectionState.Pairing
            addLog("🔐 در حال جفت‌سازی (Pairing) با $cleanHost:$pairingPort...")

            try {
                val manager = getOrCreateManager(context)
                val success = withContext(Dispatchers.IO) {
                    manager.pair(cleanHost, pairingPort, cleanCode)
                }

                if (success) {
                    _connectionState.value = AdbConnectionState.Paired(cleanHost, pairingPort)
                    addLog("✅ جفت‌سازی با موفقیت انجام شد! گوشی اکنون کلید امنیتی این برنامه را می‌شناسد.")
                    addLog("👉 اکنون به تب «اتصال (Connect)» بروید و روی «اتصال خودکار» بزنید یا پورت صفحه اصلی Wireless Debugging را وارد کنید.")
                    withContext(Dispatchers.Main) { onComplete?.invoke(true) }
                } else {
                    _connectionState.value = AdbConnectionState.Error("جفت‌سازی ناموفق بود.")
                    addLog("❌ جفت‌سازی ناموفق بود. کد ۶ رقمی و پورت جفت‌سازی را مجدداً بررسی کنید.")
                    withContext(Dispatchers.Main) { onComplete?.invoke(false) }
                }
            } catch (e: Exception) {
                Log.e(TAG, "ADB Pairing Error", e)
                val errMsg = e.localizedMessage ?: "خطا در جفت‌سازی ADB"
                _connectionState.value = AdbConnectionState.Error(errMsg)
                addLog("❌ خطا در جفت‌سازی: $errMsg")
                addLog("💡 مطمئن شوید پنجره «Pair with device» همچنان باز است و پورت و کد ۶ رقمی دقیقاً مطابق آن وارد شده‌اند.")
                withContext(Dispatchers.Main) { onComplete?.invoke(false) }
            }
        }
    }

    /**
     * اتصال خودکار با کشف پورت Wireless Debugging از طریق mDNS و اجرای بهینه‌سازی
     */
    fun autoConnectAndOptimize(context: Context, onComplete: ((Boolean) -> Unit)? = null) {
        scope.launch {
            _connectionState.value = AdbConnectionState.Connecting
            addLog("🔎 در حال جستجوی خودکار سرویس اشکال‌زدایی بی‌سیم (mDNS / TLS 1.3)...")

            try {
                val manager = getOrCreateManager(context)
                if (manager.isConnected) {
                    manager.disconnect()
                }

                val connected = withContext(Dispatchers.IO) {
                    manager.autoConnect(context.applicationContext, 6000)
                }

                if (connected) {
                    val host = manager.hostAddress
                    lastHost = host
                    _connectionState.value = AdbConnectionState.Connected(host, 0)
                    addLog("✅ اتصال خودکار TLS 1.3 (UID 2000) به $host برقرار شد!")
                    runOptimizationCommands(manager)
                    withContext(Dispatchers.Main) { onComplete?.invoke(true) }
                } else {
                    _connectionState.value = AdbConnectionState.Error("اتصال خودکار برقرار نشد.")
                    addLog("❌ اتصال خودکار برقرار نشد. از روشن بودن Wireless Debugging مطمئن شوید یا پورت را دستی وارد کنید.")
                    withContext(Dispatchers.Main) { onComplete?.invoke(false) }
                }
            } catch (e: AdbPairingRequiredException) {
                val msg = "نیاز به جفت‌سازی اولیه (Pair) با کد ۶ رقمی است."
                _connectionState.value = AdbConnectionState.Error(msg)
                addLog("⚠️ $msg")
                addLog("👉 ابتدا به تب «جفت‌سازی (Pair)» بروید و کد ۶ رقمی را وارد کنید.")
                withContext(Dispatchers.Main) { onComplete?.invoke(false) }
            } catch (e: Exception) {
                Log.e(TAG, "ADB AutoConnect Error", e)
                val errMsg = e.localizedMessage ?: "خطا در اتصال خودکار ADB"
                _connectionState.value = AdbConnectionState.Error(errMsg)
                addLog("❌ خطا در اتصال خودکار: $errMsg")
                addLog("💡 اگر قبلاً جفت‌سازی نکرده‌اید، ابتدا در تب «جفت‌سازی (Pair)» کد ۶ رقمی را ثبت کنید.")
                withContext(Dispatchers.Main) { onComplete?.invoke(false) }
            }
        }
    }

    /**
     * اتصال مستقیم به پورت اشکال‌زدایی بی‌سیم (پشتیبانی کامل از TLS 1.3 STLS و TCP) و اجرای بهینه‌سازی
     */
    fun connectAndOptimize(context: Context, host: String, port: Int, onComplete: ((Boolean) -> Unit)? = null) {
        val cleanHost = host.trim().ifEmpty { "127.0.0.1" }
        lastHost = cleanHost
        lastPort = port

        scope.launch {
            _connectionState.value = AdbConnectionState.Connecting
            addLog("🌐 در حال برقراری اتصال امن (TLS 1.3 / STLS) به $cleanHost:$port...")

            try {
                val manager = getOrCreateManager(context)
                if (manager.isConnected) {
                    manager.disconnect()
                }

                val connected = withContext(Dispatchers.IO) {
                    manager.connect(cleanHost, port)
                }

                if (connected) {
                    _connectionState.value = AdbConnectionState.Connected(cleanHost, port)
                    addLog("✅ با موفقیت به سرویس ADB (UID 2000) متصل شد!")
                    runOptimizationCommands(manager)
                    withContext(Dispatchers.Main) { onComplete?.invoke(true) }
                } else {
                    _connectionState.value = AdbConnectionState.Error("اتصال برقرار نشد.")
                    addLog("❌ اتصال به $cleanHost:$port برقرار نشد.")
                    withContext(Dispatchers.Main) { onComplete?.invoke(false) }
                }
            } catch (e: AdbPairingRequiredException) {
                val msg = "این دستگاه هنوز با برنامه جفت‌سازی (Pair) نشده است."
                _connectionState.value = AdbConnectionState.Error(msg)
                addLog("⚠️ $msg")
                addLog("👉 برای بار اول به تب «جفت‌سازی (Pair)» بروید و پورت و کد ۶ رقمی بخش Pair with device را وارد کنید.")
                withContext(Dispatchers.Main) { onComplete?.invoke(false) }
            } catch (e: Exception) {
                Log.e(TAG, "ADB Connection Error", e)
                val errMsg = e.localizedMessage ?: "خطای ناشناخته در اتصال به ADB"
                _connectionState.value = AdbConnectionState.Error(errMsg)
                addLog("❌ خطا در اتصال: $errMsg")
                addLog("💡 راهنمای عیب‌یابی:")
                addLog("۱. اگر بار اول است، ابتدا در تب «جفت‌سازی (Pair)» با کد ۶ رقمی جفت‌سازی کنید.")
                addLog("۲. پورت اتصال باید از صفحه اصلی Wireless Debugging باشد (یا از دکمه «اتصال خودکار» استفاده کنید).")
                addLog("۳. در گوشی شیائومی/پوکو گزینه «Wireless debugging (Security settings)» را فعال کنید.")
                withContext(Dispatchers.Main) { onComplete?.invoke(false) }
            }
        }
    }

    private suspend fun runOptimizationCommands(manager: StarlinkAdbManager) {
        addLog("----------------------------------------")

        // Step 1: Disable Scan Throttling
        addLog("⚡ [دستور ۱/۳]: settings put global wifi_scan_throttle_enabled 0")
        try {
            val res1 = runShell(manager, "settings put global wifi_scan_throttle_enabled 0")
            if (res1.isNotBlank()) addLog("خروجی: $res1")
            addLog("✅ نتیجه: محدودیت فرکانس اسکن خاموش شد (اسکن توربو فعال گردید).")
        } catch (e: Exception) {
            addLog("⚠️ خطا در دستور ۱/۳: ${e.localizedMessage}")
        }

        // Step 2: Trigger hardware Wi-Fi scan
        addLog("📡 [دستور ۲/۳]: cmd wifi start-scan")
        try {
            val res2 = runShell(manager, "cmd wifi start-scan")
            if (res2.isNotBlank()) addLog("خروجی: $res2")
            addLog("✅ نتیجه: دستور آغاز اسکن سخت‌افزاری اجرا شد.")
        } catch (e: Exception) {
            addLog("⚠️ خطا در دستور ۲/۳: ${e.localizedMessage}")
        }

        // Step 3: Grant DUMP permission
        addLog("🛡 [دستور ۳/۳]: pm grant com.starlinks.scanner android.permission.DUMP")
        try {
            val res3 = runShell(manager, "pm grant com.starlinks.scanner android.permission.DUMP")
            if (res3.isNotBlank()) addLog("خروجی: $res3")
            addLog("✅ نتیجه: دسترسی به اطلاعات تشخیصی شبکه بررسی/تایید شد.")
        } catch (e: Exception) {
            addLog("⚠️ خطا در دستور ۳/۳: ${e.localizedMessage}")
        }

        addLog("----------------------------------------")
        addLog("🚀 سیستم بهینه‌سازی شد. اسکنر اکنون با نهایت سرعت و زنده عمل می‌کند.")
    }

    private suspend fun runShell(manager: StarlinkAdbManager, command: String): String {
        return withContext(Dispatchers.IO) {
            val stream = manager.openStream("shell:$command")
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            try {
                val input = stream.openInputStream()
                while (true) {
                    val read = try {
                        input.read(buffer)
                    } catch (e: java.io.IOException) {
                        val msg = e.message?.lowercase(Locale.ROOT) ?: ""
                        if (msg.contains("stream closed") || msg.contains("eof")) {
                            -1
                        } else {
                            throw e
                        }
                    }
                    if (read == -1) break
                    if (read > 0) {
                        output.write(buffer, 0, read)
                    }
                }
            } finally {
                try {
                    stream.close()
                } catch (_: Exception) {
                }
            }
            output.toString(StandardCharsets.UTF_8.name()).trim()
        }
    }

    /**
     * اجرای یک دستور سفارشی شل و ثبت خروجی در لاگ
     */
    fun executeCustomCommand(command: String, onResult: ((String) -> Unit)? = null) {
        val manager = adbManager
        if (manager == null || !manager.isConnected) {
            addLog("⚠️ خطا: هنوز به ADB متصل نیستید.")
            onResult?.invoke("دستگاه متصل نیست.")
            return
        }

        scope.launch {
            addLog("> $command")
            try {
                val out = runShell(manager, command).ifBlank { "(بدون خروجی / انجام شد)" }
                addLog(out)
                withContext(Dispatchers.Main) { onResult?.invoke(out) }
            } catch (e: Exception) {
                val err = "خطا: ${e.message}"
                addLog(err)
                withContext(Dispatchers.Main) { onResult?.invoke(err) }
            }
        }
    }

    /**
     * تریگر اسکن سخت‌افزاری از طریق شل در حین اسکن زنده
     */
    fun triggerHardwareScan() {
        val manager = adbManager ?: return
        if (!manager.isConnected) return
        scope.launch(Dispatchers.IO) {
            try {
                runShell(manager, "cmd wifi start-scan")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to trigger scan via ADB: ${e.message}")
            }
        }
    }

    /**
     * تریگر همزمان اسکن سخت‌افزاری و دریافت لیست شبکه‌های وای‌فای از طریق ADB (بدون نیاز به Location)
     */
    suspend fun fetchScanResultsViaAdb(triggerScanFirst: Boolean = true): List<AdbScanResult> {
        val manager = adbManager ?: return emptyList()
        if (!manager.isConnected) return emptyList()

        return withContext(Dispatchers.IO) {
            try {
                if (triggerScanFirst) {
                    try {
                        runShell(manager, "cmd wifi start-scan")
                    } catch (_: Exception) {
                    }
                    kotlinx.coroutines.delay(500)
                }
                val raw = runShell(manager, "cmd wifi list-scan-results")
                parseWifiScanResults(raw)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to fetch scan results via ADB: ${e.message}")
                emptyList()
            }
        }
    }

    private val scanResultLineRegex = Regex(
        """^\s*([0-9a-fA-F]{2}(?::[0-9a-fA-F]{2}){5})\s+(\d+)\s+(-?\d+)\s+(\d+(?:\.\d+)?)\s*(.*?)\s*((?:\[[^\]]*\])+)?\s*$"""
    )

    internal fun parseWifiScanResults(raw: String): List<AdbScanResult> {
        if (raw.isBlank()) return emptyList()
        val parsed = mutableListOf<AdbScanResult>()
        for (line in raw.lineSequence()) {
            val match = scanResultLineRegex.matchEntire(line) ?: continue
            val bssid = match.groupValues[1].uppercase(Locale.ROOT)
            val freq = match.groupValues[2].toIntOrNull() ?: continue
            val rssi = match.groupValues[3].toIntOrNull() ?: continue
            val rawSsid = match.groupValues[5].trim()
            val ssid = if (rawSsid.isBlank() || rawSsid == "<unknown>") "[Hidden]" else rawSsid
            val flags = match.groupValues[6].trim()
            parsed.add(
                AdbScanResult(
                    bssid = bssid,
                    frequency = freq,
                    level = rssi,
                    ssid = ssid,
                    capabilities = flags
                )
            )
        }
        return parsed
    }

    /**
     * قطع اتصال
     */
    fun disconnect() {
        scope.launch(Dispatchers.IO) {
            try {
                adbManager?.disconnect()
            } catch (e: Exception) {
                Log.e(TAG, "Error closing ADB", e)
            }
            _connectionState.value = AdbConnectionState.Disconnected
            addLog("اتصال ADB قطع شد.")
        }
    }

    private fun addLog(message: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val formatted = "[$time] $message"
        _logs.value = _logs.value + formatted
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }
}
