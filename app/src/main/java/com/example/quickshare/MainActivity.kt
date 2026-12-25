package com.example.quickshare

import android.os.Bundle
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.NetworkInterface
import java.util.Collections
import kotlin.random.Random
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

private val Blue = Color(0xFF0876B9)
private val Ink = Color(0xFF17212B)
private val Muted = Color(0xFF64748B)

class MainActivity : ComponentActivity() {
    private lateinit var receiver: LocalTransferServer
    private val receivedDir by lazy { File(getExternalFilesDir(null) ?: filesDir, "QuickShareReceived").apply { mkdirs() } }
    private val pin by lazy { Random.nextInt(100000, 1000000).toString() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        receiver = LocalTransferServer(receivedDir, pin)
        setContent {
            var serverState by remember { mutableStateOf("Starting local sharing server…") }
            var address by remember { mutableStateOf("Finding Wi-Fi address…") }
            var files by remember { mutableStateOf<List<File>>(emptyList()) }
            var refreshKey by remember { mutableIntStateOf(0) }
            var qrCode by remember { mutableStateOf<Bitmap?>(null) }

            LaunchedEffect(Unit) {
                val result = withContext(Dispatchers.IO) {
                    try {
                        receiver.start()
                        "Running"
                    } catch (e: Exception) {
                        "Could not start server: ${e.localizedMessage ?: "unknown error"}"
                    }
                }
                serverState = result
                val ip = localIpv4()
                address = ip?.let { "http://$it:8765" } ?: "No Wi-Fi IPv4 address found"
                qrCode = if (ip != null && result == "Running") {
                    withContext(Dispatchers.Default) { createQrBitmap("http://$ip:8765/?pin=$pin") }
                } else null
            }
            LaunchedEffect(refreshKey) {
                files = withContext(Dispatchers.IO) { receivedDir.listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() } ?: emptyList() }
            }

            MaterialTheme(colorScheme = lightColorScheme(primary = Blue, background = Color(0xFFF5F8FB))) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFFF5F8FB)) {
                    Row(Modifier.fillMaxSize().padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                            Text("QUICK SHARE", color = Blue, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(20.dp))
                            Text("Send files over Wi-Fi", color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(10.dp))
                            Text("Scan the QR code with the other phone, or open this address:", color = Muted, fontSize = 17.sp)
                            Spacer(Modifier.height(12.dp))
                            Text(address, color = Blue, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(18.dp))
                            Text("Sharing PIN", color = Muted, fontSize = 15.sp)
                            Text(pin, color = Ink, fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = 5.sp)
                            Spacer(Modifier.height(8.dp))
                            qrCode?.let { code ->
                                Image(
                                    bitmap = code.asImageBitmap(),
                                    contentDescription = "Scan to open the file transfer page",
                                    modifier = Modifier.size(148.dp)
                                )
                                Text("Scan this QR code with the other phone's camera.", color = Muted, fontSize = 13.sp)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Server: $serverState", color = if (serverState == "Running") Color(0xFF16834A) else Color(0xFFB45309))
                            Spacer(Modifier.height(18.dp))
                            Text("1. Keep this app open on the receiving Fire TV.\n2. Connect the phone and Fire TV to the same Wi-Fi.\n3. Scan the QR code with the phone camera.\n4. Choose a file in the browser and tap Upload.", color = Ink, fontSize = 16.sp, lineHeight = 25.sp)
                            Spacer(Modifier.height(14.dp))
                            Text("This is local Wi-Fi sharing, not Google's Quick Share protocol.", color = Muted, fontSize = 13.sp)
                        }
                        Spacer(Modifier.width(24.dp))
                        Card(Modifier.weight(0.85f).fillMaxHeight()) {
                            Column(Modifier.fillMaxSize().padding(18.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Received files", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { refreshKey++ }) { Text("Refresh") }
                                }
                                if (files.isEmpty()) {
                                    Text("No files received yet.", color = Muted, modifier = Modifier.padding(top = 16.dp))
                                } else {
                                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(files, key = { it.absolutePath }) { file ->
                                            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                                Text(file.name, color = Ink, fontWeight = FontWeight.SemiBold)
                                                Text("${file.length() / 1024} KB", color = Muted, fontSize = 13.sp)
                                            }
                                            HorizontalDivider()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        if (::receiver.isInitialized) receiver.stop()
        super.onDestroy()
    }

    private fun createQrBitmap(contents: String): Bitmap {
        val matrix = QRCodeWriter().encode(contents, BarcodeFormat.QR_CODE, 420, 420)
        val bitmap = Bitmap.createBitmap(420, 420, Bitmap.Config.RGB_565)
        for (x in 0 until 420) {
            for (y in 0 until 420) {
                bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
        return bitmap
    }

    private fun localIpv4(): String? = try {
        Collections.list(NetworkInterface.getNetworkInterfaces()).asSequence()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { Collections.list(it.inetAddresses).asSequence() }
            .firstOrNull { it is java.net.Inet4Address && !it.isLoopbackAddress && it.isSiteLocalAddress }
            ?.hostAddress
    } catch (_: Exception) { null }
}
