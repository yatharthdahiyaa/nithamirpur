package com.example.netprismm.data

data class ParsedPacket(
    val id: String,
    val srcIP: String,
    val dstIP: String,
    val srcPort: Int,
    val dstPort: Int,
    val protocol: String,
    val length: Int,
    val timestamp: Long,
    val direction: String,
    var appName: String = "Unknown",
    var packageName: String = "Unknown",
    var appUid: Int = -1,
    var domain: String? = null,
    var threatScore: Int = 0,
    var threatLevel: String = "SAFE",
    var country: String = "Unknown",
    var isEncrypted: Boolean = false
)
