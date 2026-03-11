package com.example.netprismm.service

import com.example.netprismm.data.ParsedPacket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object UnknownAppAnalyzer {

    data class BehaviorReport(
        val appName: String,
        val packageName: String,
        val totalIpCount: Int,
        val uniqueCountries: List<String>,
        val suspiciousIpCount: Int,
        val unencryptedCount: Int,
        val dnsQueriesPerMin: Int,
        val uploadDownloadRatio: Double,
        val contactedBeforeUserInteraction: Boolean,
        val behaviorFlags: List<BehaviorFlag>,
        val overallVerdict: String,
        val threatScore: Int
    )

    data class BehaviorFlag(
        val type: String,
        val severity: String,   // LOW / MEDIUM / HIGH / CRITICAL
        val description: String,
        val evidence: String
    )

    fun analyzeUnknownApp(
        packageName: String,
        packets: List<ParsedPacket>,
        appProfile: AppLegitimacyChecker.AppProfile
    ): BehaviorReport {

        val appPackets = packets.filter {
            it.packageName == packageName || it.appName == appProfile.appName
        }

        val flags = mutableListOf<BehaviorFlag>()
        var threatScore = appProfile.riskScore

        // ─── BEHAVIOR 1: Contacts IPs before user opens app ───
        val startupPackets = appPackets
            .filter { it.timestamp < (appProfile.firstInstallTime + 30_000) }
        if (startupPackets.isNotEmpty()) {
            flags.add(BehaviorFlag(
                type = "STARTUP_BEACON",
                severity = "HIGH",
                description = "App contacted servers before user interaction",
                evidence = "First contact: ${startupPackets.first().dstIP} " +
                    "at ${formatTime(startupPackets.first().timestamp)}"
            ))
            threatScore += 20
        }

        // ─── BEHAVIOR 2: Multiple country contacts ─────────────
        val countries = appPackets.map { it.country }.distinct()
        if (countries.size > 3) {
            flags.add(BehaviorFlag(
                type = "MULTI_COUNTRY_CONTACT",
                severity = "MEDIUM",
                description = "App contacted servers in ${countries.size} countries",
                evidence = countries.joinToString(", ")
            ))
            threatScore += 15
        }

        // ─── BEHAVIOR 3: High upload ratio ────────────────────
        val uploadBytes = appPackets
            .filter { it.direction == "OUTBOUND" }
            .sumOf { it.length.toLong() }
        val downloadBytes = appPackets
            .filter { it.direction == "INBOUND" }
            .sumOf { it.length.toLong() }
        val ratio = if (downloadBytes > 0)
            uploadBytes.toDouble() / downloadBytes else 0.0

        if (ratio > 2.0 && uploadBytes > 500_000) {
            flags.add(BehaviorFlag(
                type = "DATA_EXFILTRATION_PATTERN",
                severity = "CRITICAL",
                description = "Upload (${formatBytes(uploadBytes)}) >> " +
                    "Download (${formatBytes(downloadBytes)})",
                evidence = "Ratio: ${String.format("%.1f", ratio)}x — " +
                    "normal apps download more than upload"
            ))
            threatScore += 30
        }

        // ─── BEHAVIOR 4: Unencrypted transmission ─────────────
        val httpPackets = appPackets.filter { it.dstPort == 80 }
        if (httpPackets.isNotEmpty()) {
            flags.add(BehaviorFlag(
                type = "UNENCRYPTED_TRANSMISSION",
                severity = "HIGH",
                description = "App sending data without encryption",
                evidence = "${httpPackets.size} HTTP packets detected " +
                    "to ${httpPackets.map { it.dstIP }.distinct().size} servers"
            ))
            threatScore += 20
        }

        // ─── BEHAVIOR 5: C2 port contact ──────────────────────
        val c2Ports = listOf(4444, 1337, 31337, 6666, 9999, 8888)
        val c2Packets = appPackets.filter { it.dstPort in c2Ports }
        if (c2Packets.isNotEmpty()) {
            flags.add(BehaviorFlag(
                type = "C2_COMMUNICATION",
                severity = "CRITICAL",
                description = "App contacting known C2/backdoor ports",
                evidence = "Ports used: ${c2Packets.map { it.dstPort }
                    .distinct().joinToString(", ")}"
            ))
            threatScore += 40
        }

        // ─── BEHAVIOR 6: DNS Tunneling ─────────────────────────
        val dnsPackets = appPackets.filter { it.dstPort == 53 }
        val dnsPerMin = dnsPackets.size
        if (dnsPerMin > 20) {
            flags.add(BehaviorFlag(
                type = "DNS_TUNNELING",
                severity = "HIGH",
                description = "Abnormally high DNS query rate",
                evidence = "$dnsPerMin DNS queries detected — " +
                    "normal app: 2-5/min"
            ))
            threatScore += 20
        }

        // ─── BEHAVIOR 7: IP Validation for each unique IP ─────
        val uniqueIPs = appPackets.map { it.dstIP }.distinct()
        var suspiciousIpCount = 0

        uniqueIPs.forEach { ip ->
            val validation = IpValidator.validateIP(
                ip = ip,
                appName = appProfile.appName,
                dstPort = appPackets.find { it.dstIP == ip }?.dstPort ?: 443
            )
            if (validation.verdict in listOf(
                IpValidator.Verdict.SUSPICIOUS,
                IpValidator.Verdict.LIKELY_MALICIOUS,
                IpValidator.Verdict.CONFIRMED_MALICIOUS
            )) {
                suspiciousIpCount++
                if (validation.verdict ==
                    IpValidator.Verdict.CONFIRMED_MALICIOUS) {
                    flags.add(BehaviorFlag(
                        type = "MALICIOUS_IP_CONTACT",
                        severity = "CRITICAL",
                        description = "Contact with confirmed malicious IP",
                        evidence = "IP: $ip — ${validation.reasons.firstOrNull()}"
                    ))
                    threatScore += 35
                }
            }
        }

        val finalScore = threatScore.coerceIn(0, 100)

        val verdict = when {
            finalScore >= 80 -> "🚨 HIGHLY SUSPICIOUS — Likely Malware"
            finalScore >= 60 -> "⚠ SUSPICIOUS — Investigate Immediately"
            finalScore >= 40 -> "⚠ MODERATE RISK — Monitor Closely"
            finalScore >= 20 -> "ℹ LOW RISK — Some Unusual Behavior"
            else             -> "✅ APPEARS SAFE — Normal Behavior"
        }

        return BehaviorReport(
            appName = appProfile.appName,
            packageName = packageName,
            totalIpCount = uniqueIPs.size,
            uniqueCountries = countries,
            suspiciousIpCount = suspiciousIpCount,
            unencryptedCount = httpPackets.size,
            dnsQueriesPerMin = dnsPerMin,
            uploadDownloadRatio = ratio,
            contactedBeforeUserInteraction = startupPackets.isNotEmpty(),
            behaviorFlags = flags,
            overallVerdict = verdict,
            threatScore = finalScore
        )
    }

    private fun formatBytes(bytes: Long) = when {
        bytes >= 1_000_000L -> "%.1f MB".format(bytes / 1e6)
        bytes >= 1_000L     -> "%.1f KB".format(bytes / 1e3)
        else                -> "$bytes B"
    }

    private fun formatTime(ms: Long): String {
        val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        return sdf.format(Date(ms))
    }
}
