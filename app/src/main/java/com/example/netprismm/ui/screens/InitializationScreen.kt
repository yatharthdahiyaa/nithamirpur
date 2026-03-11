package com.example.netprismm.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.netprismm.ui.theme.semanticSafe
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.netprismm.ui.components.DemoBanner
import com.example.netprismm.viewmodel.NetGuardViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext

val initializationSteps = listOf(
    "Loading threat database...",
    "Initializing VPN tunnel interface...",
    "Binding to network interface (TUN0)...",
    "Starting packet capture engine...",
    "Loading IP reputation service...",
    "Connecting to AbuseIPDB threat feed...",
    "Scanning installed applications (found 34 apps)...",
    "Checking certificate pinning status...",
    "Analyzing active TCP/UDP connections...",
    "Multi-node verification: Node 1 OK, Node 2 OK, Node 3 OK...",
    "NetGuard is active. Monitoring 34 applications."
)

@Composable
fun InitializationScreen(onInitializationComplete: () -> Unit, viewModel: NetGuardViewModel) {
    val isDemoMode by viewModel.isDemoMode.collectAsState()
    val context = LocalContext.current
    val visibleSteps = remember { mutableStateListOf<String>() }
    var currentStepIndex by remember { mutableStateOf(0) }
    var progress by remember { mutableStateOf(0f) }
    var showFlash by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    // Blinking cursor animation
    val cursorAlpha = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        cursorAlpha.animateTo(
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(400, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            )
        )
    }

    LaunchedEffect(Unit) {
        // Total delay intended is ~3 seconds total for 11 steps = ~270ms per step
        for (i in initializationSteps.indices) {
            visibleSteps.add(initializationSteps[i])
            currentStepIndex = i
            progress = (i + 1).toFloat() / initializationSteps.size
            
            // Auto-scroll to bottom
            launch {
                listState.animateScrollToItem(visibleSteps.size - 1)
            }
            
            delay(270) // Fixed delay for exactly 3 seconds total
        }

        delay(300) // Brief pause at 100%
        showFlash = true
        delay(300) // Flash duration
        onInitializationComplete()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
        ) {
            DemoBanner(
                isDemoMode = isDemoMode,
                onExitDemo = { viewModel.disableDemoMode() },
                onStartReal = { viewModel.startMonitoring(context) }
            )
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = null,
                    tint = MaterialTheme.semanticSafe,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "NETGUARD CORE",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "Starting service v2.4.1",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Auto-scrolling Terminal Logs
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f)
            ) {
                itemsIndexed(visibleSteps) { index, step ->
                    LogLine(
                        text = step,
                        isCurrent = index == currentStepIndex,
                        cursorAlpha = cursorAlpha.value
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Progress Bar
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = MaterialTheme.semanticSafe,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${(progress * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.semanticSafe,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.align(Alignment.End)
            )
        }

        // Full Screen Flash Effect at the end
        AnimatedVisibility(
            visible = showFlash,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(300))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.semanticSafe.copy(alpha = 0.3f))
            )
        }
    }
}

@Composable
private fun LogLine(text: String, isCurrent: Boolean, cursorAlpha: Float) {
    AnimatedVisibility(
        visible = true, // We only add items to the list when they are meant to be visible
        enter = slideInHorizontally(
            initialOffsetX = { -50 },
            animationSpec = tween(300, easing = FastOutSlowInEasing)
        ) + fadeIn(tween(300))
    ) {
        Row(
            modifier = Modifier.padding(vertical = 6.dp).fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            if (!isCurrent) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.semanticSafe,
                    modifier = Modifier.size(16.dp).padding(top = 2.dp)
                )
            } else {
                Text(
                    text = "[▮]",
                    color = MaterialTheme.semanticSafe,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 1.dp).alpha(cursorAlpha)
                )
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            Text(
                text = text,
                color = if (!isCurrent) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        }
    }
}
