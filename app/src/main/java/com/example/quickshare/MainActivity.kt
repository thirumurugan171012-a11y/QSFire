package com.example.quickshare

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.NetworkInterface
import java.util.Collections
import java.util.UUID
import kotlin.random.Random

private val Blue = Color(0xFF0876B9)
private val Ink = Color(0xFF17212B)
private val Muted = Color(0xFF64748B)
private val Green = Color(0xFF16834A)
private val Orange = Color(0xFFB45309)
private val DiagnosticServiceId = ParcelUuid(UUID.fromString("6d4f2a10-7b31-4f9d-9c21-514653464952"))

class MainActivity : ComponentActivity() {
    private lateinit var receiver: LocalTransferServer
    private val receivedDir by lazy { File(getExternalFilesDir(null) ?: filesDir, "QuickShareReceived").apply { mkdirs() } }
    private val pin by lazy { Random.nextInt(100000, 1000000).toString() }
    private val handler = Handler(Looper.getMainLooper())
    private var activeAdvertiseCallback: AdvertiseCallback? = null
    private var nsdManager: NsdManager? = null
    private var activeNsdListener: NsdManager.RegistrationListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        receiver = LocalTransferServer(receivedDir, pin)
        nsdManager = getSystemService(Context.NSD_SERVICE) as? NsdManager

        setContent {
            var serverState by remember { mutableStateOf("CHECKING") }
            var address by remember { mutableStateOf("Checking Wi-Fi address…") }
            var wifiState by remember { mutableStateOf("CHECKING") }
            var bluetoothState by remember { mutableStateOf("CHECKING") }
            var bleState by remember { mutableStateOf("CHECKING") }
            var mdnsState by remember { mutableStateOf("CHECKING") }
            var multicastState by remember { mutableStateOf("CHECKING") }
            var diagnosticRunning by remember { mutableStateOf(true) }

            LaunchedEffect(Unit) {
                val result = withContext(Dispatchers.IO) {
                    try { receiver.start(); "PASS: Local file server is running on port 8765." }
                    catch (e: Exception) { "FAIL: ${e.localizedMessage ?: "Could not start local server"}" }
                }
                serverState = result
                val ip = localIpv4()
                address = ip?.let { "http://$it:8765" } ?: "No Wi-Fi address found"
                wifiState = if (ip != null) "PASS: Connected network IPv4 address found ($ip)." else "FAIL: No active local IPv4 address. Connect Fire TV to Wi-Fi."

                val adapter = getBluetoothAdapter()
                bluetoothState = when {
                    adapter == null -> "FAIL: Android does not expose a Bluetooth adapter."
                    !adapter.isEnabled -> "FAIL: Bluetooth is switched off. Enable it in Fire TV settings."
                    else -> "PASS: Bluetooth adapter is present and enabled."
                }
                testMulticast { multicastState = it }
                testNsd { mdnsState = it }
                testBleAdvertising { bleState = it; diagnosticRunning = false }
            }

            val localReady = serverState.startsWith("PASS") && wifiState.startsWith("PASS")
            val allDiagnosticsFinished = !diagnosticRunning && !listOf(bluetoothState, mdnsState, multicastState).any { it == "CHECKING" }

            MaterialTheme(colorScheme = lightColorScheme(primary = Blue, background = Color(0xFFF5F8FB))) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFFF5F8FB)) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        Text("QSFIRE", color = Blue, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("Receiver diagnostics", color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                        Text("QSFire automatically checks the Fire TV when it opens.", color = Muted, fontSize = 14.sp)

                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = if (localReady) Color(0xFFE7F6EC) else Color(0xFFFFF3E0))) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(if (localReady) "✓ LOCAL WI-FI READY" else "! LOCAL WI-FI NOT READY", color = if (localReady) Green else Orange, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    if (localReady) "The optional browser-based Wi-Fi fallback is ready. This does not indicate Google Quick Share compatibility."
                                    else "QSFire is checking the required local-transfer services. Fix any failed item below.",
                                    color = Ink, fontSize = 14.sp
                                )
                            }
                        }

                        Text("DEVICE CHECKS", color = Blue, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        DiagnosticCard("Wi-Fi network", wifiState)
                        DiagnosticCard("Local receiving server", serverState)
                        DiagnosticCard("Bluetooth adapter", bluetoothState)
                        DiagnosticCard("BLE hardware/API test (not Quick Share)", bleState)
                        DiagnosticCard("Generic mDNS API test (not Quick Share)", mdnsState)
                        DiagnosticCard("Wi-Fi multicast support", multicastState)

                        if (diagnosticRunning || !allDiagnosticsFinished) {
                            Text("Some hardware checks are still running. Results update automatically.", color = Muted, fontSize = 13.sp)
                        } else {
                            Text("Automatic startup checks finished.", color = Muted, fontSize = 13.sp)
                        }

                        Divider()
                        Text("OPTIONAL BROWSER WI-FI FALLBACK (NOT GOOGLE QUICK SHARE)", color = Blue, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("For manual fallback uploads only, open this address in a phone browser:", color = Muted, fontSize = 14.sp)
                        Text(address, color = Blue, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text("PIN: $pin", color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                        Text("Keep QSFire open. This browser fallback requires the same Wi-Fi network. Files are stored in the app-private QuickShareReceived folder. The fallback is separate from Google Quick Share.", color = Muted, fontSize = 13.sp)

                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0))) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Google Quick Share protocol status", color = Orange, fontWeight = FontWeight.Bold)
                                Text("NOT IMPLEMENTED. This build does not advertise a Google Quick Share receiver endpoint and cannot receive from the phone’s built-in Quick Share yet. The next engineering phase must port the protocol handshake, endpoint discovery, encrypted payload framing and transfer control before this status can become READY.", color = Ink, fontSize = 13.sp)
                            }
                        }
                        Button(onClick = { recreate() }, modifier = Modifier.fillMaxWidth()) { Text("RUN CHECKS AGAIN") }
                    }
                }
            }
        }
    }

    private fun getBluetoothAdapter(): BluetoothAdapter? {
        val manager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter
    }

    private fun testBleAdvertising(onResult: (String) -> Unit) {
        val adapter = getBluetoothAdapter()
        if (adapter == null) { onResult("FAIL: Bluetooth adapter is unavailable."); return }
        if (!adapter.isEnabled) { onResult("FAIL: Bluetooth is switched off; BLE test was not run."); return }
        if (!packageManager.hasSystemFeature("android.hardware.bluetooth_le")) {
            onResult("FAIL: Android does not report Bluetooth LE hardware."); return
        }
        if (!adapter.isMultipleAdvertisementSupported) {
            onResult("FAIL: Adapter reports no BLE peripheral advertising support."); return
        }
        val advertiser = adapter.bluetoothLeAdvertiser
        if (advertiser == null) { onResult("FAIL: Android BLE advertiser API is unavailable."); return }
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_POWER)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_LOW)
            .setConnectable(true).build()
        val data = AdvertiseData.Builder().addServiceUuid(DiagnosticServiceId).build()
        val callback = object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
                onResult("PASS: Android started a temporary BLE advertisement (10 seconds).")
                handler.postDelayed({
                    try { advertiser.stopAdvertising(this) } catch (_: Exception) { }
                    if (activeAdvertiseCallback === this) activeAdvertiseCallback = null
                }, 10_000)
            }
            override fun onStartFailure(errorCode: Int) {
                val reason = when (errorCode) {
                    ADVERTISE_FAILED_ALREADY_STARTED -> "already started"
                    ADVERTISE_FAILED_DATA_TOO_LARGE -> "data too large"
                    ADVERTISE_FAILED_FEATURE_UNSUPPORTED -> "feature unsupported"
                    ADVERTISE_FAILED_INTERNAL_ERROR -> "Bluetooth internal error"
                    ADVERTISE_FAILED_TOO_MANY_ADVERTISERS -> "no advertiser slots"
                    else -> "error $errorCode"
                }
                onResult("FAIL: BLE advertising could not start ($reason).")
                activeAdvertiseCallback = null
            }
        }
        try {
            activeAdvertiseCallback?.let { advertiser.stopAdvertising(it) }
            activeAdvertiseCallback = callback
            advertiser.startAdvertising(settings, data, callback)
        } catch (e: Exception) {
            activeAdvertiseCallback = null
            onResult("FAIL: ${e.localizedMessage ?: e.javaClass.simpleName}")
        }
    }

    private fun testNsd(onResult: (String) -> Unit) {
        val manager = nsdManager
        if (manager == null) { onResult("FAIL: Android network service discovery is unavailable."); return }
        val info = NsdServiceInfo().apply {
            serviceName = "QSFire-Diagnostic"
            serviceType = "_http._tcp."
            port = 8765
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
                onResult("PASS: Android registered a temporary mDNS service.")
                handler.postDelayed({
                    try { manager.unregisterService(this) } catch (_: Exception) { }
                    if (activeNsdListener === this) activeNsdListener = null
                }, 10_000)
            }
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                onResult("FAIL: mDNS registration failed (error $errorCode).")
                activeNsdListener = null
            }
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) { }
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) { }
        }
        try {
            activeNsdListener?.let { try { manager.unregisterService(it) } catch (_: Exception) { } }
            activeNsdListener = listener
            manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: Exception) {
            activeNsdListener = null
            onResult("FAIL: ${e.localizedMessage ?: e.javaClass.simpleName}")
        }
    }

    private fun testMulticast(onResult: (String) -> Unit) {
        try {
            val wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val lock = wifi.createMulticastLock("qsfire-diagnostic").apply { setReferenceCounted(false); acquire() }
            val held = lock.isHeld
            lock.release()
            onResult(if (held) "PASS: Wi-Fi multicast lock acquired and released." else "FAIL: Multicast lock was not held.")
        } catch (e: Exception) {
            onResult("FAIL: ${e.localizedMessage ?: e.javaClass.simpleName}")
        }
    }

    override fun onDestroy() {
        activeAdvertiseCallback?.let { callback ->
            try { getBluetoothAdapter()?.bluetoothLeAdvertiser?.stopAdvertising(callback) } catch (_: Exception) { }
        }
        activeNsdListener?.let { listener ->
            try { nsdManager?.unregisterService(listener) } catch (_: Exception) { }
        }
        if (::receiver.isInitialized) receiver.stop()
        super.onDestroy()
    }

    private fun localIpv4(): String? = try {
        Collections.list(NetworkInterface.getNetworkInterfaces()).asSequence()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { Collections.list(it.inetAddresses).asSequence() }
            .firstOrNull { it is java.net.Inet4Address && !it.isLoopbackAddress && it.isSiteLocalAddress }
            ?.hostAddress
    } catch (_: Exception) { null }
}

@Composable
private fun DiagnosticCard(title: String, result: String) {
    val passed = result.startsWith("PASS")
    val failed = result.startsWith("FAIL")
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(when { passed -> "✓"; failed -> "✕"; else -> "…" }, color = when { passed -> Green; failed -> Orange; else -> Muted }, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(result.removePrefix("PASS: ").removePrefix("FAIL: "), color = when { passed -> Green; failed -> Orange; else -> Muted }, fontSize = 13.sp)
            }
        }
    }
}
