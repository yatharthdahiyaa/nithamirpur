package com.example.netprismm.service

import com.example.netprismm.data.ParsedPacket
import kotlin.math.abs
import kotlin.math.sqrt

class EwmaTracker(val alpha: Double = 0.3) {
    // EWMA state — one per metric per app
    private var ewmaPacketRate = 0.0   // packets per second
    private var ewmaByteRate = 0.0     // bytes per second
    private var ewmaDnsRate = 0.0      // DNS queries per second
    private var ewmaUniqueIPs = 0.0    // unique IPs per minute

    // Variance tracking for std deviation (Welford's online algorithm)
    private var count = 0
    private var meanBytes = 0.0
    private var M2bytes = 0.0  // sum of squared deviations

    // Update EWMA with new observation:
    fun updatePacketRate(newRate: Double) {
        ewmaPacketRate = if (count == 0) newRate
        else alpha * newRate + (1 - alpha) * ewmaPacketRate
    }

    fun updateByteRate(newBytes: Double) {
        // Update EWMA
        ewmaByteRate = if (count == 0) newBytes
        else alpha * newBytes + (1 - alpha) * ewmaByteRate

        // Update variance using Welford's online algorithm
        // (no need to store all historical values)
        count++
        val delta = newBytes - meanBytes
        meanBytes += delta / count
        val delta2 = newBytes - meanBytes
        M2bytes += delta * delta2
    }

    fun updateDnsRate(rate: Double) {
        ewmaDnsRate = alpha * rate + (1 - alpha) * ewmaDnsRate
    }

    fun updateUniqueIPs(count: Double) {
        ewmaUniqueIPs = alpha * count + (1 - alpha) * ewmaUniqueIPs
    }

    // Standard deviation of byte rate
    fun getByteStdDev(): Double {
        return if (count < 2) 0.0 else sqrt(M2bytes / (count - 1))
    }

    // Z-score: how many std deviations is current value from baseline?
    fun getByteZScore(currentBytes: Double): Double {
        val stdDev = getByteStdDev()
        return if (stdDev == 0.0) 0.0
        else abs(currentBytes - ewmaByteRate) / stdDev
    }

    // Is this observation anomalous?
    fun isByteAnomaly(currentBytes: Double, threshold: Double = 3.0): Boolean {
        return count >= 10 && // Need at least 10 observations for baseline
               getByteZScore(currentBytes) > threshold
    }

    fun isPacketRateAnomaly(currentRate: Double): Boolean {
        return count >= 10 &&
               currentRate > ewmaPacketRate * 4.0 // 4x spike
    }

    data class AnomalyReport(
        val isAnomaly: Boolean,
        val zScore: Double,
        val currentValue: Double,
        val baseline: Double,
        val stdDev: Double,
        val message: String
    )

    fun analyzeByteRate(currentBytes: Double): AnomalyReport {
        val zScore = getByteZScore(currentBytes)
        val isAnomaly = isByteAnomaly(currentBytes)
        return AnomalyReport(
            isAnomaly = isAnomaly,
            zScore = zScore,
            currentValue = currentBytes,
            baseline = ewmaByteRate,
            stdDev = getByteStdDev(),
            message = when {
                zScore > 5.0 -> "CRITICAL: Traffic ${zScore.toInt()}σ above baseline — likely exfiltration"
                zScore > 3.0 -> "HIGH: Unusual spike ${zScore.toInt()}σ above normal"
                zScore > 2.0 -> "MEDIUM: Elevated traffic ${zScore.toInt()}σ above baseline"
                else         -> "Normal traffic pattern"
            }
        )
    }
}

data class ThreatResult(
    val score: Int,
    val level: ThreatLevel,
    val reasons: List<String>,
    val recommendation: String
)

data class ThreatPattern(
    val type: String,
    val severity: ThreatLevel,
    val description: String,
    val affectedPorts: List<Int>
)

enum class ThreatLevel { SAFE, LOW, MEDIUM, HIGH, CRITICAL }

object ThreatEngine {

    // Existing per-app packet history (last 60s)
    private val packetHistory = HashMap<Int, MutableList<ParsedPacket>>()
    // EWMA per-app trackers
    private val appTrackers = HashMap<Int, EwmaTracker>()
    // Per-second byte history for each app (bytes/sec windows)
    private val appMetricHistory = HashMap<Int, MutableList<Long>>()
    private const val WINDOW_MS = 60_000L

    private fun getOrCreateTracker(uid: Int): EwmaTracker {
        return appTrackers.getOrPut(uid) { EwmaTracker(alpha = 0.3) }
    }

    fun calculateThreatScore(packet: ParsedPacket, isMaliciousIP: Boolean): ThreatResult {
        var score = 0
        val reasons = mutableListOf<String>()
        
        // Critical indicators (+35 each)
        if (isMaliciousIP) { 
            score += 35; reasons.add("IP listed on threat intelligence feed") 
        }
        if (packet.dstPort in listOf(4444, 1337, 31337, 6666, 9999, 6667, 4045)) { 
            score += 35; reasons.add("Known C2/RAT port: ${packet.dstPort}") 
        }
        if (packet.dstPort == 5555) { 
            score += 40; reasons.add("ADB debug port exposed remotely") 
        }
        
        // High indicators (+20 each)
        if (packet.dstPort == 80 || packet.dstPort == 8080) { 
            score += 20; reasons.add("Unencrypted HTTP traffic") 
        }
        if (packet.dstPort == 21) { 
            score += 20; reasons.add("FTP — credentials sent in plaintext") 
        }
        if (packet.country.contains("Russia") || packet.country.contains("Unknown") && packet.country != "🌐 Unknown") { 
            score += 15; reasons.add("Connection to high-risk region: ${packet.country}") 
        }
        
        // Medium indicators (+10 each)
        if (packet.dstPort !in listOf(80, 443, 53, 8080, 22, 25, 587, 993, 853)) { 
            score += 10; reasons.add("Non-standard destination port: ${packet.dstPort}") 
        }
        if (!packet.isEncrypted && packet.protocol == "TCP") { 
            score += 10; reasons.add("Unencrypted TCP connection") 
        }

        // EWMA-based anomaly bonus
        val (ewmaBonus, ewmaReasons) = calculateEwmaBonus(packet)
        val baseScore = score.coerceIn(0, 100)
        val finalScore = (baseScore + ewmaBonus).coerceIn(0, 100)
        reasons.addAll(ewmaReasons)

        return ThreatResult(
            score = finalScore,
            level = when {
                finalScore >= 80 -> ThreatLevel.CRITICAL
                finalScore >= 60 -> ThreatLevel.HIGH
                finalScore >= 40 -> ThreatLevel.MEDIUM
                finalScore >= 20 -> ThreatLevel.LOW
                else -> ThreatLevel.SAFE
            },
            reasons = reasons,
            recommendation = when {
                finalScore >= 80 -> "Block this connection immediately"
                finalScore >= 60 -> "Investigate — likely malicious"
                finalScore >= 40 -> "Monitor closely — suspicious behavior"
                else -> "No action required"
            }
        )
    }

    private fun calculateEwmaBonus(packet: ParsedPacket): Pair<Int, List<String>> {
        if (packet.appUid <= 0) return 0 to emptyList()

        val tracker = getOrCreateTracker(packet.appUid)
        val reasons = mutableListOf<String>()
        var bonus = 0

        // Use latest per-second byte rate if available, otherwise fall back to packet length
        val latestByteRate = appMetricHistory[packet.appUid]?.lastOrNull()?.toDouble()
        val currentBytes = latestByteRate ?: packet.length.toDouble()

        val byteAnalysis = tracker.analyzeByteRate(currentBytes)
        if (byteAnalysis.isAnomaly) {
            bonus += when {
                byteAnalysis.zScore > 5.0 -> 35
                byteAnalysis.zScore > 3.0 -> 25
                else                      -> 15
            }
            reasons.add(byteAnalysis.message)
        }

        if (tracker.isPacketRateAnomaly(1.0)) {
            bonus += 20
            reasons.add("Packet rate 4x above EWMA baseline")
        }

        return Pair(bonus.coerceAtMost(40), reasons)
    }

    fun processSecondWindow(packets: List<ParsedPacket>) {
        val now = System.currentTimeMillis()
        val lastSecond = packets.filter { now - it.timestamp < 1_000 }

        lastSecond.groupBy { it.appUid }
            .filterKeys { it > 0 }
            .forEach { (uid, appPackets) ->
                val tracker = getOrCreateTracker(uid)

                val packetRate = appPackets.size.toDouble()
                val byteRate = appPackets.sumOf { it.length }.toDouble()
                val dnsRate = appPackets.count { it.dstPort == 53 || it.srcPort == 53 }.toDouble()
                val uniqueIps = appPackets.map { it.dstIP }.distinct().size.toDouble()

                tracker.updatePacketRate(packetRate)
                tracker.updateByteRate(byteRate)
                tracker.updateDnsRate(dnsRate)
                tracker.updateUniqueIPs(uniqueIps)

                // Maintain sliding 60s window of per-second byte rates
                val history = appMetricHistory.getOrPut(uid) { mutableListOf() }
                history.add(byteRate.toLong())
                if (history.size > 60) {
                    history.removeAt(0)
                }

                // Also keep packetHistory in sync for pattern detection & app traffic
                val list = packetHistory.getOrPut(uid) { mutableListOf() }
                appPackets.forEach { pkt ->
                    if (list.none { it.id == pkt.id }) {
                        list.add(pkt)
                    }
                }
                list.removeAll { now - it.timestamp > WINDOW_MS }
            }
    }

    fun getByteAnomalyReportForPacket(packet: ParsedPacket): EwmaTracker.AnomalyReport? {
        if (packet.appUid <= 0) return null
        val tracker = appTrackers[packet.appUid] ?: return null
        val latestByteRate = appMetricHistory[packet.appUid]?.lastOrNull()?.toDouble()
        val currentBytes = latestByteRate ?: packet.length.toDouble()
        return tracker.analyzeByteRate(currentBytes)
    }

    fun addPacket(packet: ParsedPacket) {
        val now = System.currentTimeMillis()
        val list = packetHistory.getOrPut(packet.appUid) { mutableListOf() }
        list.add(packet)
        // Remove packets older than 60 seconds
        list.removeAll { now - it.timestamp > WINDOW_MS }
    }

    fun getPacketHistoryForUid(uid: Int): List<ParsedPacket> {
        return packetHistory[uid]?.toList() ?: emptyList()
    }

    private fun formatBytes(bytes: Long): String {
        return when {
            bytes >= 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
            bytes >= 1024 -> "${bytes / 1024} KB"
            else -> "$bytes B"
        }
    }

    fun detectPatterns(appUid: Int): List<ThreatPattern> {
        val packets = packetHistory[appUid] ?: return emptyList()
        val now = System.currentTimeMillis()
        val patterns = mutableListOf<ThreatPattern>()
        
        // PATTERN 1: Port Scan
        val last10s = packets.filter { now - it.timestamp < 10_000 }
        val uniquePorts = last10s.map { it.dstPort }.toSet()
        if (uniquePorts.size >= 5) {
            patterns.add(ThreatPattern(
                type = "PORT_SCAN",
                severity = ThreatLevel.HIGH,
                description = "App scanned ${uniquePorts.size} different ports in 10 seconds",
                affectedPorts = uniquePorts.toList()
            ))
        }
        
        // PATTERN 2: DNS Tunneling
        val dnsPackets = packets.filter { it.dstPort == 53 }
        if (dnsPackets.size > 20) {
            patterns.add(ThreatPattern(
                type = "DNS_TUNNELING",
                severity = ThreatLevel.HIGH,
                description = "Abnormal DNS query rate: ${dnsPackets.size} queries/min",
                affectedPorts = listOf(53)
            ))
        }
        
        // PATTERN 3: Data Exfiltration
        val totalUpload = packets.sumOf { if(it.direction=="OUTBOUND") it.length else 0 }
        val totalDownload = packets.sumOf { if(it.direction=="INBOUND") it.length else 0 }
        if (totalDownload > 0 && totalUpload > totalDownload * 3) {
            patterns.add(ThreatPattern(
                type = "DATA_EXFILTRATION",
                severity = ThreatLevel.CRITICAL,
                description = "Upload (${formatBytes(totalUpload.toLong())}) >> Download (${formatBytes(totalDownload.toLong())})",
                affectedPorts = emptyList()
            ))
        }
        
        // PATTERN 4: C2 Beaconing
        val suspiciousPackets = packets.filter { it.threatScore > 60 }
        val uniqueSuspiciousIPs = suspiciousPackets.map { it.dstIP }.toSet()
        if (uniqueSuspiciousIPs.isNotEmpty() && suspiciousPackets.size >= 3) {
            patterns.add(ThreatPattern(
                type = "C2_BEACONING",
                severity = ThreatLevel.CRITICAL,
                description = "Repeated contact with ${uniqueSuspiciousIPs.size} suspicious IP(s)",
                affectedPorts = suspiciousPackets.map { it.dstPort }.distinct()
            ))
        }
        
        // PATTERN 5: Cleartext Password Attempt
        val httpPkts = packets.filter { it.dstPort == 80 && it.direction == "OUTBOUND" }
        if (httpPkts.size > 5) {
            patterns.add(ThreatPattern(
                type = "CLEARTEXT_CREDENTIALS_RISK",
                severity = ThreatLevel.HIGH,
                description = "App sending data over HTTP — credentials may be exposed",
                affectedPorts = listOf(80)
            ))
        }
        
        return patterns
    }
}
