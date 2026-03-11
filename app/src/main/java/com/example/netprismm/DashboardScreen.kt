package com.example.netprismm

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController

import com.example.netprismm.ui.theme.semanticSafe
import com.example.netprismm.ui.theme.semanticWarning
import com.example.netprismm.ui.theme.semanticDanger
import com.example.netprismm.ui.theme.semanticInfo
import com.example.netprismm.ui.components.DemoBanner
import android.net.VpnService
import android.app.Activity.RESULT_OK
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.netprismm.viewmodel.NetGuardViewModel
import com.example.netprismm.ui.screens.NetworkNode
import androidx.compose.foundation.shape.RoundedCornerShape

data class DashboardNode(
    val ip: String,
    val port: Int,
    val country: String,
    val protocol: String,
    val isDangerous: Boolean,
    val packageName: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(navController: NavController, viewModel: NetGuardViewModel) {
    val isDemoMode by viewModel.isDemoMode.collectAsState()
    val context = LocalContext.current
    
    val isMonitoring by viewModel.isMonitoring.collectAsState()
    val threatLevel by viewModel.overallThreatLevel.collectAsState()
    val alerts by viewModel.activeAlerts.collectAsState()
    val nodes by viewModel.nodeList.collectAsState()
    val packetsScanned by viewModel.totalPacketCount.collectAsState()
    
    val packets by viewModel.livePackets.collectAsState()
    val pps by viewModel.packetsPerSecond.collectAsState()
    
    val vpnLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            viewModel.startMonitoring(context)
        }
    }

    // We maintain a local list so we can swipe to dismiss them
    val suspiciousNodes = remember(nodes) {
        nodes.filter { it.threatScore > 40 }.map { node -> 
            DashboardNode(
                ip = node.ip,
                port = node.port,
                country = node.country,
                protocol = node.connectionType,
                isDangerous = node.threatScore > 70,
                packageName = node.appName // We use appName as a fallback/key if package isn't directly in Node
            )
        }.toMutableStateList()
    }
    androidx.compose.runtime.LaunchedEffect(packets.size) {
        if (packets.isNotEmpty()) {
            android.util.Log.d("NetGuard_UI", "UI received packet: ${packets.last().dstIP}")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.semanticSafe)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("NetGuard", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    }
                },
                actions = {
                    IconButton(onClick = { navController.navigate(com.example.netprismm.ui.navigation.Routes.SETTINGS) }) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                DemoBanner(
                    isDemoMode = isDemoMode,
                    onExitDemo = { viewModel.disableDemoMode() },
                    onStartReal = { 
                        val vpnIntent = VpnService.prepare(context)
                        if (vpnIntent != null) vpnLauncher.launch(vpnIntent)
                        else viewModel.startMonitoring(context)
                    }
                )

                // ✅ Dashboard 3-button row: LIVE / DEMO / STOP
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // LIVE button
                    androidx.compose.material3.Button(
                        onClick = {
                            if (isDemoMode) viewModel.disableDemoMode()
                            val vpnIntent = VpnService.prepare(context)
                            if (vpnIntent != null) vpnLauncher.launch(vpnIntent)
                            else viewModel.startMonitoring(context)
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = if (isMonitoring && !isDemoMode)
                                Color(0xFF00FF88) else Color(0xFF21262D)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00FF88))
                    ) {
                        Text(
                            if (isMonitoring && !isDemoMode) "● LIVE" else "START LIVE",
                            color = if (isMonitoring && !isDemoMode)
                                Color(0xFF0D1117) else Color(0xFF00FF88),
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }

                    // DEMO button
                    androidx.compose.material3.Button(
                        onClick = {
                            if (isDemoMode) viewModel.disableDemoMode()
                            else viewModel.enableDemoMode()
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = if (isDemoMode)
                                Color(0xFFFFB300) else Color(0xFF21262D)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFFB300))
                    ) {
                        Text(
                            if (isDemoMode) "● DEMO" else "DEMO MODE",
                            color = if (isDemoMode)
                                Color(0xFF0D1117) else Color(0xFFFFB300),
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }

                    // STOP button
                    if (isMonitoring || isDemoMode) {
                        androidx.compose.material3.Button(
                            onClick = {
                                viewModel.disableDemoMode()
                                viewModel.stopMonitoring()
                            },
                            modifier = Modifier.weight(1f).height(48.dp),
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFF4444).copy(alpha = 0.15f)
                            ),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF4444))
                        ) {
                            Text("STOP", color = Color(0xFFFF4444),
                                fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                }

                Text(
                    text = "Live packets: ${packets.size} | PPS: $pps",
                    color = Color(0xFF00FF88),
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                
                Text("NETWORK STATUS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        modifier = Modifier.weight(1f),
                        title = "Packets Processed",
                        value = packetsScanned.toString(),
                        accentColor = MaterialTheme.semanticSafe
                    )
                    StatCard(
                        modifier = Modifier.weight(1f),
                        title = "Unique Nodes",
                        value = nodes.size.toString(),
                        accentColor = MaterialTheme.semanticInfo
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                StatCard(
                    modifier = Modifier.fillMaxWidth(),
                    title = "Active Threats",
                    value = alerts.size.toString(),
                    accentColor = if (alerts.isNotEmpty()) MaterialTheme.semanticDanger else MaterialTheme.semanticSafe,
                    isHero = true
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("SUSPICIOUS CONNECTIONS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "${suspiciousNodes.size} Pending", 
                        style = MaterialTheme.typography.labelSmall, 
                        color = MaterialTheme.semanticWarning
                    )
                }
            }

            items(suspiciousNodes, key = { it.ip }) { node ->
                SwipeableConnectionCard(
                    node = node,
                    onDismiss = { suspiciousNodes.remove(node) },
                    onClick = { navController.navigate("detail/${node.packageName}") }
                )
            }
            
            if (suspiciousNodes.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=0.5f))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("No suspicious activity detected.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    accentColor: Color,
    isHero: Boolean = false
) {
    com.example.netprismm.ui.components.NetGuardCard(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(accentColor.copy(alpha = 0.15f), Color.Transparent),
                        start = Offset(0f, 0f),
                        end = Offset(0f, Float.POSITIVE_INFINITY)
                    )
                )
                .padding(16.dp)
        ) {
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                AnimatedContent(
                    targetState = value,
                    transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(300)) },
                    label = "stat_value"
                ) { targetValue ->
                    Text(
                        text = targetValue,
                        style = if (isHero) MaterialTheme.typography.displayMedium else MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = accentColor
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeableConnectionCard(
    node: DashboardNode,
    onDismiss: () -> Unit,
    onClick: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = {
            if (it == SwipeToDismissBoxValue.EndToStart) {
                onDismiss()
                true
            } else false
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            val color by animateColorAsState(
                when (dismissState.targetValue) {
                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.semanticDanger
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }, label = "swipe_color"
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(MaterialTheme.shapes.medium)
                    .background(color)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(Icons.Filled.Block, contentDescription = "Block", tint = MaterialTheme.colorScheme.onError)
            }
        }
    ) {
        com.example.netprismm.ui.components.NetGuardClickableCard(
            modifier = Modifier.fillMaxWidth(),
            onClick = onClick,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(if (node.isDangerous) MaterialTheme.semanticDanger else MaterialTheme.semanticWarning)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(node.ip, style = MaterialTheme.typography.bodyLarge, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Text("Port: ${node.port} • ${node.country}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                ProtocolChip(protocol = node.protocol)
            }
        }
    }
}

@Composable
fun ProtocolChip(protocol: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = protocol,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
    }
}
