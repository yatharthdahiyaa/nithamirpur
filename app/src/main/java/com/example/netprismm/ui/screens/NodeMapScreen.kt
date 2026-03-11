package com.example.netprismm.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Report
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.RoundedCornerShape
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
import kotlin.math.cos
import kotlin.math.sin

data class NetworkNode(
    val id: String,
    val ip: String,
    val country: String,
    val countryFlag: String,
    val asn: String,
    val connectionType: String,
    val port: Int,
    val threatScore: Int,
    val appName: String,
    val bytesExchanged: String,
    val isEncrypted: Boolean,
    val certificatePinned: Boolean,
    val abuseScore: Int = 0,
    val abuseReports: Int = 0,
    val lastReported: String = "N/A",
    val abuseCategories: String = "None",
    val tlsVersion: String = "N/A",
    val certIssuer: String = "N/A",
    val certExpiry: String = "N/A",
    val isSelfSigned: Boolean = false,
    val reverseDns: String = "N/A",
    val city: String = "Unknown"
)



@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NodeMapScreen(viewModel: NetGuardViewModel) {
    val isDemoMode by viewModel.isDemoMode.collectAsState()
    val context = LocalContext.current
    val nodes by viewModel.nodeList.collectAsState()
    
    var selectedNode by remember { mutableStateOf<NetworkNode?>(null) }
    var showSheet by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DemoBanner(
            isDemoMode = isDemoMode,
            onExitDemo = { viewModel.disableDemoMode() },
            onStartReal = { viewModel.startMonitoring(context) }
        )
        // App Header
        Text(
            text = "Network Map",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp)
        )
        Text(
            text = "Active connections and regional topology",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, bottom = 16.dp)
        )

        // Section 1: Relational Node Graph
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .padding(horizontal = 16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (nodes.isEmpty()) {
                    Text("No active connections",
                        color = Color(0xFF8B949E))
                } else {
                    NodeRelationGraph(
                        nodes = nodes,
                        modifier = Modifier.fillMaxSize().padding(16.dp)
                    )
                    // Center label
                    Text("YOUR\nPHONE",
                        color = Color(0xFF00FF88),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
        }

        // Section 2: Node List
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(nodes) { node ->
                NodeListCard(node = node) {
                    selectedNode = node
                    showSheet = true
                }
            }
        }
    }

    if (showSheet && selectedNode != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            NodeDetailSheetContent(node = selectedNode!!) {
                showSheet = false
            }
        }
    }
}

@Composable
fun NodeRelationGraph(
    nodes: List<NetworkNode>,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "node_graph")

    // Animate dashed lines to show data flowing
    val dashOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 50f,
        animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing))
    )

    // Pulse animation for center node
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(tween(1000), RepeatMode.Reverse)
    )

    Canvas(modifier = modifier) {
        val centerX = size.width / 2f
        val centerY = size.height / 2f
        val centerRadius = 36f
        val nodeRadius = 24f
        val orbitRadius = minOf(size.width, size.height) / 2.5f

        // Draw connection lines FIRST (behind nodes)
        nodes.take(8).forEachIndexed { index, node ->
            val angle = (360f / nodes.take(8).size.coerceAtLeast(1)) * index - 90f
            val rad = Math.toRadians(angle.toDouble())
            val nodeX = centerX + (orbitRadius * cos(rad)).toFloat()
            val nodeY = centerY + (orbitRadius * sin(rad)).toFloat()

            val lineColor = when {
                node.threatScore >= 70 -> Color(0xFFFF4444)
                node.threatScore >= 40 -> Color(0xFFFFB300)
                else                   -> Color(0xFF00FF88)
            }

            // Animated dashed line
            drawLine(
                color = lineColor.copy(alpha = 0.6f),
                start = Offset(centerX, centerY),
                end = Offset(nodeX, nodeY),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(
                    floatArrayOf(12f, 8f),
                    dashOffset
                )
            )

            // Glow effect on line
            drawLine(
                color = lineColor.copy(alpha = 0.15f),
                start = Offset(centerX, centerY),
                end = Offset(nodeX, nodeY),
                strokeWidth = 8f
            )
        }

        // Draw center phone node
        drawCircle(
            color = Color(0xFF00FF88).copy(alpha = 0.15f),
            radius = centerRadius * 1.8f * pulseScale,
            center = Offset(centerX, centerY)
        )
        drawCircle(
            color = Color(0xFF21262D),
            radius = centerRadius,
            center = Offset(centerX, centerY)
        )
        drawCircle(
            color = Color(0xFF00FF88),
            radius = centerRadius,
            center = Offset(centerX, centerY),
            style = Stroke(width = 2f)
        )

        // Draw remote nodes
        nodes.take(8).forEachIndexed { index, node ->
            val angle = (360f / nodes.take(8).size.coerceAtLeast(1)) * index - 90f
            val rad = Math.toRadians(angle.toDouble())
            val nodeX = centerX + (orbitRadius * cos(rad)).toFloat()
            val nodeY = centerY + (orbitRadius * sin(rad)).toFloat()

            val nodeColor = when {
                node.threatScore >= 70 -> Color(0xFFFF4444)
                node.threatScore >= 40 -> Color(0xFFFFB300)
                else                   -> Color(0xFF00FF88)
            }

            // Glow ring
            drawCircle(
                color = nodeColor.copy(alpha = 0.2f),
                radius = nodeRadius * 1.6f,
                center = Offset(nodeX, nodeY)
            )
            // Node circle
            drawCircle(
                color = Color(0xFF161B22),
                radius = nodeRadius,
                center = Offset(nodeX, nodeY)
            )
            drawCircle(
                color = nodeColor,
                radius = nodeRadius,
                center = Offset(nodeX, nodeY),
                style = Stroke(width = 2f)
            )
        }
    }
}

// ── Section 1: Canvas Map ──────────────────────────────────────────────────

@Composable
fun CanvasMap(nodes: List<NetworkNode>, onNodeClick: (NetworkNode) -> Unit) {
    val infiniteTransition = rememberInfiniteTransition(label = "dash")
    val dashPhase by infiniteTransition.animateFloat(
        initialValue = 40f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dashPhase"
    )

    // Using a simple radius approach
    var nodePositions by remember { mutableStateOf(emptyMap<NetworkNode, Offset>()) }

    val safeColor = MaterialTheme.semanticSafe
    val warnColor = MaterialTheme.semanticWarning
    val dangerColor = MaterialTheme.semanticDanger
    val surfaceColor = MaterialTheme.colorScheme.surface

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(nodes) {
                detectTapGestures { tapOffset ->
                    nodePositions.forEach { (node, offset) ->
                        // 40f radius for tap target
                        if ((tapOffset - offset).getDistance() < 60f) {
                            onNodeClick(node)
                        }
                    }
                }
            }
    ) {
        val centerNode = Offset(size.width / 2, size.height - 40.dp.toPx())
        val arcRadius = size.width * 0.35f
        
        // Calculate positions
        val newPositions = mutableMapOf<NetworkNode, Offset>()
        nodes.forEachIndexed { index, node ->
            // Distribute angles evenly from 190 to 350 degrees
            val totalNodes = nodes.size
            val angleDeg = 180f + 10f + ((160f / (totalNodes - 1).coerceAtLeast(1)) * index)
            val angleRad = Math.toRadians(angleDeg.toDouble())
            
            val nx = centerNode.x + arcRadius * cos(angleRad).toFloat()
            val ny = centerNode.y + arcRadius * sin(angleRad).toFloat()
            val nOffset = Offset(nx, ny)
            newPositions[node] = nOffset

            val lineColor = when {
                node.threatScore > 70 -> dangerColor
                node.threatScore > 40 -> warnColor
                else -> safeColor
            }

            // Draw animated connecting line
            drawLine(
                color = lineColor.copy(alpha = 0.6f),
                start = centerNode,
                end = nOffset,
                strokeWidth = 3.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(20f, 20f), phase = dashPhase)
            )

            // Draw Node Circle
            drawCircle(
                color = surfaceColor,
                radius = 20.dp.toPx(),
                center = nOffset
            )
            drawCircle(
                color = lineColor,
                radius = 20.dp.toPx(),
                center = nOffset,
                style = Stroke(width = 3.dp.toPx())
            )
        }
        
        nodePositions = newPositions

        // Draw Central Phone Node
        drawCircle(
            color = surfaceColor,
            radius = 32.dp.toPx(),
            center = centerNode
        )
        drawCircle(
            color = safeColor,
            radius = 32.dp.toPx(),
            center = centerNode,
            style = Stroke(width = 4.dp.toPx())
        )
    }

    // Overlays for text inside Canvas (easier as a Box overlay)
    Box(modifier = Modifier.fillMaxSize()) {
        nodePositions.forEach { (node, offset) ->
            Box(
                modifier = Modifier
                    .padding(
                        start = with(androidx.compose.ui.platform.LocalDensity.current) { (offset.x - 20.dp.toPx()).toDp() },
                        top = with(androidx.compose.ui.platform.LocalDensity.current) { (offset.y - 20.dp.toPx()).toDp() }
                    )
                    .size(40.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(node.countryFlag, fontSize = 20.sp)
            }
        }
        
        // Center text
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 15.dp) // Adjusted for center_y = height - 40.dp roughly
        ) {
            Text(
                "YOUR PHONE", 
                style = MaterialTheme.typography.labelSmall, 
                color = MaterialTheme.semanticSafe,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.background(MaterialTheme.colorScheme.surface.copy(alpha=0.7f), MaterialTheme.shapes.small).padding(4.dp)
            )
        }
    }
}

// ── Section 2: Node List ───────────────────────────────────────────────────

@Composable
fun NodeListCard(node: NetworkNode, onClick: () -> Unit) {
    val ringColor = when {
        node.threatScore > 70 -> MaterialTheme.semanticDanger
        node.threatScore > 40 -> MaterialTheme.semanticWarning
        else -> MaterialTheme.semanticSafe
    }

    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Row 1: IP + Flag + ASN
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(node.countryFlag, fontSize = 20.sp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(node.ip, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.weight(1f))
                Text(node.asn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Row 2: Badges + App
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Badge(node.connectionType)
                Badge("Port ${node.port}")
                Text(node.appName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground)
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(modifier = Modifier.height(16.dp))

            // Row 3: Threat + Security + Bytes
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Threat Score
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(36.dp)) {
                    androidx.compose.material3.CircularProgressIndicator(
                        progress = { node.threatScore / 100f },
                        modifier = Modifier.fillMaxSize(),
                        color = ringColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Round
                    )
                    Text(node.threatScore.toString(), style = MaterialTheme.typography.labelSmall, color = ringColor)
                }
                
                Spacer(modifier = Modifier.width(16.dp))
                
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (node.isEncrypted) Icons.Filled.Lock else Icons.Filled.LockOpen,
                            contentDescription = null,
                            tint = if (node.isEncrypted) MaterialTheme.semanticSafe else MaterialTheme.semanticDanger,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (node.isEncrypted) "Encrypted" else "Unencrypted", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        
                        Spacer(modifier = Modifier.width(16.dp))

                        Icon(
                            imageVector = if (node.certificatePinned) Icons.Filled.CheckCircle else Icons.Filled.Report,
                            contentDescription = null,
                            tint = if (node.certificatePinned) MaterialTheme.semanticSafe else MaterialTheme.semanticWarning,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (node.certificatePinned) "Pinned" else "Not Pinned", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(node.bytesExchanged, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onBackground)
                }
            }
        }
    }
}

@Composable
fun Badge(text: String) {
    Box(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ── Section 3: Bottom Sheet ────────────────────────────────────────────────

@Composable
fun NodeDetailSheetContent(node: NetworkNode, onDismiss: () -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp)) {
        item {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(node.countryFlag, fontSize = 32.sp)
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(node.ip, style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Text("${node.city}, ${node.country} • ${node.asn}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }

        item {
            // Threat Analysis
            Text("THREAT ANALYSIS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.semanticDanger)
            Spacer(modifier = Modifier.height(12.dp))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    NodeDetailRow("Abuse Confidence Score", "${node.abuseScore}/100", if (node.abuseScore > 50) MaterialTheme.semanticDanger else MaterialTheme.semanticSafe)
                    NodeDetailRow("Total Abuse Reports", "${node.abuseReports}")
                    NodeDetailRow("Last Reported", node.lastReported)
                    NodeDetailRow("Abuse Categories", node.abuseCategories)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }

        item {
            // Security Info
            Text("CONNECTION & SECURITY", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.semanticInfo)
            Spacer(modifier = Modifier.height(12.dp))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    NodeDetailRow("Protocol & Port", "${node.connectionType} / ${node.port}")
                    NodeDetailRow("Reverse DNS", node.reverseDns)
                    NodeDetailRow("TLS Version", node.tlsVersion)
                    NodeDetailRow("Cert Issuer", node.certIssuer)
                    NodeDetailRow("Cert Expiry", node.certExpiry)
                    NodeDetailRow("Self-Signed", if (node.isSelfSigned) "Yes" else "No")
                    NodeDetailRow("Certificate Pinned", if (node.certificatePinned) "Yes" else "No")
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }

        item {
            // App Association
            Text("APP ASSOCIATION", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(12.dp))
            Text("Connection opened by: ${node.appName}", style = MaterialTheme.typography.bodyLarge)
            Spacer(modifier = Modifier.height(32.dp))
        }

        item {
            // Action Buttons
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp)) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.semanticDanger)
                ) {
                    Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("BLOCK IP")
                }
                
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Filled.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("REPORT")
                }
            }
        }
    }
}

@Composable
private fun NodeDetailRow(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onBackground) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = valueColor, fontWeight = FontWeight.Bold)
    }
}
