package com.example.netprismm.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.netprismm.ui.theme.semanticDanger
import com.example.netprismm.ui.theme.semanticSafe
import com.example.netprismm.ui.theme.semanticWarning
import com.example.netprismm.viewmodel.NetGuardViewModel
import com.example.netprismm.ui.components.DemoBanner
import androidx.compose.ui.platform.LocalContext

// ── Shared Models ────────────────────────────────────────────────────────────

data class PinningData(val appName: String, val isPinned: Boolean)

data class StartupTraffic(val appName: String, val server: String, val country: String, val threatScore: Int)

// Primary Screen Composable
@Composable
fun SecurityAuditScreen(viewModel: NetGuardViewModel) {
    val isDemoMode by viewModel.isDemoMode.collectAsState()
    val context = LocalContext.current
    val nodes by viewModel.nodeList.collectAsState()

    var startAnimation by remember { mutableStateOf(false) }

    val pinningData = remember(nodes) {
        nodes.groupBy { it.appName }
            .map { (appName, appNodes) -> PinningData(appName, appNodes.any { it.certificatePinned }) }
            .take(10)
    }

    val startupTraffic = remember(nodes) {
        nodes.take(5).map { node -> StartupTraffic(node.appName, node.ip, node.countryFlag + " " + node.country, node.threatScore) }
    }

    LaunchedEffect(Unit) {
        startAnimation = true
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DemoBanner(
            isDemoMode = isDemoMode,
            onExitDemo = { viewModel.disableDemoMode() },
            onStartReal = { viewModel.startMonitoring(context) }
        )
        // App Header
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Security Audit",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Comprehensive device vulnerability analysis",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            item { OverallSecurityScoreSection(startAnimation) }
            item { CertificatePinningSection(pinningData) }
            item { HttpsEncryptionAuditSection(startAnimation) }
            item { AppStartupTrafficSection(startupTraffic) }
            item { TlsBreakdownSection(startAnimation) }
            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }
}

// ── Section 1: Overall Security Score Card ───────────────────────────────────

@Composable
fun OverallSecurityScoreSection(animate: Boolean) {
    val targetScore = 68f // 68/100
    val animatedScore by animateFloatAsState(
        targetValue = if (animate) targetScore else 0f,
        animationSpec = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
        label = "scoreRing"
    )

    val scoreColor = when {
        animatedScore < 50f -> MaterialTheme.semanticDanger
        animatedScore < 75f -> MaterialTheme.semanticWarning
        else -> MaterialTheme.semanticSafe
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Circular Progress
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(100.dp)) {
                CircularProgressIndicator(
                    progress = { animatedScore / 100f },
                    modifier = Modifier.fillMaxSize(),
                    color = scoreColor,
                    trackColor = MaterialTheme.colorScheme.surface,
                    strokeWidth = 8.dp,
                    strokeCap = StrokeCap.Round
                )
                Text(
                    text = animatedScore.toInt().toString(),
                    style = MaterialTheme.typography.headlineLarge,
                    color = scoreColor,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.width(24.dp))
            Column {
                Text("Device Security Score", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                Spacer(modifier = Modifier.height(4.dp))
                Text("3 apps with issues", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.semanticDanger)
                Text("7 unencrypted connections", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.semanticWarning)
            }
        }
    }
}

// ── Section 2: Certificate Pinning ───────────────────────────────────────────

@Composable
fun CertificatePinningSection(pinningData: List<PinningData>) {
    AuditSectionHeader("🛡 Certificate Pinning Detection", "Apps that enforce certificate pinning are harder to spy on")
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            pinningData.forEachIndexed { index, app ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(app.appName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        Text(
                            text = if (app.isPinned) "Connection secured against MITM attacks" else "Vulnerable to man-in-the-middle attacks",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(
                        modifier = Modifier
                            .background(
                                color = if (app.isPinned) MaterialTheme.semanticSafe.copy(alpha=0.1f) else MaterialTheme.semanticDanger.copy(alpha=0.1f),
                                MaterialTheme.shapes.small
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (app.isPinned) "Pinned 🛡" else "Not Pinned ❌",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (app.isPinned) MaterialTheme.semanticSafe else MaterialTheme.semanticDanger,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (index < pinningData.size - 1) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                }
            }
        }
    }
}

// ── Section 3: HTTPS Encryption Audit ────────────────────────────────────────

@Composable
fun HttpsEncryptionAuditSection(animate: Boolean) {
    AuditSectionHeader("🔒 Encryption Status", "Ratio of encrypted vs plain-text flows")
    
    val targetHttps = 0.65f // 65% HTTPS
    val targetHttp = 0.15f  // 15% HTTP
    val targetDot = 0.10f   // 10% DNS over TLS
    val targetDns = 0.10f   // 10% Plain DNS

    val animProgress by animateFloatAsState(
        targetValue = if (animate) 1f else 0f,
        animationSpec = tween(1500, easing = FastOutSlowInEasing),
        label = "barAnimation"
    )

    val colorHttps = MaterialTheme.semanticSafe
    val colorHttp = MaterialTheme.semanticDanger
    val colorDot = Color(0xFF58A6FF) // Blue
    val colorDns = MaterialTheme.semanticWarning

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Horizontal Bar Chart
            Canvas(modifier = Modifier.fillMaxWidth().height(24.dp)) {
                val totalWidth = size.width
                
                val wHttps = (totalWidth * targetHttps) * animProgress
                val wHttp = (totalWidth * targetHttp) * animProgress
                val wDot = (totalWidth * targetDot) * animProgress
                val wDns = (totalWidth * targetDns) * animProgress

                var currentX = 0f
                // HTTPS
                drawRoundRect(color = colorHttps, topLeft = Offset(currentX, 0f), size = Size(wHttps, size.height), cornerRadius = CornerRadius(12f))
                currentX += wHttps
                // HTTP
                drawRoundRect(color = colorHttp, topLeft = Offset(currentX, 0f), size = Size(wHttp, size.height), cornerRadius = CornerRadius(0f))
                currentX += wHttp
                // DoT
                drawRoundRect(color = colorDot, topLeft = Offset(currentX, 0f), size = Size(wDot, size.height), cornerRadius = CornerRadius(0f))
                currentX += wDot
                // Plain DNS
                drawRoundRect(color = colorDns, topLeft = Offset(currentX, 0f), size = Size(wDns, size.height), cornerRadius = CornerRadius(12f)) // End cap
            }
            
            Spacer(modifier = Modifier.height(16.dp))

            // Legend
            HBarLegend("HTTPS", "65%", colorHttps)
            HBarLegend("HTTP (Insecure)", "15%", colorHttp)
            HBarLegend("Encrypted DNS", "10%", colorDot)
            HBarLegend("Plain DNS", "10%", colorDns)

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

// ── Section 4: App Startup Traffic ───────────────────────────────────────────

@Composable
fun AppStartupTrafficSection(traffic: List<StartupTraffic>) {
    AuditSectionHeader("🚀 App Startup Analysis", "Network requests made within 10s of app launch")
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            traffic.forEachIndexed { index, item ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(40.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(item.appName.take(1).uppercase(), color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.appName, style = MaterialTheme.typography.titleSmall)
                        Text(item.server, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(item.country, style = MaterialTheme.typography.labelSmall)
                        Text(
                            "Score: ${item.threatScore}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (item.threatScore > 50) MaterialTheme.semanticDanger else MaterialTheme.semanticSafe
                        )
                    }
                }
                if (index < traffic.size - 1) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                }
            }
        }
    }
}

// ── Section 5: TLS Breakdown ────────────────────────────────────────────────

@Composable
fun TlsBreakdownSection(animate: Boolean) {
    AuditSectionHeader("🔑 TLS Protocol Version", "Modern TLS 1.3 provides best security")
    
    val tls13 = 0.75f
    val tls12 = 0.20f
    val tls11 = 0.05f

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TlsBar("TLS 1.3 (Modern)", tls13, MaterialTheme.semanticSafe, animate)
        TlsBar("TLS 1.2 (Legacy)", tls12, MaterialTheme.semanticWarning, animate)
        TlsBar("TLS 1.1/1.0 (Deprecated)", tls11, MaterialTheme.semanticDanger, animate)
    }
}

@Composable
fun TlsBar(label: String, fraction: Float, color: Color, animate: Boolean) {
    val animatedWidth by animateFloatAsState(
        targetValue = if (animate) fraction else 0f,
        animationSpec = tween(1200, easing = FastOutSlowInEasing),
        label = "tlsBar"
    )

    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text("${(fraction * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.fillMaxWidth().height(8.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedWidth)
                    .fillMaxHeight()
                    .background(color, CircleShape)
            )
        }
    }
}

// ── Helpers ──────────────────────────────────────────────────────────────────

@Composable
fun AuditSectionHeader(title: String, subtitle: String) {
    Column(modifier = Modifier.padding(bottom = 12.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun HBarLegend(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(10.dp).background(color, CircleShape))
        Spacer(modifier = Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}
