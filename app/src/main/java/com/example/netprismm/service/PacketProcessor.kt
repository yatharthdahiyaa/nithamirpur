package com.example.netprismm.service

import android.content.Context
import android.content.pm.PackageManager
import com.example.netprismm.data.ParsedPacket
import java.io.File

object PacketProcessor {

    fun classifyProtocol(packet: ParsedPacket): String {
        return when {
            packet.dstPort == 53 || packet.srcPort == 53 -> "DNS"
            packet.dstPort == 853 -> "DNS-over-TLS"
            packet.dstPort == 443 || packet.srcPort == 443 -> "HTTPS"
            packet.dstPort == 80 || packet.srcPort == 80 -> "HTTP ⚠"
            packet.dstPort == 8080 -> "HTTP-ALT"
            packet.dstPort == 22 -> "SSH"
            packet.dstPort == 21 -> "FTP ⚠"
            packet.dstPort == 25 || packet.dstPort == 587 -> "SMTP"
            packet.dstPort == 4444 -> "‼ DANGER PORT"
            packet.dstPort == 1337 || packet.dstPort == 31337 -> "‼ HACKER PORT"
            packet.dstPort == 5555 -> "‼ ADB PORT (Remote Debug)"
            packet.protocol == "UDP" -> "UDP"
            packet.protocol == "TCP" -> "TCP"
            else -> "UNKNOWN :${packet.dstPort}"
        }
    }

    object AppResolver {

        private val cache = HashMap<Int, AppInfo>()

        fun resolve(context: Context, uid: Int): AppInfo {
            cache[uid]?.let { return it }

            // ✅ Special system UIDs
            val systemUids = mapOf(
                0 to AppInfo("Kernel", "kernel"),
                1000 to AppInfo("Android System", "android"),
                1001 to AppInfo("Phone/Radio", "com.android.phone"),
                9999 to AppInfo("Unknown System", "system")
            )
            systemUids[uid]?.let {
                cache[uid] = it
                return it
            }

            return try {
                val pm = context.packageManager
                val packages = pm.getPackagesForUid(uid)
                if (!packages.isNullOrEmpty()) {
                    val pkg = packages[0]
                    val appName = try {
                        val appInfo = pm.getApplicationInfo(pkg, 0)
                        pm.getApplicationLabel(appInfo).toString()
                    } catch (e: Exception) { pkg }
                    val result = AppInfo(appName, pkg)
                    cache[uid] = result
                    result
                } else {
                    AppInfo("UID:$uid", "unknown.$uid")
                }
            } catch (e: Exception) {
                AppInfo("UID:$uid", "unknown.$uid")
            }
        }

        data class AppInfo(val name: String, val packageName: String)
    }

    object UidResolver {

        // ✅ Check ALL 4 proc files — covers background IPv4 + IPv6, TCP + UDP
        fun getUidForPacket(
            srcIP: String, srcPort: Int,
            dstIP: String, dstPort: Int,
            protocol: String
        ): Int {
            val procFiles = when (protocol) {
                "TCP" -> listOf("/proc/net/tcp", "/proc/net/tcp6")
                "UDP" -> listOf("/proc/net/udp", "/proc/net/udp6")
                else  -> listOf("/proc/net/tcp", "/proc/net/tcp6",
                                "/proc/net/udp", "/proc/net/udp6")
            }

            for (path in procFiles) {
                val uid = scanProcFile(path, srcPort, dstPort)
                if (uid >= 0) return uid
            }
            return -1
        }

        private fun scanProcFile(path: String, srcPort: Int, dstPort: Int): Int {
            return try {
                File(path).useLines { lines ->
                    for (line in lines) {
                        val parts = line.trim().split(Regex("\\s+"))
                        if (parts.size >= 8) {
                            // Format: "local_address rem_address st tx_queue rx_queue tr tm->when retrnsmt uid"
                            val localPort = parts[1].substringAfter(":").toIntOrNull(16) ?: continue
                            val remPort = parts[2].substringAfter(":").toIntOrNull(16) ?: continue
                            val uid = parts[7].toIntOrNull() ?: continue

                            if (localPort == srcPort || remPort == dstPort) {
                                return@useLines uid // ✅ Local return from lambda is allowed
                            }
                        }
                    }
                    -1
                }
            } catch (e: Exception) {
                android.util.Log.e("NetGuard", "Cannot read $path: ${e.message}")
                -1
            }
        }
    }

    val knownRanges = mapOf(
        "8.8" to "🇺🇸 United States (Google)",
        "1.1" to "🇺🇸 United States (Cloudflare)",
        "142.250" to "🇺🇸 United States (Google)",
        "31.13" to "🇺🇸 United States (Meta/Facebook)",
        "157.240" to "🇺🇸 United States (Meta)",
        "185.234" to "🇷🇺 Russia",
        "91.108" to "🇳🇱 Netherlands (Telegram)",
        "103.199" to "🇸🇬 Singapore",
        "103.58" to "🇮🇳 India",
        "52." to "🇺🇸 United States (Amazon AWS)",
        "13." to "🇺🇸 United States (Amazon AWS)",
        "34." to "🇺🇸 United States (Google Cloud)",
        "104." to "🇺🇸 United States (Cloudflare/Various)",
        "172.217" to "🇺🇸 United States (Google)",
        "17." to "🇺🇸 United States (Apple)",
        "23." to "🇺🇸 United States (Akamai)"
    )

    fun getCountryFromIP(ip: String): String {
        val parts = ip.split(".")
        if (parts.size >= 2) {
            val firstTwo = "${parts[0]}.${parts[1]}"
            val firstOne = "${parts[0]}."
            
            if (knownRanges.containsKey(firstTwo)) {
                return knownRanges[firstTwo]!!
            } else if (knownRanges.containsKey(firstOne)) {
                return knownRanges[firstOne]!!
            }
        }
        return "🌐 Unknown"
    }

    val maliciousIPs = setOf(
        "185.234.219.47", "91.108.4.0", "45.142.212.0",
        "194.165.16.0", "185.220.101.0", "171.25.193.0",
        "192.42.116.0", "89.234.157.0"
    )

    fun isMaliciousIP(ip: String): Boolean = 
        maliciousIPs.any { ip.startsWith(it.substringBefore(".0")) }

    private fun calculateQuickScore(packet: ParsedPacket, isMalicious: Boolean): Int {
        var score = 0
        if (isMalicious) score += 80
        if (packet.dstPort == 80 || packet.srcPort == 80) score += 20
        if (packet.dstPort == 21) score += 30
        if (packet.dstPort == 4444 || packet.dstPort == 1337 || packet.dstPort == 31337) score += 95
        return score.coerceAtMost(100)
    }

    private fun scoreToLevel(score: Int): String {
        return when {
            score >= 75 -> "DANGER"
            score >= 40 -> "WARNING"
            else -> "SAFE"
        }
    }

    suspend fun processPacket(context: Context, raw: ParsedPacket): ParsedPacket {
        val uid = UidResolver.getUidForPacket(raw.srcIP, raw.srcPort, raw.dstIP, raw.dstPort, raw.protocol)
        val appInfo = AppResolver.resolve(context, uid)
        val appName = appInfo.name
        val pkg = appInfo.packageName
        val protocol = classifyProtocol(raw)
        val country = getCountryFromIP(raw.dstIP)
        val isMalicious = isMaliciousIP(raw.dstIP)
        val isEncrypted = raw.dstPort == 443 || raw.dstPort == 853
        
        return raw.copy(
            appName = appName,
            packageName = pkg,
            appUid = uid,
            domain = raw.domain,
            protocol = protocol,
            country = country,
            isEncrypted = isEncrypted,
            threatScore = calculateQuickScore(raw, isMalicious),
            threatLevel = scoreToLevel(calculateQuickScore(raw, isMalicious))
        )
    }
}
