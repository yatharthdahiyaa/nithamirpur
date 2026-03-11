package com.example.netprismm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.netprismm.ui.theme.semanticWarning
import com.example.netprismm.ui.theme.semanticSafe
import com.example.netprismm.ui.theme.semanticDanger
import com.example.netprismm.viewmodel.NetGuardViewModel
import com.example.netprismm.ui.components.DemoBanner
import androidx.compose.ui.platform.LocalContext
import com.example.netprismm.ui.components.LivePacketChart
import kotlinx.coroutines.delay
import kotlin.random.Random

// ── Shared Data Model ────────────────────────────────────────────────────────
data class PacketLog(
    val id: String,
    val timestamp: String,
    val protocol: String, // "TCP", "UDP", "DNS", "HTTP", "HTTPS"
    val srcIp: String,
    val srcPort: Int,
    val destIp: String,
    val destPort: Int,
    val sizeBytes: Int,
    val threatScore: Int,
    val direction: String, // "Outbound", "Inbound"
    val orgName: String = "Unknown ISP",
    val country: String = "N/A",
    val city: String = "Unknown",
    val ipListType: String = "Clear", // "Clear", "Blacklisted"
    val abuseScore: Int = 0,
    val abuseReports: Int = 0,
    val rootCause: String = "Normal Traffic",
    val tlsVersion: String = "N/A",
    val certIssuer: String = "N/A",
    val certPinned: Boolean = false
)



// ── Colors mapped to Protocols ───────────────────────────────────────────────
val colorTCP = Color(0xFF58A6FF)
val colorUDP = Color(0xFFFFB300)
val colorDNS = Color(0xFFBC8CFF)
val colorHTTP = Color(0xFF00FF88)

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PacketInspectorScreen(navController: androidx.navigation.NavController, viewModel: NetGuardViewModel) {
    val isDemoMode by viewModel.isDemoMode.collectAsState()
    val context = LocalContext.current
    val rawPackets by viewModel.livePackets.collectAsState()
    val pps by viewModel.packetsPerSecond.collectAsState()
    val tcpPerWindow by viewModel.tcpPerWindow.collectAsState()
    val udpPerWindow by viewModel.udpPerWindow.collectAsState()
    val dnsPerWindow by viewModel.dnsPerWindow.collectAsState()
    val httpPerWindow by viewModel.httpPerWindow.collectAsState()
    val total by viewModel.totalPacketCount.collectAsState()
    
    val packets by remember(rawPackets) {
        derivedStateOf {
            rawPackets.map {
                PacketLog(
                    id = it.id,
                    timestamp = java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.getDefault()).format(java.util.Date(it.timestamp)),
                    protocol = it.protocol,
                    srcIp = it.srcIP,
                    srcPort = it.srcPort,
                    destIp = it.dstIP,
                    destPort = it.dstPort,
                    sizeBytes = it.length,
                    threatScore = it.threatScore,
                    direction = it.direction,
                    orgName = it.appName,
                    country = it.country
                )
            }.takeLast(50)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DemoBanner(
            isDemoMode = isDemoMode,
            onExitDemo = { viewModel.disableDemoMode() },
            onStartReal = { viewModel.startMonitoring(context) }
        )
        // App Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Packet Inspector",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Real-time protocol telemetry",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // Pulsing Live indicator
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("LIVE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.semanticDanger, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(6.dp))
                // Reuse the same logic or just draw a dot
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.semanticDanger))
            }
        }

        // Section A: Custom Canvas Chart
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF161B22)),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                LivePacketChart(
                    packets = rawPackets,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Legend below Chart
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            LegendItem("TCP", colorTCP)
            Spacer(modifier = Modifier.width(16.dp))
            LegendItem("UDP", colorUDP)
            Spacer(modifier = Modifier.width(16.dp))
            LegendItem("DNS", colorDNS)
            Spacer(modifier = Modifier.width(16.dp))
            LegendItem("HTTP/S", colorHTTP)
        }

        // Section B: Stat Cards
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MiniStatCard("Total Pkts", total.toString(), MaterialTheme.colorScheme.onBackground, Modifier.weight(1f))
            MiniStatCard("Encrypted", "N/A", MaterialTheme.semanticSafe, Modifier.weight(1f))
            MiniStatCard("Pkts / Sec", pps.toString(), colorDNS, Modifier.weight(1f))
            MiniStatCard("Suspicious", packets.count { it.threatScore > 40 }.toString(), MaterialTheme.semanticDanger, Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Section C: Packet Feed
        LazyColumn(
            modifier = Modifier.weight(0.6f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            reverseLayout = true // ✅ Newest at top
        ) {
            if (packets.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Filled.NetworkCheck,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=0.5f)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("No packets captured yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                items(
                    items = packets,
                    key = { it.id } // ✅ Fixed key stops full recomposition
                ) { packet ->
                    PacketRow(packet = packet) {
                        navController.navigate("packet_detail/${packet.id}")
                    }
                }
            }
        }
    }
}

@Composable
fun LegendItem(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun MiniStatCard(title: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    com.example.netprismm.ui.components.NetGuardCard(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, color = valueColor, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
fun PacketRow(packet: PacketLog, onClick: () -> Unit) {
    val protocolColor = when (packet.protocol) {
        "TCP" -> colorTCP
        "UDP" -> colorUDP
        "DNS" -> colorDNS
        else -> colorHTTP
    }

    val threatColor = when {
        packet.threatScore > 70 -> MaterialTheme.semanticDanger
        packet.threatScore > 40 -> MaterialTheme.semanticWarning
        else -> MaterialTheme.semanticSafe
    }

    com.example.netprismm.ui.components.NetGuardClickableCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Timestamp
            Text(
                text = packet.timestamp,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(90.dp)
            )
            
            Spacer(modifier = Modifier.width(8.dp))

            // Protocol Badge
            Box(
                modifier = Modifier
                    .background(protocolColor.copy(alpha = 0.2f), MaterialTheme.shapes.small)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(packet.protocol, style = MaterialTheme.typography.labelSmall, color = protocolColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.width(12.dp))

            // IP routing
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${packet.srcIp} → ${packet.destIp}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${packet.sizeBytes} bytes",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Threat Dot
            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(threatColor))
        }
    }
}
