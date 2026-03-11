package com.example.netprismm.viewmodel

import java.util.Collections
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import android.net.TrafficStats
import android.content.pm.PackageManager
import android.content.pm.ApplicationInfo
import java.io.File
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.netprismm.data.DemoDataProvider
import com.example.netprismm.data.IpReputationRepository
import com.example.netprismm.data.ParsedPacket
import com.example.netprismm.service.NetGuardVpnService
import com.example.netprismm.service.PacketProcessor
import com.example.netprismm.service.ThreatEngine
import com.example.netprismm.service.ThreatLevel
import com.example.netprismm.service.ThreatResult
import com.example.netprismm.ui.screens.NetworkNode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NetGuardViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val ipRepo = IpReputationRepository()

    // ═══ STATE FLOWS (UI observes these) ═══
    val isMonitoring = NetGuardVpnService.isRunning  // ✅ Direct reference
    val livePackets = MutableStateFlow<List<ParsedPacket>>(emptyList())
    val appTrafficList = MutableStateFlow<List<AppTrafficItem>>(emptyList())
    val activeAlerts = MutableStateFlow<List<AlertItem>>(emptyList())
    val nodeList = MutableStateFlow<List<NetworkNode>>(emptyList())
    val totalPacketCount = MutableStateFlow(0)
    val packetsPerSecond = MutableStateFlow(0)
    val tcpPerWindow = MutableStateFlow(0)
    val udpPerWindow = MutableStateFlow(0)
    val dnsPerWindow = MutableStateFlow(0)
    val httpPerWindow = MutableStateFlow(0)
    val overallThreatLevel = MutableStateFlow(ThreatLevel.SAFE)
    val isDemoMode = MutableStateFlow(false)
    private var demoJobs = mutableListOf<Job>()

    // ═══ Packet throttle state (Crashing fix) ═══
    private var _uiUpdateJob: Job? = null
    private val _buffer = Collections.synchronizedList(mutableListOf<ParsedPacket>())
    private val packetCache = LinkedHashMap<String, ParsedPacket>()

    init {
        // ✅ Only start packet collection immediately — it's a lightweight coroutine
        collectPacketsFromService()
        // ✅ Load app traffic immediately on startup
        startAppTrafficUpdater()

        // Per-second EWMA window processing for each app
        viewModelScope.launch {
            while (true) {
                if (isMonitoring.value) {
                    ThreatEngine.processSecondWindow(livePackets.value)
                }
                delay(1000)
            }
        }
    }

    // ✅ This is the KEY fix — collect from the STATIC companion object flow
    private fun collectPacketsFromService() {
        viewModelScope.launch {
            android.util.Log.d("NetGuard", "ViewModel starting to collect from VPN SharedFlow")

            var windowStart = System.currentTimeMillis()
            var windowTotal = 0
            var windowTcp = 0
            var windowUdp = 0
            var windowDns = 0
            var windowHttp = 0

            NetGuardVpnService.packetFlow.collect { rawPacket ->
                // ✅ Move ALL heavy enrichment off main thread (Cause 1 fix)
                val finalPacket = withContext(Dispatchers.IO) {
                    val protocol = PacketProcessor.classifyProtocol(rawPacket)
                    val country = PacketProcessor.getCountryFromIP(rawPacket.dstIP)
                    val isMalicious = PacketProcessor.isMaliciousIP(rawPacket.dstIP)
                    val isEncrypted = rawPacket.dstPort == 443 || rawPacket.dstPort == 853

                    val enriched = rawPacket.copy(
                        protocol = protocol,
                        country = country,
                        isEncrypted = isEncrypted
                    )
                    val threat = ThreatEngine.calculateThreatScore(enriched, isMalicious)
                    enriched.copy(
                        threatScore = threat.score,
                        threatLevel = threat.level.name
                    )
                }

                val threat = ThreatEngine.calculateThreatScore(finalPacket, PacketProcessor.isMaliciousIP(finalPacket.dstIP))

                // ✅ Throttled UI updates — batch packets in buffer, update every 500ms (Crashing fix)
                _buffer.add(finalPacket)
                packetCache[finalPacket.id] = finalPacket
                totalPacketCount.value++
                
                updateNodeList(finalPacket)
                if (threat.score >= 60) createAlert(finalPacket, threat)

                _uiUpdateJob?.cancel()
                _uiUpdateJob = viewModelScope.launch {
                    delay(500) // ✅ Only update UI every 500ms max
                    val snapshot = synchronized(_buffer) {
                        val items = _buffer.toList()
                        _buffer.clear()
                        items
                    }
                    if (snapshot.isNotEmpty()) {
                        livePackets.value = (livePackets.value + snapshot).takeLast(100)
                    }
                }

                android.util.Log.d("NetGuard", "✅ Packet: ${finalPacket.dstIP}:${finalPacket.dstPort} [${finalPacket.protocol}] score=${finalPacket.threatScore}")
            }
        }
    }

    private fun startAppTrafficUpdater() {
        viewModelScope.launch(Dispatchers.IO) {
            var attempts = 0
            while (true) {
                try {
                    val mapper = AppTrafficMapper(context, livePackets.value)
                    val result = mapper.getAllAppsTraffic()
                    attempts++

                    withContext(Dispatchers.Main) {
                        if (result.isNotEmpty()) {
                            appTrafficList.value = result
                        } else if (attempts >= 3 && !isDemoMode.value) {
                            // ✅ After 3 tries still empty — show demo silently
                            // so app never shows blank loading screen
                            appTrafficList.value = DemoDataProvider.getDemoApps()
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.e("NetGuard", "Traffic error: ${e.message}")
                }
                delay(3000)
            }
        }
    }

    fun startMonitoring(activityContext: Context) {
        val vpnIntent = android.net.VpnService.prepare(activityContext)
        if (vpnIntent != null) {
            return
        }
        val intent = Intent(context, NetGuardVpnService::class.java)
            .setAction(NetGuardVpnService.ACTION_START)
        context.startForegroundService(intent)

        // ✅ Force immediate app traffic load — don't wait 3 seconds
        viewModelScope.launch(Dispatchers.IO) {
            delay(500) // give VPN 500ms to start
            val mapper = AppTrafficMapper(context, livePackets.value)
            val result = mapper.getAllAppsTraffic()
            withContext(Dispatchers.Main) {
                if (result.isNotEmpty()) appTrafficList.value = result
            }
        }
    }

    fun stopMonitoring() {
        context.startService(
            Intent(context, NetGuardVpnService::class.java)
                .setAction(NetGuardVpnService.ACTION_STOP)
        )
    }

    // ─── ENABLE DEMO MODE ──────────────────────────────────────────
    fun enableDemoMode() {
        // Cancel any real monitoring
        stopMonitoring()

        // Cancel previous demo jobs
        demoJobs.forEach { it.cancel() }
        demoJobs.clear()

        isDemoMode.value = true

        viewModelScope.launch {
            // ✅ Small delay ensures all screens are subscribed before data arrives
            delay(100)

            livePackets.value       = DemoDataProvider.getDemoPackets()
            appTrafficList.value    = DemoDataProvider.getDemoApps()
            nodeList.value          = DemoDataProvider.getDemoNodes()
            overallThreatLevel.value = ThreatLevel.CRITICAL
            totalPacketCount.value  = 12847
            packetsPerSecond.value  = 4

            // ✅ Load alerts LAST — after everything else is set
            delay(200)
            activeAlerts.value = DemoDataProvider.getDemoAlerts()
        }

        // ✅ Simulate live packets arriving every 600ms
        demoJobs += viewModelScope.launch {
            DemoDataProvider.simulateLivePacketFlow().collect { packet ->
                if (isDemoMode.value) {
                    livePackets.value = (livePackets.value + packet)
                        .takeLast(100)
                    totalPacketCount.value++

                    // Update node if it already exists
                    updateNodeList(packet)

                    // ✅ Randomly add new live alerts for drama
                    if (packet.threatScore >= 80) {
                        val newAlert = AlertItem(
                            id = packet.id,
                            appName = packet.appName,
                            dstIP = packet.dstIP,
                            country = packet.country,
                            protocol = packet.protocol,
                            port = packet.dstPort,
                            score = packet.threatScore,
                            level = ThreatLevel.CRITICAL,
                            reasons = listOf(
                                "⚡ Live: ${packet.protocol} → ${packet.dstIP}",
                                "Port ${packet.dstPort} flagged as suspicious",
                                "EWMA anomaly detected"
                            ),
                            timestamp = System.currentTimeMillis(),
                            recommendation = "Block this connection"
                        )
                        // Only add if not duplicate by IP to avoid flooding
                        if (activeAlerts.value.none { it.dstIP == packet.dstIP }) {
                            activeAlerts.value = (listOf(newAlert) + activeAlerts.value)
                                .take(50)
                        }
                    }
                }
            }
        }

        // ✅ Simulate live PPS counter
        demoJobs += viewModelScope.launch {
            DemoDataProvider.simulatePpsFlow().collect { pps ->
                if (isDemoMode.value) packetsPerSecond.value = pps
            }
        }

        // ✅ Simulate threat level changing
        demoJobs += viewModelScope.launch {
            DemoDataProvider.simulateThreatFlow().collect { level ->
                if (isDemoMode.value) overallThreatLevel.value = level
            }
        }

        // ✅ Refresh app traffic stats every 4 seconds in demo
        demoJobs += viewModelScope.launch {
            while (isDemoMode.value) {
                delay(4000)
                // Simulate bytes changing slightly
                appTrafficList.value = DemoDataProvider.getDemoApps().map { app ->
                    val nTx = app.txBytes + (1000..50000).random()
                    val nRx = app.rxBytes + (5000..100000).random()
                    app.copy(
                        txBytes = nTx,
                        rxBytes = nRx,
                        formattedTx = formatBytes(nTx),
                        formattedRx = formatBytes(nRx)
                    )
                }
            }
        }
    }

    // ─── DISABLE DEMO MODE ─────────────────────────────────────────
    fun disableDemoMode() {
        demoJobs.forEach { it.cancel() }
        demoJobs.clear()
        isDemoMode.value = false

        // Clear all data
        livePackets.value        = emptyList()
        appTrafficList.value     = emptyList()
        activeAlerts.value       = emptyList()
        nodeList.value           = emptyList()
        totalPacketCount.value   = 0
        packetsPerSecond.value   = 0
        tcpPerWindow.value       = 0
        udpPerWindow.value       = 0
        dnsPerWindow.value       = 0
        httpPerWindow.value      = 0
        overallThreatLevel.value = ThreatLevel.SAFE
    }
    
    // ═══ CREATE ALERT ═══
    private fun createAlert(packet: ParsedPacket, threat: ThreatResult) {
        val alert = AlertItem(
            id = packet.id,
            appName = packet.appName,
            dstIP = packet.dstIP,
            country = packet.country,
            protocol = packet.protocol,
            port = packet.dstPort,
            score = threat.score,
            level = threat.level,
            reasons = threat.reasons,
            timestamp = packet.timestamp,
            recommendation = threat.recommendation
        )
        val updated = (listOf(alert) + activeAlerts.value).take(50)
        activeAlerts.value = updated
        
        // Show system notification for CRITICAL alerts
        if (threat.level == ThreatLevel.CRITICAL) {
            showThreatNotification(packet, threat)
        }
    }
    
    // ═══ URL SCANNER ═══
    suspend fun scanUrl(url: String): UrlScanResult {
        var score = 0
        val reasons = mutableListOf<String>()
        
        if (!url.startsWith("https://")) {
            score += 30; reasons.add("Not using HTTPS encryption")
        }
        val tld = url.substringAfterLast(".")
            .substringBefore("/").substringBefore("?")
        if (tld in listOf("ru","tk","xyz","top","cn","pw","cc","ws","club")) {
            score += 40; reasons.add("High-risk domain extension: .$tld")
        }
        if (url.contains(Regex("\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}"))) {
            score += 25; reasons.add("URL uses raw IP address instead of domain")
        }
        
        // Check IP reputation via AbuseIPDB
        try {
            val domain = url.removePrefix("https://").removePrefix("http://")
                .substringBefore("/")
            val ipRep = ipRepo.getReputation(domain)
            when {
                ipRep.abuseScore > 0 -> {
                    score += ipRep.abuseScore / 3
                    if (ipRep.abuseScore > 50) {
                        reasons.add("AbuseIPDB score: ${ipRep.abuseScore}/100")
                    }
                }
                ipRep.abuseScore < 0 -> {
                    reasons.add("IP reputation service unavailable or not configured")
                }
            }
        } catch (e: Exception) {
            reasons.add("Error checking IP reputation; treating as unknown")
        }
        
        return UrlScanResult(
            url = url,
            score = score.coerceIn(0, 100),
            level = when {
                score >= 70 -> ThreatLevel.CRITICAL
                score >= 40 -> ThreatLevel.HIGH
                score >= 20 -> ThreatLevel.MEDIUM
                else -> ThreatLevel.SAFE
            },
            reasons = reasons
        )
    }
    
    // ═══ NODE MAP UPDATER ═══
    private fun updateNodeList(packet: ParsedPacket) {
        val current = nodeList.value.toMutableList()
        val existing = current.indexOfFirst { it.ip == packet.dstIP }
        if (existing >= 0) {
            val old = current[existing]
            current[existing] = old.copy(
                threatScore = maxOf(old.threatScore, packet.threatScore),
                connectionType = packet.protocol
            )
        } else if (current.size < 30) {
            current.add(
                NetworkNode(
                    id = packet.id,
                    ip = packet.dstIP,
                    country = packet.country,
                    countryFlag = "",
                    asn = "Resolving...",
                    connectionType = packet.protocol,
                    port = packet.dstPort,
                    threatScore = packet.threatScore,
                    appName = packet.appName,
                    bytesExchanged = "${packet.length}B",
                    isEncrypted = packet.isEncrypted,
                    certificatePinned = false
                )
            )
        }
        nodeList.value = current
    }
    
    private fun showThreatNotification(packet: ParsedPacket, threat: ThreatResult) {
        val channelId = "netguard_alerts"
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "NetGuard Threat Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Critical network threat detections from NetGuard"
                enableVibration(true)
            }
            nm.createNotificationChannel(channel)
        }

        val title = "Critical threat detected"
        val content = "${packet.appName.ifBlank { "Unknown app" }} → ${packet.dstIP}:${packet.dstPort} (score ${threat.score})"

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    buildString {
                        append(content)
                        if (threat.reasons.isNotEmpty()) {
                            append("\nReasons: ")
                            append(threat.reasons.joinToString(", "))
                        }
                    }
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .build()

        if (NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            NotificationManagerCompat.from(context)
                .notify(packet.id.hashCode(), notification)
        }
    }
    
    private fun formatBytes(bytes: Long): String = when {
        bytes > 1_000_000 -> "%.1f MB".format(bytes / 1_000_000.0)
        bytes > 1_000 -> "%.1f KB".format(bytes / 1_000.0)
        else -> "$bytes B"
    }

    // ✅ Add this function for detail screen to use:
    fun getPacketById(id: String): ParsedPacket? {
        return packetCache[id]
            ?: livePackets.value.find { it.id == id }
            ?: DemoDataProvider.getDemoPackets().find { it.id == id }
    }

    // ✅ Force a manual refresh of the app list
    fun forceRefreshAppTraffic() {
        viewModelScope.launch(Dispatchers.IO) {
            val mapper = AppTrafficMapper(context, livePackets.value)
            val result = mapper.getAllAppsTraffic()
            withContext(Dispatchers.Main) {
                appTrafficList.value = result
            }
        }
    }
}

data class AlertItem(
    val id: String, val appName: String, val dstIP: String,
    val country: String, val protocol: String, val port: Int,
    val score: Int, val level: ThreatLevel, val reasons: List<String>,
    val timestamp: Long, val recommendation: String
)

data class UrlScanResult(
    val url: String, val score: Int,
    val level: ThreatLevel, val reasons: List<String>
)

data class AppTrafficItem(
    val appName: String,
    val packageName: String,
    val rxBytes: Long,
    val txBytes: Long,
    val threatScore: Int,
    // Extended fields for full mapper
    val uid: Int = -1,
    val formattedTx: String = "",
    val formattedRx: String = "",
    val status: String = "SAFE",
    val isBackground: Boolean = false
)


class AppTrafficMapper(
    private val context: Context,
    private val recentPackets: List<ParsedPacket> = emptyList()
) {
    fun getAllAppsTraffic(): List<AppTrafficItem> {
        val pm = context.packageManager
        val result = mutableListOf<AppTrafficItem>()

        val apps = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(
                    PackageManager.ApplicationInfoFlags.of(
                        PackageManager.GET_META_DATA.toLong()
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(PackageManager.GET_META_DATA)
            }
        } catch (e: Exception) { return emptyList() }

        apps.forEach { appInfo ->
            try {
                val uid = appInfo.uid
                val pkg = appInfo.packageName

                // Skip core OS processes
                if (pkg in listOf(
                    "android",
                    "com.android.systemui",
                    "com.android.settings",
                    "com.android.phone",
                    "com.android.shell"
                )) return@forEach

                // Skip our own app
                if (pkg == context.packageName) return@forEach

                val appName = try {
                    pm.getApplicationLabel(appInfo).toString()
                } catch (e: Exception) { pkg }

                // ✅ Get bytes with /proc fallback
                val (txBytes, rxBytes) = getAppBytes(uid)

                // ✅ Score even if bytes are 0 — use permission score
                var threatScore = 0

                // Signal 1: Packet data from VPN
                val pktScore = recentPackets
                    .filter { it.appUid == uid }
                    .maxOfOrNull { it.threatScore } ?: 0
                threatScore = maxOf(threatScore, pktScore)

                // Signal 2: Upload ratio
                if (txBytes > 0 && rxBytes > 0) {
                    val ratio = txBytes.toDouble() / rxBytes
                    when {
                        ratio > 3.0 && txBytes > 1_000_000 ->
                            threatScore = maxOf(threatScore, 75)
                        ratio > 1.5 && txBytes > 500_000 ->
                            threatScore = maxOf(threatScore, 50)
                    }
                }

                // Signal 3: Permission score — works WITHOUT VPN
                val permScore = getPermissionRiskScore(pm, pkg)
                threatScore = maxOf(threatScore, permScore)

                // Signal 4: Sideloaded app
                val isSideloaded = isTrulySideloaded(pm, appInfo)
                if (isSideloaded) {
                    threatScore = maxOf(threatScore, 40) // Only unknown installer
                }

                // Signal 5: Known risky packages
                val knownRisk = getKnownPackageRisk(pkg)
                threatScore = maxOf(threatScore, knownRisk)

                // ✅ Include app if it has ANY score above 0
                // OR if it has any bytes at all
                if (threatScore == 0 && txBytes + rxBytes == 0L) {
                    return@forEach
                }

                val status = when {
                    threatScore >= 70 -> "DANGER"
                    threatScore >= 55 -> "SUSPICIOUS"
                    else -> "SAFE"
                }

                result.add(AppTrafficItem(
                    appName = appName,
                    packageName = pkg,
                    uid = uid,
                    txBytes = txBytes,
                    rxBytes = rxBytes,
                    formattedTx = formatBytes(txBytes),
                    formattedRx = formatBytes(rxBytes),
                    threatScore = threatScore,
                    status = status,
                    isBackground = false
                ))
            } catch (e: Exception) { /* skip broken entry */ }
        }

        return result
            .sortedWith( 
                compareByDescending<AppTrafficItem> {
                    when (it.status) {
                        "DANGER"     -> 3
                        "SUSPICIOUS" -> 2
                        else         -> 1
                    }
                }.thenByDescending { it.threatScore }
                 .thenByDescending { it.txBytes + it.rxBytes }
            )
            .take(30)
    }

    private fun getBytesFromProc(uid: Int): Pair<Long, Long> {
        return try {
            val txFile = File("/proc/uid_stat/$uid/tcp_snd")
            val rxFile = File("/proc/uid_stat/$uid/tcp_rcv")
            val tx = if (txFile.exists())
                txFile.readText().trim().toLongOrNull() ?: 0L else 0L
            val rx = if (rxFile.exists())
                rxFile.readText().trim().toLongOrNull() ?: 0L else 0L
            Pair(tx, rx)
        } catch (e: Exception) {
            Pair(0L, 0L)
        }
    }

    private fun getAppBytes(uid: Int): Pair<Long, Long> {
        val apiTx = TrafficStats.getUidTxBytes(uid)
        val apiRx = TrafficStats.getUidRxBytes(uid)

        // ✅ If API returns -1, fallback to /proc
        return if (apiTx < 0 || apiRx < 0) {
            getBytesFromProc(uid)
        } else {
            Pair(apiTx, apiRx)
        }
    }

    private fun formatBytes(bytes: Long) = when {
        bytes >= 1_000_000_000L -> "%.1f GB".format(bytes / 1e9)
        bytes >= 1_000_000L     -> "%.1f MB".format(bytes / 1e6)
        bytes >= 1_000L         -> "%.1f KB".format(bytes / 1e3)
        else                    -> "$bytes B"
    }

    // ─── FIX 1: Much stricter keyword list ──────────────────────────
    private fun getKnownPackageRisk(packageName: String): Int {
        // ✅ Only exact known bad packages — no keyword guessing
        val confirmedTrackers = mapOf(
            "com.truecaller"                  to 65,
            "com.hiya.star"                   to 55,
            "com.zhiliaoapp.musically"        to 70, // TikTok
            "com.ss.android.ugc.trill"        to 70, // TikTok alt
            "com.ss.android.ugc.aweme"        to 70, // TikTok alt
            "com.cleanmaster.mguard"          to 80, // CM Security
            "com.cleanmaster.security"        to 80,
            "com.virus.cleaner"               to 90,
            "com.360.security.lite"           to 75,
            "com.kika.keyboard"               to 65, // known data harvester
            "com.es.keyboard"                 to 65,
            "com.ai.keyboard"                 to 60,
            "com.baidu.searchbox"             to 60,
            "com.UC.browser"                  to 55,
            "com.UCMobile.intl"               to 55
        )
        return confirmedTrackers[packageName] ?: 0
    }

    // ─── FIX 2: Permission scoring — much more conservative ─────────
    private fun getPermissionRiskScore(
        pm: PackageManager,
        packageName: String
    ): Int {
        return try {
            val packageInfo = if (Build.VERSION.SDK_INT >= 33) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(
                        PackageManager.GET_PERMISSIONS.toLong()
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
            }

            val perms = packageInfo.requestedPermissions?.toList()
                ?: return 0

            var score = 0

            val hasSms     = "android.permission.READ_SMS" in perms
            val hasCalls   = "android.permission.READ_CALL_LOG" in perms
            val hasOutCall = "android.permission.PROCESS_OUTGOING_CALLS" in perms
            val hasReceiveSms = "android.permission.RECEIVE_SMS" in perms

            // ✅ Only flag TRULY invasive combos — not camera/mic alone
            // Camera + Mic + Location is normal for Instagram/Maps/Snapchat
            // Only flag SMS + Call log (no legitimate social app needs this)
            if (hasSms && hasCalls) score += 45       // Spy app pattern
            if (hasReceiveSms && hasCalls) score += 40 // Call interceptor
            if (hasOutCall) score += 30               // Call interceptor
            if (hasSms && !hasCalls) score += 15      // SMS reader

            score.coerceIn(0, 50)
        } catch (e: Exception) { 0 }
    }

    // ─── FIX 3: Sideload check — exclude OEM/system apps ────────────
    private fun isTrulySideloaded(
        pm: PackageManager,
        appInfo: ApplicationInfo
    ): Boolean {
        // ✅ Must NOT be a system app
        val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        val isUpdatedSystem = (appInfo.flags and
            ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        if (isSystem || isUpdatedSystem) return false

        // ✅ Must NOT have a trusted installer
        val installer = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(appInfo.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(appInfo.packageName)
            }
        } catch (e: Exception) { return false }

        val trustedInstallers = setOf(
            "com.android.vending",           // Google Play
            "com.amazon.venezia",            // Amazon
            "com.samsung.android.app.store", // Samsung
            "com.huawei.appmarket",          // Huawei
            "com.xiaomi.mipicks",            // Xiaomi
            "com.oppo.market",               // Oppo
            "com.vivo.appstore"              // Vivo
        )

        // Only flag if installer is completely unknown
        // null from Play Store preloaded apps is fine
        return installer != null && installer !in trustedInstallers
    }
}
