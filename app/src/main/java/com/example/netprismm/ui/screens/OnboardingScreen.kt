package com.example.netprismm.ui.screens

import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.netprismm.ui.components.DemoBanner
import com.example.netprismm.ui.theme.semanticSafe
import com.example.netprismm.util.PermissionHelper
import com.example.netprismm.viewmodel.NetGuardViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(onFinish: () -> Unit, viewModel: NetGuardViewModel) {
    val isDemoMode by viewModel.isDemoMode.collectAsState()
    val context = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { 5 })
    val scope = rememberCoroutineScope()

    // Observe permission states to auto-advance or update UI
    var vpnGranted by remember { mutableStateOf(PermissionHelper.isVpnGranted(context)) }
    var usageGranted by remember { mutableStateOf(PermissionHelper.isUsageStatsGranted(context)) }
    var notifGranted by remember { mutableStateOf(PermissionHelper.isNotificationsGranted(context)) }
    var batteryGranted by remember { mutableStateOf(PermissionHelper.isBatteryOptimizationIgnored(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vpnGranted = PermissionHelper.isVpnGranted(context)
                usageGranted = PermissionHelper.isUsageStatsGranted(context)
                notifGranted = PermissionHelper.isNotificationsGranted(context)
                batteryGranted = PermissionHelper.isBatteryOptimizationIgnored(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column {
            DemoBanner(
                isDemoMode = isDemoMode,
                onExitDemo = { viewModel.disableDemoMode() },
                onStartReal = { viewModel.startMonitoring(context) }
            )
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = false // Force users to click buttons to proceed
            ) { page ->
                when (page) {
                    0 -> WelcomeSlide { scope.launch { pagerState.animateScrollToPage(1) } }
                    1 -> VpnSlide(
                        granted = vpnGranted,
                        onGrantChange = { vpnGranted = it },
                        onNext = { scope.launch { pagerState.animateScrollToPage(2) } }
                    )
                    2 -> UsageStatsSlide(
                        granted = usageGranted,
                        onNext = { scope.launch { pagerState.animateScrollToPage(3) } }
                    )
                    3 -> NotificationSlide(
                        granted = notifGranted,
                        onGrantChange = { notifGranted = it },
                        onNext = { scope.launch { pagerState.animateScrollToPage(4) } }
                    )
                    4 -> BatterySlide(
                        granted = batteryGranted,
                        onFinish = onFinish
                    )
                }
            }
        }

        // Top Right Skip Button
        if (pagerState.currentPage in 1..3) {
            TextButton(
                onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
            ) {
                Text("Skip", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Bottom Indicators
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            repeat(5) { iteration ->
                val isActive = pagerState.currentPage == iteration
                val width by animateFloatAsState(targetValue = if (isActive) 24f else 8f, label = "dot_width")
                val color = if (isActive) MaterialTheme.semanticSafe else MaterialTheme.colorScheme.surfaceVariant
                
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .height(8.dp)
                        .width(width.dp)
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }
    }
}

@Composable
private fun WelcomeSlide(onNext: () -> Unit) {
    val scale = remember { Animatable(0.5f) }
    val pulse = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        scale.animateTo(1f, animationSpec = tween(800, easing = FastOutSlowInEasing))
        pulse.animateTo(1.5f, animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing), RepeatMode.Restart))
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(modifier = Modifier.weight(1f))
        
        Box(contentAlignment = Alignment.Center) {
            Icon(
                Icons.Filled.Security,
                contentDescription = null,
                tint = MaterialTheme.semanticSafe.copy(alpha = 1f - ((pulse.value - 1f) * 2f).coerceIn(0f, 1f)),
                modifier = Modifier.size(120.dp).scale(pulse.value)
            )
            Icon(
                Icons.Filled.Security,
                contentDescription = "NetGuard Shield",
                tint = MaterialTheme.semanticSafe,
                modifier = Modifier.size(120.dp).scale(scale.value)
            )
        }
        
        Spacer(modifier = Modifier.height(32.dp))
        Text("NetGuard", fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.semanticSafe)
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            "Your phone. Your privacy. Your control.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.weight(1f))
        
        Button(
            onClick = onNext,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.semanticSafe, contentColor = MaterialTheme.colorScheme.background),
            shape = MaterialTheme.shapes.large
        ) {
            Text("Get Started", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
        Spacer(modifier = Modifier.height(48.dp))
    }
}

@Composable
private fun VpnSlide(granted: Boolean, onGrantChange: (Boolean) -> Unit, onNext: () -> Unit) {
    val context = LocalContext.current
    val vpnLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        onGrantChange(PermissionHelper.isVpnGranted(context))
        if (PermissionHelper.isVpnGranted(context)) onNext()
    }

    GenericSlide(
        icon = Icons.Filled.VpnKey,
        title = "Network Capture",
        desc = "NetGuard uses Android's built-in VPN API to capture traffic LOCALLY on your device. No data leaves your phone. No external VPN server is used.",
        granted = granted,
        actionText = "Grant VPN Access",
        onAction = {
            val intent = VpnService.prepare(context)
            if (intent != null) vpnLauncher.launch(intent) else {
                onGrantChange(true)
                onNext()
            }
        },
        onNext = onNext
    )
}

@Composable
private fun UsageStatsSlide(granted: Boolean, onNext: () -> Unit) {
    val context = LocalContext.current
    GenericSlide(
        icon = Icons.Filled.BarChart,
        title = "App Usage Data",
        desc = "Required to see which app is sending how much data. We only read traffic statistics — never your app content.",
        granted = granted,
        actionText = "Open Settings",
        onAction = {
            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            })
        },
        onNext = onNext
    )
}

@Composable
private fun NotificationSlide(granted: Boolean, onGrantChange: (Boolean) -> Unit, onNext: () -> Unit) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        onGrantChange(isGranted)
        if (isGranted) onNext()
    }
    
    GenericSlide(
        icon = Icons.Filled.NotificationsActive,
        title = "Threat Alerts",
        desc = "Get instant notifications when suspicious traffic is detected — like an app secretly contacting a foreign server.",
        granted = granted,
        actionText = "Allow Notifications",
        onAction = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                launcher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            } else {
                onGrantChange(true)
                onNext()
            }
        },
        onNext = onNext
    )
}

@Composable
private fun BatterySlide(granted: Boolean, onFinish: () -> Unit) {
    val context = LocalContext.current
    GenericSlide(
        icon = Icons.Filled.BatteryChargingFull,
        title = "Always-On Protection",
        desc = "Prevent Android from killing NetGuard in the background. This ensures continuous monitoring even when your screen is off.",
        granted = granted,
        actionText = "Disable Optimization",
        onAction = {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${context.packageName}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        },
        onNext = onFinish
    )
}

@Composable
private fun GenericSlide(
    icon: ImageVector,
    title: String,
    desc: String,
    granted: Boolean,
    actionText: String,
    onAction: () -> Unit,
    onNext: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (granted) Icons.Filled.CheckCircle else icon,
            contentDescription = null,
            tint = if (granted) MaterialTheme.semanticSafe else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(80.dp)
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            desc,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(48.dp))
        
        if (granted) {
            Button(
                onClick = onNext,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.semanticSafe),
                shape = MaterialTheme.shapes.large
            ) {
                Text("Permission Granted \u2713", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        } else {
            Button(
                onClick = onAction,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                shape = MaterialTheme.shapes.large
            ) {
                Text(actionText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
        Spacer(modifier = Modifier.height(48.dp))
    }
}
