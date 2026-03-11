package com.example.netprismm.data

import com.example.netprismm.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class IpReputation(
    val ip: String,
    val abuseScore: Int,
    val countryCode: String,
    val isp: String,
    val domain: String,
    val totalReports: Int,
    val lastReportedAt: String,
    val isWhitelisted: Boolean,
    val usageType: String,
    val abuseCategories: List<String>
) {
    companion object {
        fun safe(ip: String) = IpReputation(ip, 0, "US", "Known Safe", "", 0, "Never", true, "Content Delivery Network", emptyList())
        fun unknown(ip: String) = IpReputation(ip, -1, "??", "Unknown", "", 0, "Never", false, "Unknown", emptyList())
    }
}

class IpReputationRepository {

    private val cache = HashMap<String, IpReputation>()
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    suspend fun getReputation(ip: String): IpReputation = withContext(Dispatchers.IO) {
        // Return cached result if available
        cache[ip]?.let { return@withContext it }
        
        // Skip private/local IPs
        if (isPrivateIP(ip)) return@withContext IpReputation.safe(ip)
        
        try {
            val apiKey = BuildConfig.ABUSE_API_KEY
            if (apiKey.isEmpty()) {
                android.util.Log.w("IpReputation", "ABUSEIPDB_API_KEY is not configured; returning UNKNOWN reputation for $ip")
                return@withContext IpReputation.unknown(ip)
            }

            val request = Request.Builder()
                .url("https://api.abuseipdb.com/api/v2/check?ipAddress=$ip&maxAgeInDays=90&verbose")
                .addHeader("Key", apiKey)
                .addHeader("Accept", "application/json")
                .build()
            
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                android.util.Log.w("IpReputation", "AbuseIPDB request failed (${response.code}) for $ip")
                return@withContext IpReputation.unknown(ip)
            }
            
            val json = JSONObject(response.body!!.string()).getJSONObject("data")
            
            val result = IpReputation(
                ip = ip,
                abuseScore = json.getInt("abuseConfidenceScore"),
                countryCode = json.optString("countryCode", "Unknown"),
                isp = json.optString("isp", "Unknown"),
                domain = json.optString("domain", ""),
                totalReports = json.getInt("totalReports"),
                lastReportedAt = json.optString("lastReportedAt", "Never"),
                isWhitelisted = json.optBoolean("isWhitelisted", false),
                usageType = json.optString("usageType", "Unknown"),
                abuseCategories = parseCategories(json)
            )
            cache[ip] = result
            result
        } catch (e: Exception) {
            android.util.Log.e("IpReputation", "Error fetching reputation for $ip: ${e.message}")
            IpReputation.unknown(ip)
        }
    }
    
    private fun parseCategories(json: JSONObject): List<String> {
        // Map AbuseIPDB category IDs to human-readable names
        val categoryMap = mapOf(
            1 to "DNS Compromise", 2 to "DNS Poisoning",
            3 to "Fraud Orders", 4 to "DDoS Attack",
            5 to "FTP Brute Force", 6 to "Ping of Death",
            7 to "Phishing", 8 to "Fraud VoIP",
            9 to "Open Proxy", 10 to "Web Spam",
            11 to "Email Spam", 12 to "Blog Spam",
            13 to "VPN IP", 14 to "Port Scan",
            15 to "Hacking", 16 to "SQL Injection",
            17 to "Spoofing", 18 to "Brute Force",
            19 to "Bad Web Bot", 20 to "Exploited Host",
            21 to "Web App Attack", 22 to "SSH",
            23 to "IoT Targeted"
        )
        return try {
            val arr = json.getJSONArray("reports")
            (0 until arr.length())
                .flatMap { i ->
                    val cats = arr.getJSONObject(i).getJSONArray("categories")
                    (0 until cats.length()).map { cats.getInt(it) }
                }
                .distinct()
                .mapNotNull { categoryMap[it] }
        } catch (e: Exception) { emptyList() }
    }
    
    private fun isPrivateIP(ip: String): Boolean {
        return ip.startsWith("10.") || ip.startsWith("192.168.") ||
               ip.startsWith("172.") || ip == "127.0.0.1" ||
               ip.startsWith("10.0.0")
    }
}
