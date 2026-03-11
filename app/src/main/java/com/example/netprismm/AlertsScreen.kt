package com.example.netprismm

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.netprismm.ui.theme.semanticDanger
import com.example.netprismm.ui.theme.semanticInfo
import com.example.netprismm.ui.theme.semanticSafe
import com.example.netprismm.ui.theme.semanticWarning
import com.example.netprismm.viewmodel.NetGuardViewModel
import com.example.netprismm.ui.components.DemoBanner
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

enum class AlertSeverity { HIGH, MEDIUM, LOW }

data class MockAlert(
    val id: String,
    val title: String,
    val description: String,
    val severity: AlertSeverity,
    val timestampMs: Long
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsScreen(viewModel: NetGuardViewModel) {
    val isDemoMode by viewModel.isDemoMode.collectAsState()
    val context = LocalContext.current
    val rawAlerts by viewModel.activeAlerts.collectAsState()

    val alerts = remember(rawAlerts) {
        rawAlerts.map {
            MockAlert(
                id = it.id,
                title = it.reasons.firstOrNull() ?: it.protocol,
                description = "${it.appName} to ${it.dstIP}:${it.port}",
                severity = when(it.level.name) {
                   "CRITICAL", "HIGH" -> AlertSeverity.HIGH
                   "MEDIUM" -> AlertSeverity.MEDIUM
                   else -> AlertSeverity.LOW
                },
                timestampMs = it.timestamp
            )
        }
    }
    
    val foreignServers = remember(rawAlerts) { rawAlerts.count { it.country != "🇺🇸 United States" && it.country != "United States" }.toString() }
    val unencryptedCount = remember(rawAlerts) { rawAlerts.count { it.score > 20 }.toString() } // Mocking logic: higher score = more issues
    val threatsBlocked = remember(rawAlerts) { (rawAlerts.count { it.score >= 70 } * 2).toString() }
    var isRefreshing by remember { mutableStateOf(false) }
    
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            delay(1000)
            isRefreshing = false
        }
    }

    if (alerts.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🛡", fontSize = 48.sp)
                Spacer(Modifier.height(12.dp))
                Text("No Alerts",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (isDemoMode) "Demo alerts loading..."
                    else "Start monitoring to detect threats",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = 16.dp),
    ) {
        DemoBanner(
            isDemoMode = isDemoMode,
            onExitDemo = { viewModel.disableDemoMode() },
            onStartReal = { viewModel.startMonitoring(context) }
        )
        // App Header
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Security Alerts",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Real-time threat log and privacy summary",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        PrivacyReportSummary(foreignServers, unencryptedCount, threatsBlocked)

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "RECENT ACTIVITY",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Alerts List Timeline
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { isRefreshing = true },
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 80.dp)
            ) {
                
                itemsIndexed(alerts, key = { _, alert -> alert.id }) { index, alert ->
                    TimelineAlertRow(
                        alert = alert,
                        isLast = index == alerts.lastIndex
                    )
                }
            }
        }
    }
}

@Composable
private fun PrivacyReportSummary(foreign: String, unencrypted: String, blocked: String) {
    com.example.netprismm.ui.components.NetGuardCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.semanticSafe, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "PRIVACY REPORT",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    onClick = { /* Mock Export */ },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.semanticInfo),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.height(32.dp)
                ) {
                    Icon(Icons.Filled.FileDownload, contentDescription = "Export", modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("EXPORT", style = MaterialTheme.typography.labelSmall)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            SummaryBulletPoint(foreign, MaterialTheme.semanticDanger, "Apps sending data to foreign servers")
            Spacer(modifier = Modifier.height(12.dp))
            SummaryBulletPoint(unencrypted, MaterialTheme.semanticWarning, "Potential privacy violations detected")
            Spacer(modifier = Modifier.height(12.dp))
            SummaryBulletPoint(blocked, MaterialTheme.semanticSafe, "High-risk connections currently blocked")
        }
    }
}

@Composable
private fun SummaryBulletPoint(count: String, color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.2f))
                .border(1.dp, color, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = count,
                color = color,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun TimelineAlertRow(alert: MockAlert, isLast: Boolean) {
    val color = when (alert.severity) {
        AlertSeverity.HIGH -> MaterialTheme.semanticDanger
        AlertSeverity.MEDIUM -> MaterialTheme.semanticWarning
        AlertSeverity.LOW -> MaterialTheme.semanticSafe
    }

    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        // Timeline stem + dot
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(24.dp)) {
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
            )
            if (!isLast) {
                val outlineColor = MaterialTheme.colorScheme.outline
                Canvas(modifier = Modifier.fillMaxHeight().width(2.dp).padding(vertical = 4.dp)) {
                    drawLine(
                        color = outlineColor,
                        start = Offset(size.width / 2, 0f),
                        end = Offset(size.width / 2, size.height),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Alert Card
        com.example.netprismm.ui.components.NetGuardCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = if (isLast) 16.dp else 24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "[${alert.severity.name}]",
                        style = MaterialTheme.typography.labelSmall,
                        color = color,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(alert.timestampMs)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = alert.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = alert.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp
                )
            }
        }
    }
}
