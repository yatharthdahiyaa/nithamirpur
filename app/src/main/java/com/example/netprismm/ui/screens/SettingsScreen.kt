package com.example.netprismm.ui.screens

import android.app.Activity
import android.app.AppOpsManager
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Environment
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.netprismm.AppIconImage
import com.example.netprismm.ui.components.DemoBanner
import com.example.netprismm.viewmodel.NetGuardViewModel
import com.example.netprismm.viewmodel.SettingsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// ─────────────────────────────────────────────────────────────────────────────
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(navController: NavController, viewModel: NetGuardViewModel) {
    val vm: SettingsViewModel = viewModel()
    val isDemoMode by viewModel.isDemoMode.collectAsState()
    val isMonitoring by viewModel.isMonitoring.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // VPN permission launcher
    val vpnLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.startMonitoring(context)
        }
    }

    val monitorAll by vm.monitorAll.collectAsState()
    val alertThreshold by vm.alertThreshold.collectAsState()
    val packetBuffer by vm.packetBuffer.collectAsState()
    val updateInterval by vm.updateInterval.collectAsState()
    val isLowPower by vm.isLowPowerMode.collectAsState()
    val installedApps by vm.installedApps.collectAsState()
    val monitoredApps by vm.monitoredApps.collectAsState()

    var appSearchQuery by remember { mutableStateOf("") }
    val filteredApps = remember(installedApps, appSearchQuery) {
        if (appSearchQuery.isBlank()) installedApps
        else installedApps.filter { it.appName.contains(appSearchQuery, ignoreCase = true) }
    }

    // Permission checks
    val hasVpnPerm = remember { VpnService.prepare(context) == null }
    val hasUsagePerm = remember {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val mode = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(), context.packageName
        )
        mode == AppOpsManager.MODE_ALLOWED
    }
    val hasNotifPerm = remember {
        val nm = context.getSystemService(android.app.NotificationManager::class.java)
        nm.areNotificationsEnabled()
    }
    val hasBatteryExempt = remember {
        val pm = context.getSystemService(PowerManager::class.java)
        pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                DemoBanner(
                    isDemoMode = isDemoMode,
                    onExitDemo = { viewModel.disableDemoMode() },
                    onStartReal = { viewModel.startMonitoring(context) }
                )
            }

            // ══════════════════════════════════════════════════════════════
            // SECTION 1 — Monitor Mode
            // ══════════════════════════════════════════════════════════════
            item {
                SettingsSection(title = "Monitor Mode", icon = Icons.Filled.Radar) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "Choose how NetGuard collects data",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        // ✅ Three-button row: LIVE | DEMO | STOP
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // LIVE button
                            Button(
                                onClick = {
                                    if (isDemoMode) viewModel.disableDemoMode()
                                    val vpnIntent = VpnService.prepare(context)
                                    if (vpnIntent != null) vpnLauncher.launch(vpnIntent)
                                    else viewModel.startMonitoring(context)
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isMonitoring && !isDemoMode)
                                        Color(0xFF00FF88) else Color(0xFF21262D)
                                ),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, Color(0xFF00FF88))
                            ) {
                                Text(
                                    if (isMonitoring && !isDemoMode) "● LIVE" else "START LIVE",
                                    color = if (isMonitoring && !isDemoMode)
                                        Color(0xFF0D1117) else Color(0xFF00FF88),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }

                            // DEMO button
                            Button(
                                onClick = {
                                    if (isDemoMode) viewModel.disableDemoMode()
                                    else viewModel.enableDemoMode()
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDemoMode)
                                        Color(0xFFFFB300) else Color(0xFF21262D)
                                ),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, Color(0xFFFFB300))
                            ) {
                                Text(
                                    if (isDemoMode) "● DEMO" else "DEMO MODE",
                                    color = if (isDemoMode)
                                        Color(0xFF0D1117) else Color(0xFFFFB300),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }

                            // STOP button
                            if (isMonitoring || isDemoMode) {
                                Button(
                                    onClick = {
                                        viewModel.disableDemoMode()
                                        viewModel.stopMonitoring()
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFFF4444).copy(alpha = 0.15f)
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, Color(0xFFFF4444))
                                ) {
                                    Text("STOP", color = Color(0xFFFF4444),
                                        fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        if (isDemoMode) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFFFB300).copy(alpha = 0.12f))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFFB300))
                                )
                                Text(
                                    "DEMO MODE ACTIVE — Showing simulated threat data",
                                    color = Color(0xFFFFB300),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // ══════════════════════════════════════════════════════════════
            // SECTION 2 — Per-App Monitoring
            // ══════════════════════════════════════════════════════════════
            item {
                SettingsSection(title = "Select Apps to Monitor", icon = Icons.Filled.Apps) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Leave empty to monitor all apps. Enable specific apps to focus NetGuard's VPN tunnel.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Monitor All master toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    "Monitor All Apps",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val count = if (monitorAll) installedApps.size
                                            else monitoredApps.size
                                val label = if (monitorAll) "All apps (${installedApps.size})"
                                            else "$count apps selected"
                                Text(label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = monitorAll,
                                onCheckedChange = { vm.setMonitorAll(it) }
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                        // Search bar
                        OutlinedTextField(
                            value = appSearchQuery,
                            onValueChange = { appSearchQuery = it },
                            placeholder = { Text("Search apps…") },
                            leadingIcon = { Icon(Icons.Filled.Search, null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                            )
                        )
                    }
                }
            }

            // App list rows (outside the Card to avoid nested scroll)
            items(filteredApps.take(30), key = { it.packageName }) { app ->
                AppMonitorRow(
                    app = app,
                    masterEnabled = !monitorAll,
                    onToggle = { vm.toggleAppMonitored(app.packageName, it) }
                )
            }

            if (filteredApps.size > 30) {
                item {
                    Text(
                        "+${filteredApps.size - 30} more — refine search to see them",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
                    )
                }
            }

            // ══════════════════════════════════════════════════════════════
            // SECTION 3 — Alert Thresholds
            // ══════════════════════════════════════════════════════════════
            item {
                SettingsSection(title = "Alert Sensitivity", icon = Icons.Filled.NotificationsActive) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AlertThresholdOption(
                            label = "HIGH",
                            description = "Alert on score > 40 (catches everything)",
                            selected = alertThreshold == 40,
                            color = Color(0xFF00FF88)
                        ) { vm.setAlertThreshold(40) }
                        AlertThresholdOption(
                            label = "MEDIUM",
                            description = "Alert on score > 60 (recommended)",
                            selected = alertThreshold == 60,
                            color = Color(0xFFFFB300)
                        ) { vm.setAlertThreshold(60) }
                        AlertThresholdOption(
                            label = "LOW",
                            description = "Alert on score > 80 (critical only)",
                            selected = alertThreshold == 80,
                            color = Color(0xFFFF4444)
                        ) { vm.setAlertThreshold(80) }
                    }
                }
            }

            // ══════════════════════════════════════════════════════════════
            // SECTION 4 — Permissions
            // ══════════════════════════════════════════════════════════════
            item {
                SettingsSection(title = "Required Permissions", icon = Icons.Filled.Security) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PermissionRow(
                            label = "VPN Permission",
                            granted = hasVpnPerm,
                            onGrant = {
                                val intent = VpnService.prepare(context)
                                if (intent != null) context.startActivity(intent)
                            }
                        )
                        PermissionRow(
                            label = "Usage Stats Access",
                            granted = hasUsagePerm,
                            onGrant = {
                                context.startActivity(
                                    Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    }
                                )
                            }
                        )
                        PermissionRow(
                            label = "Notifications",
                            granted = hasNotifPerm,
                            onGrant = {
                                context.startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    }
                                )
                            }
                        )
                        PermissionRow(
                            label = "Battery Optimization Exempt",
                            granted = hasBatteryExempt,
                            onGrant = {
                                context.startActivity(
                                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    }
                                )
                            }
                        )
                    }
                }
            }

            // ══════════════════════════════════════════════════════════════
            // SECTION 5 — Data & Privacy
            // ══════════════════════════════════════════════════════════════
            item {
                SettingsSection(title = "Data & Privacy", icon = Icons.Filled.PrivacyTip) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                viewModel.livePackets.value = emptyList()
                                viewModel.activeAlerts.value = emptyList()
                                viewModel.nodeList.value = emptyList()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            border = ButtonDefaults.outlinedButtonBorder.copy(
                                brush = androidx.compose.ui.graphics.SolidColor(Color(0xFFFF4444))
                            )
                        ) {
                            Icon(Icons.Filled.DeleteSweep, null, tint = Color(0xFFFF4444))
                            Spacer(Modifier.width(8.dp))
                            Text("Clear All Data", color = Color(0xFFFF4444))
                        }

                        Button(
                            onClick = {
                                scope.launch {
                                    exportPrivacyReport(context, viewModel)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            )
                        ) {
                            Icon(Icons.Filled.Share, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Export Privacy Report")
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text("About NetGuard", fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text("Version 1.0.0 — NetGuard AI Security Monitor",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Based on PARROT framework — arXiv:2509.09537",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            // ══════════════════════════════════════════════════════════════
            // SECTION 6 — Performance
            // ══════════════════════════════════════════════════════════════
            item {
                SettingsSection(title = "Performance Settings", icon = Icons.Filled.Speed) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

                        // Low Power Mode master toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Low Power Mode", fontWeight = FontWeight.SemiBold)
                                Text("2s interval · 50 packet buffer",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = isLowPower,
                                onCheckedChange = { vm.setLowPowerMode(it) }
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                        // Packet Buffer slider
                        val bufferOptions = listOf(50, 100, 200, 500)
                        SliderSetting(
                            label = "Packet Buffer",
                            value = bufferOptions.indexOf(packetBuffer).coerceAtLeast(0).toFloat(),
                            steps = bufferOptions.size - 2,
                            valueRange = 0f..(bufferOptions.size - 1).toFloat(),
                            displayValue = "$packetBuffer packets",
                            enabled = !isLowPower,
                            onValueChange = {
                                vm.setPacketBuffer(bufferOptions[it.toInt().coerceIn(0, bufferOptions.lastIndex)])
                            }
                        )

                        // Update Interval slider
                        val intervalOptions = listOf(250, 500, 1000, 2000)
                        SliderSetting(
                            label = "UI Update Interval",
                            value = intervalOptions.indexOf(updateInterval).coerceAtLeast(0).toFloat(),
                            steps = intervalOptions.size - 2,
                            valueRange = 0f..(intervalOptions.size - 1).toFloat(),
                            displayValue = "${updateInterval}ms",
                            enabled = !isLowPower,
                            onValueChange = {
                                vm.setUpdateInterval(intervalOptions[it.toInt().coerceIn(0, intervalOptions.lastIndex)])
                            }
                        )
                    }
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

// ─── Reusable components ───────────────────────────────────────────────────────

@Composable
private fun SettingsSection(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(title, style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary)
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp)
        ) {
            Box(modifier = Modifier.padding(16.dp)) { content() }
        }
    }
}

@Composable
private fun ModeButton(
    label: String,
    subtitle: String,
    selected: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (selected) color.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    val border = if (selected) color else MaterialTheme.colorScheme.outline

    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = bg),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = androidx.compose.ui.graphics.SolidColor(border)
        ),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(label,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = if (selected) color else MaterialTheme.colorScheme.onSurface)
            Text(subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }
    }
}

@Composable
private fun AppMonitorRow(
    app: com.example.netprismm.viewmodel.AppMonitorPreference,
    masterEnabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AppIconImage(
            packageName = app.packageName,
            appName = app.appName,
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp))
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(app.appName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Text(app.packageName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
        Switch(
            checked = if (!masterEnabled) true else app.isMonitored,
            onCheckedChange = { if (masterEnabled) onToggle(it) },
            enabled = masterEnabled
        )
    }
}

@Composable
private fun AlertThresholdOption(
    label: String,
    description: String,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .background(if (selected) color.copy(alpha = 0.1f) else Color.Transparent)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = color)
        )
        Column {
            Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) color else MaterialTheme.colorScheme.onSurface)
            Text(description,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            if (granted) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
            null,
            tint = if (granted) Color(0xFF00FF88) else Color(0xFFFF4444),
            modifier = Modifier.size(20.dp)
        )
        Text(label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall)
        if (!granted) {
            TextButton(onClick = onGrant) {
                Text("Grant", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun SliderSetting(
    label: String,
    value: Float,
    steps: Int,
    valueRange: ClosedFloatingPointRange<Float>,
    displayValue: String,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            Text(displayValue,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            enabled = enabled
        )
    }
}

// ─── Export privacy report ────────────────────────────────────────────────────

private suspend fun exportPrivacyReport(context: android.content.Context, vm: NetGuardViewModel) {
    withContext(Dispatchers.IO) {
        try {
            val alerts = vm.activeAlerts.value
            val packets = vm.livePackets.value

            val sb = StringBuilder()
            sb.appendLine("═══════════════════════════════════════")
            sb.appendLine("  NetGuard Privacy Report")
            sb.appendLine("  Generated: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss",
                java.util.Locale.US).format(java.util.Date())}")
            sb.appendLine("═══════════════════════════════════════")
            sb.appendLine()
            sb.appendLine("ALERTS (${alerts.size})")
            sb.appendLine("─────────────────────────────────────")
            alerts.forEach { alert ->
                sb.appendLine("• ${alert.appName} → ${alert.dstIP}:${alert.port}")
                sb.appendLine("  Threat: ${alert.level.name} (${alert.score}/100)")
                sb.appendLine("  Country: ${alert.country}")
                sb.appendLine("  Issues: ${alert.reasons.joinToString(", ")}")
                sb.appendLine("  Action: ${alert.recommendation}")
                sb.appendLine()
            }
            sb.appendLine()
            sb.appendLine("TOP DESTINATIONS (last session)")
            sb.appendLine("─────────────────────────────────────")
            packets.groupBy { it.dstIP }
                .entries.sortedByDescending { it.value.size }
                .take(20).forEach { (ip, pkts) ->
                    sb.appendLine("  $ip — ${pkts.size} packets (${pkts.first().country})")
                }

            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val file = File(dir, "NetGuard_Report_${System.currentTimeMillis()}.txt")
            file.writeText(sb.toString())

            android.util.Log.d("NetGuard", "Report saved: ${file.absolutePath}")
        } catch (e: Exception) {
            android.util.Log.e("NetGuard", "Export failed: ${e.message}")
        }
    }
}
