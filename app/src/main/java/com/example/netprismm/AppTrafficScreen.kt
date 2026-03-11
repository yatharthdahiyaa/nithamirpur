package com.example.netprismm

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.CircularProgressIndicator
import androidx.navigation.NavController
import com.example.netprismm.ui.components.ThreatBadge
import com.example.netprismm.ui.components.ThreatLevel
import com.example.netprismm.ui.navigation.Routes
import com.example.netprismm.ui.theme.semanticDanger
import com.example.netprismm.ui.theme.semanticInfo
import com.example.netprismm.ui.theme.semanticSafe
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.netprismm.viewmodel.NetGuardViewModel
import com.example.netprismm.ui.components.DemoBanner
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color

enum class AppTrafficStatus { SAFE, SUSPICIOUS, DANGER }

data class MockApp(
    val id: String,
    val name: String,
    val packageName: String,
    val rxBytes: Long,
    val txBytes: Long,
    val threatScore: Int,
    val status: AppTrafficStatus,
    val isBackground: Boolean = false
)

// ✅ Cause 5 fix — load app icons off the main thread via Coil
@Composable
fun AppIconImage(packageName: String, appName: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    SubcomposeAsyncImage(
        model = ImageRequest.Builder(context)
            .data(try { context.packageManager.getApplicationIcon(packageName) } catch (e: Exception) { null })
            .crossfade(true)
            .build(),
        contentDescription = appName,
        modifier = modifier,
        error = {
            // Fallback letter-avatar when icon is missing or fails to load
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = appName.take(1).uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTrafficScreen(navController: NavController, viewModel: NetGuardViewModel) {
    val isDemoMode by viewModel.isDemoMode.collectAsState()
    val context = LocalContext.current
    val apps by viewModel.appTrafficList.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf<AppTrafficStatus?>(null) }
    
    var isRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            delay(1000)
            isRefreshing = false
        }
    }
    
    // ✅ If no apps loaded yet, show loading state
    if (apps.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Color(0xFF0D1117)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Color(0xFF00FF88))
                Spacer(Modifier.height(12.dp))
                Text("Loading app traffic...",
                    color = Color(0xFF8B949E), fontSize = 14.sp)
                Spacer(Modifier.height(16.dp))
                // ✅ Manual refresh button
                OutlinedButton(
                    onClick = { viewModel.forceRefreshAppTraffic() },
                    border = BorderStroke(1.dp, Color(0xFF00FF88)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Refresh Now", color = Color(0xFF00FF88))
                }
                Spacer(Modifier.height(6.dp))
                Text("This may take a few seconds",
                    color = Color(0xFF8B949E), fontSize = 12.sp)
            }
        }
        return
    }

    val allApps = remember(apps) { 
        apps.map { 
            MockApp(
                id = it.packageName, 
                name = it.appName, 
                packageName = it.packageName, 
                rxBytes = it.rxBytes, 
                txBytes = it.txBytes, 
                threatScore = it.threatScore,
                isBackground = it.isBackground,
                status = when {
                    it.threatScore >= 60 -> AppTrafficStatus.DANGER
                    it.threatScore >= 40 -> AppTrafficStatus.SUSPICIOUS
                    else -> AppTrafficStatus.SAFE
                }
            )
        }
    }
    val filteredApps = allApps.filter { app ->
        (selectedFilter == null || app.status == selectedFilter) &&
        (searchQuery.isBlank() || app.name.contains(searchQuery, ignoreCase = true))
    }.sortedByDescending { it.threatScore }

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
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = "App Traffic",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search apps...", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search", tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedFilter == null,
                        onClick = { selectedFilter = null },
                        label = { Text("All", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer)
                    )
                }
                items(AppTrafficStatus.entries.toTypedArray()) { status ->
                    FilterChip(
                        selected = selectedFilter == status,
                        onClick = { selectedFilter = status },
                        label = { Text(status.name, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = when(status) {
                                AppTrafficStatus.SAFE -> MaterialTheme.semanticSafe.copy(alpha=0.3f)
                                AppTrafficStatus.SUSPICIOUS -> MaterialTheme.semanticInfo.copy(alpha=0.3f)
                                AppTrafficStatus.DANGER -> MaterialTheme.semanticDanger.copy(alpha=0.3f)
                            }
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        com.example.netprismm.ui.components.NetGuardCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .weight(1f),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { isRefreshing = true },
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(filteredApps, key = { _, app -> app.id }) { index, app ->
                        AppRow(app = app, onClick = { navController.navigate("app_analysis/${app.packageName}") })
                        if (index < filteredApps.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline,
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                    
                    if (filteredApps.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=0.5f))
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("No apps match the filter.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRow(app: MockApp, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // ✅ Cause 5 fix: async icon via Coil
        AppIconImage(
            packageName = app.packageName,
            appName = app.name,
            modifier = Modifier
                .size(48.dp)
                .clip(MaterialTheme.shapes.medium)
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = app.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                val threatLvl = when(app.status) {
                    AppTrafficStatus.SAFE -> ThreatLevel.SAFE
                    AppTrafficStatus.SUSPICIOUS -> ThreatLevel.WARNING
                    AppTrafficStatus.DANGER -> ThreatLevel.DANGER
                }
                ThreatBadge(level = threatLvl)
                if (app.isBackground) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "BG",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(2.dp))
            
            Text(
                text = app.packageName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TrafficStat(icon = Icons.Filled.ArrowDownward, bytes = app.rxBytes, color = MaterialTheme.semanticSafe)
                TrafficStat(icon = Icons.Filled.ArrowUpward, bytes = app.txBytes, color = MaterialTheme.semanticInfo)
            }
        }
    }
}

@Composable
private fun TrafficStat(icon: androidx.compose.ui.graphics.vector.ImageVector, bytes: Long, color: androidx.compose.ui.graphics.Color) {
    val sizeMb = bytes / (1024 * 1024)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
        Text(
            text = "$sizeMb MB",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}
