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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.netprismm.service.EwmaTracker
import com.example.netprismm.service.ThreatEngine
import com.example.netprismm.ui.theme.semanticDanger
import com.example.netprismm.ui.theme.semanticInfo
import com.example.netprismm.ui.theme.semanticSafe
import com.example.netprismm.ui.theme.semanticWarning
import com.example.netprismm.ui.components.DemoBanner
import androidx.compose.ui.platform.LocalContext
import com.example.netprismm.viewmodel.NetGuardViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PacketDetailScreen(navController: NavController, packetId: String, viewModel: NetGuardViewModel) {
    val isDemoMode by viewModel.isDemoMode.collectAsState()
    val context = LocalContext.current
    val rawPacket = remember(packetId) {
        viewModel.getPacketById(packetId)
    }
    
    if (rawPacket == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("📦", fontSize = 48.sp)
                Spacer(Modifier.height(12.dp))
                Text("Packet Expired",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp)
                Spacer(Modifier.height(6.dp))
                Text("This packet is no longer in the buffer",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { navController.popBackStack() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary)) {
                    Text("← Go Back", color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }
    
    val packet = remember(rawPacket) {
        PacketLog(
            id = rawPacket.id,
            timestamp = java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.getDefault()).format(java.util.Date(rawPacket.timestamp)),
            protocol = rawPacket.protocol,
            srcIp = rawPacket.srcIP,
            srcPort = rawPacket.srcPort,
            destIp = rawPacket.dstIP,
            destPort = rawPacket.dstPort,
            sizeBytes = rawPacket.length,
            threatScore = rawPacket.threatScore,
            direction = rawPacket.direction,
            orgName = rawPacket.appName,
            country = rawPacket.country
        )
    }

    val ewmaReport = remember(rawPacket) {
        ThreatEngine.getByteAnomalyReportForPacket(rawPacket)
    }

    val threatColor = when {
        packet.threatScore > 70 -> MaterialTheme.semanticDanger
        packet.threatScore > 40 -> MaterialTheme.semanticWarning
        else -> MaterialTheme.semanticSafe
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Packet Anatomy", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)
        ) {
            item {
                DemoBanner(
                    isDemoMode = isDemoMode,
                    onExitDemo = { viewModel.disableDemoMode() },
                    onStartReal = { viewModel.startMonitoring(context) }
                )
            }
            
            // ── Section: What Is This Packet? ───────────────────────────
            item {
                SectionHeader("WHAT IS THIS PACKET?", MaterialTheme.semanticInfo)
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(packet.protocol, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(16.dp))
                            Badge(packet.direction)
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        PacketDetailRow("Source (You)", "${packet.srcIp}:${packet.srcPort}")
                        PacketDetailRow("Destination", "${packet.destIp}:${packet.destPort}")
                        PacketDetailRow("Size", "${packet.sizeBytes} bytes")
                        PacketDetailRow("Timestamp", packet.timestamp)
                    }
                }
            }

            // ── Section: Where Does It Come From? ────────────────────────
            item {
                SectionHeader("WHERE DOES IT GO?", MaterialTheme.colorScheme.onSurfaceVariant)
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(packet.destIp, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(packet.country, fontSize = 24.sp)
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        PacketDetailRow("Organization", packet.orgName)
                        PacketDetailRow("City", packet.city)
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        // Fake Map Placeholder
                        Box(modifier = Modifier.fillMaxWidth().height(120.dp).background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium), contentAlignment = Alignment.Center) {
                            Text("Map View (Mock)", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // ── Section: Is This IP Safe? ─────────────────────────────────
            item {
                SectionHeader("IS THIS IP SAFE?", threatColor)
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(60.dp)) {
                                androidx.compose.material3.CircularProgressIndicator(
                                    progress = { packet.abuseScore / 100f },
                                    modifier = Modifier.fillMaxSize(),
                                    color = threatColor,
                                    trackColor = MaterialTheme.colorScheme.background,
                                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
                                )
                                Text("${packet.abuseScore}/100", style = MaterialTheme.typography.labelMedium, color = threatColor)
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text("AbuseIPDB Score", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                                Text("${packet.abuseReports} total reports", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        PacketDetailRow("List Status", packet.ipListType, if (packet.ipListType == "Blacklisted") MaterialTheme.semanticDanger else MaterialTheme.semanticSafe)
                        PacketDetailRow("Root Cause", packet.rootCause)
                    }
                }
            }

            // ── Section: Behavioral Baseline (EWMA) ───────────────────────
            item {
                SectionHeader("BEHAVIORAL BASELINE", MaterialTheme.colorScheme.onSurfaceVariant)
                if (ewmaReport == null) {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Not enough history to build a behavioral baseline yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    EwmaBaselineCard(report = ewmaReport)
                }
            }

            // ── Section: Certificate & Encryption ──────────────────────────
            item {
                SectionHeader("CERTIFICATE & ENCRYPTION", MaterialTheme.colorScheme.onSurfaceVariant)
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        PacketDetailRow("TLS Version", packet.tlsVersion)
                        PacketDetailRow("Issuer", packet.certIssuer)
                        PacketDetailRow("Pinned", if (packet.certPinned) "Yes 🛡" else "No ❌")
                    }
                }
            }

            // ── Section: Action Assessment ─────────────────────────────────
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                    colors = CardDefaults.cardColors(containerColor = threatColor.copy(alpha = 0.1f)),
                    border = androidx.compose.foundation.BorderStroke(2.dp, threatColor)
                ) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (packet.threatScore > 40) Icons.Filled.Block else Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = threatColor,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = when {
                                    packet.threatScore > 70 -> "HIGH RISK"
                                    packet.threatScore > 40 -> "SUSPICIOUS"
                                    else -> "LOOKS SAFE"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = threatColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = when {
                                packet.threatScore > 70 -> "This IP has been reported for malicious activity. We strongly recommend blocking this connection."
                                packet.threatScore > 40 -> "Unknown or new server. Monitor this connection for excessive background data."
                                else -> "Verified cloud infrastructure with no recent abuse reports."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                // Buttons
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Button(
                        onClick = { navController.navigateUp() },
                        modifier = Modifier.weight(1f).height(56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.semanticDanger)
                    ) {
                        Text("BLOCK CONNECTION")
                    }
                    OutlinedButton(
                        onClick = { navController.navigateUp() },
                        modifier = Modifier.weight(1f).height(56.dp)
                    ) {
                        Text("WHITELIST IP")
                    }
                }
            }
        }
    }
}

@Composable
fun SectionHeader(title: String, color: Color) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 12.dp)
    )
}

@Composable
private fun EwmaBaselineCard(report: EwmaTracker.AnomalyReport) {
    val baselineKb = report.baseline / 1024.0
    val currentKb = report.currentValue / 1024.0
    val stdDevKb = report.stdDev / 1024.0
    val z = report.zScore

    val (zColor, zLabel) = when {
        z < 1.0 -> Pair(MaterialTheme.semanticSafe, "Normal")
        z < 2.0 -> Pair(MaterialTheme.semanticInfo, "Slightly elevated")
        z < 3.0 -> Pair(MaterialTheme.semanticWarning, "Suspicious")
        else    -> Pair(MaterialTheme.semanticDanger, "Anomaly detected")
    }

    // Position of current value relative to baseline ± 3σ
    val maxBand = (baselineKb + 3 * stdDevKb).coerceAtLeast(baselineKb + 1e-3)
    val ratio = (currentKb / maxBand).toFloat().coerceIn(0f, 1f)

    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Behavioral Baseline", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(zColor.copy(alpha = 0.15f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${"%.1f".format(z)} σ • $zLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = zColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            PacketDetailRow("EWMA Baseline", "${"%.1f".format(baselineKb)} KB/s")
            PacketDetailRow("Current Rate", "${"%.1f".format(currentKb)} KB/s", zColor)
            PacketDetailRow("Std Deviation", "±${"%.1f".format(stdDevKb)} KB/s")

            Spacer(modifier = Modifier.height(12.dp))

            // Visual band: [baseline ± 3σ] with current value marker
            Column {
                Text(
                    "Baseline \u00b1 3\u03c3 band",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.CenterStart
                ) {
                    // Current value marker
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(ratio)
                            .height(18.dp)
                            .background(zColor.copy(alpha = 0.4f))
                    )
                }
            }
        }
    }
}

// Inherits from PacketInspector for layout consistency
// private fun DetailRow ... is rewritten here for local scope independence
@Composable
private fun PacketDetailRow(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onBackground) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = valueColor, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    }
}
