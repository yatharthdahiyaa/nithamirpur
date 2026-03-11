package com.example.netprismm.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.example.netprismm.data.AppPreferencesDataStore
import com.example.netprismm.data.ParsedPacket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.FileInputStream
import java.net.DatagramSocket
import java.util.UUID

class NetGuardVpnService : VpnService(), LifecycleOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry

    companion object {
        const val ACTION_START = "com.netguard.START"
        const val ACTION_STOP = "com.netguard.STOP"
        
        // ✅ replay=100 so ViewModel gets last 100 packets even if it
        // subscribes slightly after service starts
        val packetFlow = MutableSharedFlow<ParsedPacket>(
            replay = 100,
            extraBufferCapacity = 1000,
            onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST
        )

        val isRunning = MutableStateFlow(false)

        // ✅ Single instance reference — ViewModel checks this
        var instance: NetGuardVpnService? = null
    }

    private var pfd: ParcelFileDescriptor? = null
    private val serviceScope = kotlinx.coroutines.CoroutineScope(Dispatchers.IO + kotlinx.coroutines.Job())
    private var vpnJob: kotlinx.coroutines.Job? = null

    override fun onCreate() {
        super.onCreate()
        instance = this  // ✅ Store reference when service creates
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        if (intent?.action == ACTION_START) {
            setupForegroundNotification()
            startVpn()
        } else if (intent?.action == ACTION_STOP) {
            stopVpn()
        }
        return START_STICKY
    }

    private fun setupForegroundNotification() {
        // Step 1: Create channel FIRST
        val channel = NotificationChannel(
            "netguard_channel",
            "NetGuard Monitor",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "NetGuard network monitoring service"
            setShowBadge(false)
        }
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(channel)

        // Step 2: Build notification
        val notification = NotificationCompat.Builder(this, "netguard_channel")
            .setContentTitle("NetGuard Active")
            .setContentText("Monitoring your network traffic...")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()

        // Step 3: Handle Foreground Service Type based on API level
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                1,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(1, notification)
        }
    }

    private fun startVpn() {
        if (isRunning.value) return
        
        val builder = Builder()

        // ✅ Basic TUN setup
        builder.setMtu(1500)
        builder.setBlocking(true)
        builder.setSession("NetGuard")

        // ✅ IPv4 — capture ALL traffic
        builder.addAddress("10.0.0.2", 32)
        builder.addRoute("0.0.0.0", 0)

        // ✅ IPv6 — THIS IS WHY BACKGROUND APPS ESCAPED
        // Most modern apps use IPv6 — without this line they ALL bypass your VPN
        builder.addAddress("fd00::1", 128)
        builder.addRoute("::", 0)

        // ✅ DNS — capture DNS queries too
        builder.addDnsServer("8.8.8.8")
        builder.addDnsServer("8.8.4.4")
        builder.addDnsServer("2001:4860:4860::8888") // Google IPv6 DNS

        // ✅ Per-App Routing (SECTION 2 Wiring)
        runBlocking {
            val monitorAll = AppPreferencesDataStore.isMonitorAll(applicationContext).first()
            val selectedApps = AppPreferencesDataStore.getMonitoredApps(applicationContext).first()

            if (monitorAll || selectedApps.isEmpty()) {
                // Monitor everything except ourselves
                try {
                    builder.addDisallowedApplication(packageName)
                } catch (e: Exception) {
                    android.util.Log.e("NetGuard", "Could not exclude self: ${e.message}")
                }
            } else {
                // Only monitor specific apps
                selectedApps.forEach { pkg ->
                    try {
                        builder.addAllowedApplication(pkg)
                    } catch (e: Exception) {
                        android.util.Log.e("NetGuard", "Could not add app $pkg: ${e.message}")
                    }
                }
                // Also ensure we don't block our own API calls if we accidentally added ourselves
                try {
                    // Note: addAllowedApplication and addDisallowedApplication cannot be used together
                    // on the same builder in some Android versions, but usually addAllowed limits 
                    // the tunnel to only those apps, which naturally excludes NetGuard.
                } catch (_: Exception) {}
            }
        }

        pfd = try {
            builder.establish()
        } catch (e: Exception) {
            android.util.Log.e("NetGuard", "VPN establish failed: ${e.message}")
            stopSelf()
            return
        }

        if (pfd == null) {
            android.util.Log.e("NetGuard", "pfd is null — VPN permission not granted")
            stopSelf()
            return
        }

        isRunning.value = true
        android.util.Log.d("NetGuard", "✅ VPN tunnel established, starting packet read loop")

        vpnJob = serviceScope.launch(Dispatchers.IO) {
            val inputStream = FileInputStream(pfd!!.fileDescriptor)
            val buffer = ByteArray(32767)
            var packetCount = 0

            while (isRunning.value && isActive) {
                try {
                    val length = inputStream.read(buffer)
                    if (length > 0) {
                        val raw = buffer.copyOf(length)
                        val packet = parseIPPacket(raw)
                        if (packet != null) {
                            // ✅ This is the critical emit — use tryEmit for non-suspend
                            packetFlow.tryEmit(packet)
                            packetCount++
                            if (packetCount % 50 == 0) {
                                android.util.Log.d("NetGuard", "📦 Emitted $packetCount packets, last: ${packet.dstIP}:${packet.dstPort}")
                            }
                        }
                    }
                } catch (e: java.io.IOException) {
                    android.util.Log.e("NetGuard", "Read error: ${e.message}")
                    break
                }
            }
            android.util.Log.d("NetGuard", "Packet read loop ended")
        }
    }

    private fun parseIPPacket(data: ByteArray): ParsedPacket? {
        if (data.isEmpty()) return null

        val version = (data[0].toInt() shr 4) and 0x0F
        return when (version) {
            4 -> parseIpv4Packet(data)
            6 -> parseIpv6Packet(data)
            else -> null
        }
    }

    private fun parseIpv4Packet(data: ByteArray): ParsedPacket? {
        if (data.size < 20) return null

        val versionAndIhl = data[0].toInt()
        val ihl = versionAndIhl and 0x0F
        val headerLength = ihl * 4

        if (data.size < headerLength + 4) return null

        val protocolByte = data[9].toInt() and 0xFF

        val srcIP = "${data[12].toUByte()}.${data[13].toUByte()}.${data[14].toUByte()}.${data[15].toUByte()}"
        val dstIP = "${data[16].toUByte()}.${data[17].toUByte()}.${data[18].toUByte()}.${data[19].toUByte()}"

        // At offset IHL: bytes 0-1 = source port, bytes 2-3 = dest port
        val srcPort = ((data[headerLength].toInt() and 0xFF) shl 8) or (data[headerLength + 1].toInt() and 0xFF)
        val dstPort = ((data[headerLength + 2].toInt() and 0xFF) shl 8) or (data[headerLength + 3].toInt() and 0xFF)

        val protocolStr = when (protocolByte) {
            6 -> "TCP"
            17 -> "UDP"
            1 -> "ICMP"
            else -> "OTHER"
        }

        var domain: String? = null
        if (protocolStr == "UDP" && (dstPort == 53 || srcPort == 53)) {
            val udpHeaderLength = 8
            val payloadOffset = headerLength + udpHeaderLength
            if (data.size > payloadOffset) {
                domain = parseDNSQuery(data, payloadOffset)
            }
        }

        return ParsedPacket(
            id = UUID.randomUUID().toString(),
            srcIP = srcIP,
            dstIP = dstIP,
            srcPort = srcPort,
            dstPort = dstPort,
            protocol = protocolStr,
            length = data.size,
            timestamp = System.currentTimeMillis(),
            direction = if (srcIP.startsWith("10.0.0")) "OUTBOUND" else "INBOUND",
            domain = domain
        )
    }

    private fun parseIpv6Packet(data: ByteArray): ParsedPacket? {
        // IPv6 fixed header is 40 bytes
        if (data.size < 40) return null

        val nextHeader = data[6].toInt() and 0xFF

        // Source and destination addresses are 16 bytes each starting at offset 8
        val srcBytes = data.copyOfRange(8, 24)
        val dstBytes = data.copyOfRange(24, 40)

        fun toIpv6String(bytes: ByteArray): String {
            val segments = ByteArray(16) { i -> bytes[i] }
            val sb = StringBuilder()
            for (i in 0 until 16 step 2) {
                if (i > 0) sb.append(':')
                val segment = ((segments[i].toInt() and 0xFF) shl 8) or
                    (segments[i + 1].toInt() and 0xFF)
                sb.append(segment.toString(16))
            }
            return sb.toString()
        }

        val srcIP = toIpv6String(srcBytes)
        val dstIP = toIpv6String(dstBytes)

        // After the IPv6 header, we assume a TCP/UDP header
        val l4Offset = 40
        if (data.size < l4Offset + 4) return null

        val srcPort = ((data[l4Offset].toInt() and 0xFF) shl 8) or (data[l4Offset + 1].toInt() and 0xFF)
        val dstPort = ((data[l4Offset + 2].toInt() and 0xFF) shl 8) or (data[l4Offset + 3].toInt() and 0xFF)

        val protocolStr = when (nextHeader) {
            6 -> "TCP"
            17 -> "UDP"
            58 -> "ICMPv6"
            else -> "OTHER"
        }

        var domain: String? = null
        if (protocolStr == "UDP" && (dstPort == 53 || srcPort == 53)) {
            val udpHeaderLength = 8
            val payloadOffset = l4Offset + udpHeaderLength
            if (data.size > payloadOffset) {
                domain = parseDNSQuery(data, payloadOffset)
            }
        }

        return ParsedPacket(
            id = UUID.randomUUID().toString(),
            srcIP = srcIP,
            dstIP = dstIP,
            srcPort = srcPort,
            dstPort = dstPort,
            protocol = protocolStr,
            length = data.size,
            timestamp = System.currentTimeMillis(),
            direction = if (srcIP.startsWith("fd00::")) "OUTBOUND" else "INBOUND",
            domain = domain
        )
    }

    private fun parseDNSQuery(data: ByteArray, offset: Int): String? {
        try {
            // DNS Header is 12 bytes
            var currentOffset = offset + 12
            if (currentOffset >= data.size) return null
            
            val labels = mutableListOf<String>()
            while (currentOffset < data.size) {
                val len = data[currentOffset].toInt() and 0xFF
                if (len == 0) break // End of domain name
                
                // If it's a pointer (compression), ignoring for simplicity
                if ((len and 0xC0) == 0xC0) break
                
                currentOffset++
                if (currentOffset + len > data.size) return null
                
                val label = String(data, currentOffset, len)
                labels.add(label)
                currentOffset += len
            }
            if (labels.isEmpty()) return null
            return labels.joinToString(".")
        } catch (e: Exception) {
            return null
        }
    }

    private fun stopVpn() {
        if (!isRunning.value) return
        isRunning.value = false
        try {
            pfd?.close()
        } catch (e: Exception) {
            // Ignored
        }
        pfd = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        instance = null  // ✅ Clear when service stops
        isRunning.value = false
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        stopVpn()
        super.onDestroy()
    }
}
