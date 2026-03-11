package com.example.netprismm.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.netprismm.service.AppLegitimacyChecker
import com.example.netprismm.service.UnknownAppAnalyzer
import com.example.netprismm.viewmodel.NetGuardViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnknownAppReportScreen(
    packageName: String,
    navController: NavController,
    viewModel: NetGuardViewModel
) {
    val context = LocalContext.current
    val packets by viewModel.livePackets.collectAsState()

    val profile = remember(packageName) {
        AppLegitimacyChecker.profileApp(context, packageName)
    }

    val report = remember(packets.size) {
        UnknownAppAnalyzer.analyzeUnknownApp(
            packageName, packets, profile)
    }

    val scoreColor = when {
        report.threatScore >= 70 -> Color(0xFFFF4444)
        report.threatScore >= 40 -> Color(0xFFFFB300)
        else                     -> Color(0xFF00FF88)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("App Analysis: ${report.appName}",
                        color = Color(0xFFE6EDF3),
                        fontSize = 15.sp)
                },
                navigationIcon = {
                    IconButton(onClick = {
                        navController.popBackStack()
                    }) {
                        Icon(Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFF00FF88))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF161B22))
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0D1117))
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            // ── OVERALL VERDICT ────────────────────────────────
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = scoreColor.copy(alpha = 0.1f)),
                    border = BorderStroke(1.dp, scoreColor),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Overall Verdict",
                                color = Color(0xFF8B949E),
                                fontSize = 11.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(report.overallVerdict,
                                color = scoreColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp)
                        }
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .background(
                                    scoreColor.copy(alpha = 0.15f),
                                    CircleShape)
                                .border(2.dp, scoreColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${report.threatScore}",
                                color = scoreColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp)
                        }
                    }
                }
            }

            // ── INSTALL SOURCE ─────────────────────────────────
            item {
                SectionCard(title = "📦 App Origin") {
                    InfoRow("Install Source", profile.installSource)
                    InfoRow("Package Name", profile.packageName)
                    InfoRow("Installed",
                        formatAge(profile.firstInstallTime))
                    InfoRow("Play Store Verified",
                        if (profile.isPlayStoreApp) "✅ Yes" else "❌ No")
                }
            }

            // ── NETWORK BEHAVIOR ───────────────────────────────
            item {
                SectionCard(title = "🌐 Network Behavior") {
                    InfoRow("Unique IPs Contacted",
                        "${report.totalIpCount}")
                    InfoRow("Suspicious IPs",
                        "${report.suspiciousIpCount}",
                        if (report.suspiciousIpCount > 0)
                            Color(0xFFFF4444) else Color(0xFF00FF88))
                    InfoRow("Countries Reached",
                        "${report.uniqueCountries.size}")
                    InfoRow("Unencrypted Requests",
                        "${report.unencryptedCount}",
                        if (report.unencryptedCount > 0)
                            Color(0xFFFFB300) else Color(0xFF00FF88))
                    InfoRow("Upload/Download Ratio",
                        String.format("%.1fx", report.uploadDownloadRatio),
                        if (report.uploadDownloadRatio > 2.0)
                            Color(0xFFFF4444) else Color(0xFF00FF88))
                    InfoRow("Pre-interaction Contact",
                        if (report.contactedBeforeUserInteraction)
                            "⚠ YES" else "✅ No",
                        if (report.contactedBeforeUserInteraction)
                            Color(0xFFFFB300) else Color(0xFF00FF88))
                }
            }

            // ── PERMISSIONS ────────────────────────────────────
            item {
                SectionCard(title = "🔑 Dangerous Permissions") {
                    if (profile.dangerousPermissions.isEmpty()) {
                        Text("✅ No dangerous permissions requested",
                            color = Color(0xFF00FF88), fontSize = 13.sp)
                    } else {
                        profile.dangerousPermissions
                            .take(8).forEach { perm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                verticalAlignment =
                                    Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(
                                            Color(0xFFFFB300),
                                            CircleShape)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    perm.substringAfter("→ ").trim(),
                                    color = Color(0xFFE6EDF3),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            // ── BEHAVIOR FLAGS ─────────────────────────────────
            if (report.behaviorFlags.isNotEmpty()) {
                item {
                    Text("🚩 Detected Behavior Flags",
                        color = Color(0xFFE6EDF3),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp)
                }
                items(
                    items = report.behaviorFlags,
                    key = { it.type }
                ) { flag ->
                    val flagColor = when (flag.severity) {
                        "CRITICAL" -> Color(0xFFFF4444)
                        "HIGH"     -> Color(0xFFFF8C00)
                        "MEDIUM"   -> Color(0xFFFFB300)
                        else       -> Color(0xFF58A6FF)
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = flagColor.copy(alpha = 0.08f)),
                        border = BorderStroke(1.dp,
                            flagColor.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                horizontalArrangement =
                                    Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(flag.type.replace("_", " "),
                                    color = flagColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp)
                                Box(
                                    modifier = Modifier
                                        .background(
                                            flagColor.copy(alpha = 0.2f),
                                            RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp,
                                            vertical = 2.dp)
                                ) {
                                    Text(flag.severity,
                                        color = flagColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(flag.description,
                                color = Color(0xFFE6EDF3),
                                fontSize = 12.sp)
                            Spacer(Modifier.height(2.dp))
                            Text(flag.evidence,
                                color = Color(0xFF8B949E),
                                fontSize = 11.sp)
                        }
                    }
                }
            }

            // ── ACTION BUTTONS ─────────────────────────────────
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { /* Block all IPs for this app */ },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, Color(0xFFFF4444)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("BLOCK APP",
                            color = Color(0xFFFF4444),
                            fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { /* Whitelist app */ },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, Color(0xFF00FF88)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("WHITELIST",
                            color = Color(0xFF00FF88),
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ── HELPER COMPOSABLES ─────────────────────────────────────────
@Composable
fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF161B22)),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFF30363D))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, color = Color(0xFFE6EDF3),
                fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
fun InfoRow(
    label: String,
    value: String,
    valueColor: Color = Color(0xFFE6EDF3)
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color(0xFF8B949E), fontSize = 12.sp)
        Text(value, color = valueColor,
            fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

fun formatAge(installTime: Long): String {
    val diff = System.currentTimeMillis() - installTime
    val days = diff / (1000 * 60 * 60 * 24)
    return when {
        days < 1    -> "Today"
        days < 7    -> "$days days ago"
        days < 30   -> "${days / 7} weeks ago"
        days < 365  -> "${days / 30} months ago"
        else        -> "${days / 365} years ago"
    }
}
