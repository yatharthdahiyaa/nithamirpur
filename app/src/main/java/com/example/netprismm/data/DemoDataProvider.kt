package com.example.netprismm.data

import com.example.netprismm.service.ThreatLevel
import com.example.netprismm.viewmodel.AlertItem
import com.example.netprismm.viewmodel.AppTrafficItem
import com.example.netprismm.ui.screens.NetworkNode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.UUID

object DemoDataProvider {

    fun getDemoPackets(): List<ParsedPacket> = listOf(
        ParsedPacket("1","10.0.0.2","185.234.219.47",54231,4444,"TCP",
            1420,System.currentTimeMillis()-1000,"OUTBOUND",
            "PUBG Mobile","com.pubg.mobile",10234,null,89,"CRITICAL","🇷🇺 Russia",false),
        ParsedPacket("2","10.0.0.2","31.13.84.36",52341,443,"HTTPS",
            890,System.currentTimeMillis()-2000,"OUTBOUND",
            "Facebook","com.facebook.katana",10235,null,62,"HIGH",
            "🇺🇸 United States",true),
        ParsedPacket("3","10.0.0.2","45.142.212.50",55231,8080,"HTTP",
            2048,System.currentTimeMillis()-3000,"OUTBOUND",
            "Unknown App","com.unknown.app",10241,null,91,"CRITICAL",
            "🌐 Unknown",false),
        ParsedPacket("4","10.0.0.2","103.58.130.10",51234,53,"DNS",
            120,System.currentTimeMillis()-4000,"OUTBOUND",
            "Truecaller","com.truecaller",10236,"api.truecaller.com",
            74,"HIGH","🇮🇳 India",false),
        ParsedPacket("5","10.0.0.2","142.250.183.46",49823,443,"HTTPS",
            340,System.currentTimeMillis()-5000,"OUTBOUND",
            "YouTube","com.google.android.youtube",10240,null,5,"SAFE",
            "🇺🇸 United States",true),
        ParsedPacket("6","10.0.0.2","91.108.4.165",48234,443,"HTTPS",
            560,System.currentTimeMillis()-6000,"OUTBOUND",
            "Telegram","org.telegram.messenger",10242,null,15,"SAFE",
            "🇳🇱 Netherlands",true),
        ParsedPacket("7","10.0.0.2","103.199.16.54",53891,4444,"TCP",
            3200,System.currentTimeMillis()-7000,"OUTBOUND",
            "Free VPN App","com.freevpn.proxy",10239,null,95,"CRITICAL",
            "🇨🇳 China",false),
        ParsedPacket("8","10.0.0.2","17.57.144.1",50123,443,"HTTPS",
            780,System.currentTimeMillis()-8000,"OUTBOUND",
            "WhatsApp","com.whatsapp",10238,null,12,"SAFE",
            "🇺🇸 United States",true),
    )

    fun getDemoApps(): List<AppTrafficItem> = listOf(
        AppTrafficItem("PUBG Mobile","com.pubg.mobile", 45_200_000, 12_400_000, 89, 10234, "12.4 MB", "45.2 MB", "DANGER", true),
        AppTrafficItem("Free VPN App","com.freevpn.proxy", 2_100_000, 45_000_000, 95, 10239, "45.0 MB", "2.1 MB", "DANGER", true),
        AppTrafficItem("Unknown App","com.unknown.app", 400_000, 8_900_000, 91, 10241, "8.9 MB", "0.4 MB", "DANGER", true),
        AppTrafficItem("Truecaller","com.truecaller", 1_200_000, 800_000, 74, 10236, "0.8 MB", "1.2 MB", "SUSPICIOUS", true),
        AppTrafficItem("Facebook","com.facebook.katana", 18_700_000, 3_100_000, 62, 10235, "3.1 MB", "18.7 MB", "SUSPICIOUS", false),
        AppTrafficItem("WhatsApp","com.whatsapp", 12_800_000, 4_200_000, 20, 10238, "4.2 MB", "12.8 MB", "SAFE", false),
        AppTrafficItem("Chrome","com.android.chrome", 82_100_000, 5_300_000, 15, 10237, "5.3 MB", "82.1 MB", "SAFE", false),
        AppTrafficItem("YouTube","com.google.android.youtube", 156_000_000, 1_200_000, 5, 10240, "1.2 MB", "156 MB", "SAFE", false),
    )

    fun getDemoNodes(): List<NetworkNode> = listOf(
        NetworkNode("n1","185.234.219.47","🇷🇺 Russia","🇷🇺",
            "AS47895 STARK-INDUSTRIES","TCP",4444,89,
            "PUBG Mobile","57.6 MB",false,false),
        NetworkNode("n2","103.199.16.54","🇨🇳 China","🇨🇳",
            "AS Unknown","TCP",4444,95,
            "Free VPN App","47.1 MB",false,false),
        NetworkNode("n3","45.142.212.50","🌐 Unknown","🌐",
            "AS Unknown","HTTP",8080,91,
            "Unknown App","9.3 MB",false,false),
        NetworkNode("n4","103.58.130.10","🇮🇳 India","🇮🇳",
            "AS132839 Truecaller","DNS",53,74,
            "Truecaller","2.0 MB",false,false),
        NetworkNode("n5","31.13.84.36","🇺🇸 United States","🇺🇸",
            "AS32934 Facebook Inc","HTTPS",443,62,
            "Facebook","18.7 MB",true,false),
        NetworkNode("n6","142.250.183.46","🇺🇸 United States","🇺🇸",
            "AS15169 Google LLC","HTTPS",443,5,
            "YouTube","156 MB",true,true),
        NetworkNode("n7","91.108.4.165","🇳🇱 Netherlands","🇳🇱",
            "AS62041 Telegram","HTTPS",443,15,
            "Telegram","12.8 MB",true,true),
    )

    fun getDemoAlerts(): List<AlertItem> = listOf(
        AlertItem("a1","PUBG Mobile","185.234.219.47","🇷🇺 Russia",
            "TCP",4444,89, ThreatLevel.CRITICAL,
            listOf("Known C2/RAT port 4444",
                "IP on threat intelligence feed",
                "Traffic 16.8σ above EWMA baseline",
                "Connection to high-risk region"),
            System.currentTimeMillis()-60000,
            "Block this connection immediately"),
        AlertItem("a2","Free VPN App","103.199.16.54","🇨🇳 China",
            "TCP",4444,95, ThreatLevel.CRITICAL,
            listOf("Upload (45MB) >> Download (2.1MB) — exfiltration",
                "Known C2 port 4444",
                "Connecting to Chinese server",
                "Z-Score: 22.3σ above baseline"),
            System.currentTimeMillis()-120000,
            "Uninstall immediately — confirmed spyware"),
        AlertItem("a3","Unknown App","45.142.212.50","🌐 Unknown",
            "HTTP",8080,91, ThreatLevel.CRITICAL,
            listOf("Unencrypted HTTP on port 8080",
                "Unknown server — not in any CDN",
                "App has no Play Store listing"),
            System.currentTimeMillis()-180000,
            "Block — unrecognized app sending plaintext data"),
        AlertItem("a4","Truecaller","103.58.130.10","🇮🇳 India",
            "DNS",53,74, ThreatLevel.HIGH,
            listOf("DNS Tunneling: 47 queries/min",
                "Contacts server before app opens",
                "EWMA DNS spike: 8.2σ above normal"),
            System.currentTimeMillis()-300000,
            "Restrict background data access"),
        AlertItem("a5","Facebook","31.13.84.36","🇺🇸 United States",
            "HTTPS",443,62, ThreatLevel.HIGH,
            listOf("Active while app was closed",
                "Contacted 8 tracking SDKs",
                "Microphone permission + network active"),
            System.currentTimeMillis()-600000,
            "Disable background data for this app"),
    )

    // ✅ Simulates LIVE packets arriving — used when demo mode is ON
    fun simulateLivePacketFlow(): Flow<ParsedPacket> = flow {
        val base = getDemoPackets()
        var index = 0
        while (true) {
            val next = base[index % base.size].copy(
                id = UUID.randomUUID().toString(),
                timestamp = System.currentTimeMillis(),
                length = (100..4000).random(),
                srcPort = (40000..65000).random()
            )
            emit(next)
            index++
            delay(600) // emit one packet every 600ms
        }
    }

    // ✅ Simulates PPS counter changing over time
    fun simulatePpsFlow(): Flow<Int> = flow {
        while (true) {
            emit((1..8).random())
            delay(1000)
        }
    }

    // ✅ Simulates threat level fluctuating
    fun simulateThreatFlow(): Flow<ThreatLevel> = flow {
        val levels = listOf(
            ThreatLevel.CRITICAL,
            ThreatLevel.CRITICAL,
            ThreatLevel.HIGH,
            ThreatLevel.CRITICAL,
            ThreatLevel.HIGH,
            ThreatLevel.MEDIUM
        )
        var i = 0
        while (true) {
            emit(levels[i % levels.size])
            i++
            delay(4000)
        }
    }
}
