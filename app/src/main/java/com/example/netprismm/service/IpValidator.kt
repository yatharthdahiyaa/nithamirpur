package com.example.netprismm.service

object IpValidator {

    enum class Verdict {
        SAFE,
        SUSPICIOUS,
        LIKELY_MALICIOUS,
        CONFIRMED_MALICIOUS,
        UNKNOWN
    }

    data class ValidationResult(
        val ip: String,
        val verdict: Verdict,
        val reasons: List<String>,
        val riskScore: Int
    )

    fun validateIP(ip: String, appName: String, dstPort: Int): ValidationResult {
        val reasons = mutableListOf<String>()
        var riskScore = 0

        // ─── CHECK 1: Known Malicious Ports ───────────────────
        val c2Ports = listOf(4444, 1337, 31337, 6666, 9999, 8888)
        if (dstPort in c2Ports) {
            riskScore += 45
            reasons.add("Connection to high-risk port: $dstPort (Common C2/Backdoor)")
        }

        // ─── CHECK 2: Localhost/Private Network ───────────────
        if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip == "127.0.0.1") {
            return ValidationResult(ip, Verdict.SAFE, listOf("Internal/Local network traffic"), 0)
        }

        // ─── CHECK 3: Suspicious IP Patterns (Simulated Feed) ──
        // In a real app, this would query a local DB or API
        val suspiciousPrefixes = listOf("185.", "45.", "103.", "104.", "141.")
        if (suspiciousPrefixes.any { ip.startsWith(it) }) {
            riskScore += 25
            reasons.add("IP originates from high-risk hosting/VPN range")
        }

        // ─── CHECK 4: Protocol/Port Mismatch ──────────────────
        if (dstPort == 80 && !appName.contains("Browser", ignoreCase = true)) {
            riskScore += 15
            reasons.add("Non-browser app sending unencrypted HTTP data")
        }

        val verdict = when {
            riskScore >= 70 -> Verdict.CONFIRMED_MALICIOUS
            riskScore >= 50 -> Verdict.LIKELY_MALICIOUS
            riskScore >= 30 -> Verdict.SUSPICIOUS
            riskScore >= 10 -> Verdict.SAFE // Minor flags but likely okay
            else            -> Verdict.SAFE
        }

        return ValidationResult(
            ip = ip,
            verdict = verdict,
            reasons = if (reasons.isEmpty()) listOf("No immediate threats detected") else reasons,
            riskScore = riskScore.coerceIn(0, 100)
        )
    }
}
