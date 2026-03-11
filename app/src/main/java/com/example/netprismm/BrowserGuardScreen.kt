package com.example.netprismm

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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.netprismm.ui.theme.semanticDanger
import com.example.netprismm.ui.theme.semanticSafe

import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.netprismm.viewmodel.NetGuardViewModel
import com.example.netprismm.viewmodel.UrlScanResult
import com.example.netprismm.ui.components.DemoBanner
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserGuardScreen(viewModel: NetGuardViewModel) {
    val isDemoMode by viewModel.isDemoMode.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    var urlInput by remember { mutableStateOf("") }
    var scanResult by remember { mutableStateOf<UrlScanResult?>(null) }
    var showExplanationSheet by remember { mutableStateOf(false) }
    
    val focusManager = LocalFocusManager.current
    val sheetState = rememberModalBottomSheetState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
    ) {
        DemoBanner(
            isDemoMode = isDemoMode,
            onExitDemo = { viewModel.disableDemoMode() },
            onStartReal = { viewModel.startMonitoring(context) }
        )
        Text("Browser Guard", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Text("Deep URL inspection & threat scanning", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = urlInput,
            onValueChange = { 
                urlInput = it
                scanResult = null
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Paste URL here", color = MaterialTheme.colorScheme.onSurfaceVariant) },
            singleLine = true,
            trailingIcon = { 
                IconButton(onClick = { urlInput = "http://suspicious-site.ru/login" }) {
                    Icon(Icons.Filled.ContentPaste, contentDescription = "Simulate Paste", tint = MaterialTheme.colorScheme.primary)
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    focusManager.clearFocus()
                    scope.launch { scanResult = viewModel.scanUrl(urlInput) }
                }
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            ),
            shape = MaterialTheme.shapes.large,
        )

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                focusManager.clearFocus()
                scope.launch { scanResult = viewModel.scanUrl(urlInput) }
            },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
            shape = MaterialTheme.shapes.large,
            enabled = urlInput.isNotBlank()
        ) {
            Text("SCAN URL", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
        }

        Spacer(modifier = Modifier.height(24.dp))

        scanResult?.let { result ->
            when (result.level.name) {
                "CRITICAL", "HIGH", "MEDIUM" -> ThreatResultCard(
                    result = result,
                    onWhyFlagged = { showExplanationSheet = true },
                    onReset = { urlInput = ""; scanResult = null }
                )
                else -> SafeResultCard(result) { urlInput = ""; scanResult = null }
            }
        }
    }

    if (showExplanationSheet) {
        val threat = scanResult ?: return
        ModalBottomSheet(
            onDismissRequest = { showExplanationSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text("Why is this flagged?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(modifier = Modifier.height(16.dp))
                Text("The NetGuard engine detected the following security violations:", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(16.dp))
                
                Box(modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp)) {
                    Text(threat.reasons.firstOrNull() ?: "Security threat detected.", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.semanticDanger)
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                Text("Proceeding to this domain may expose your device to phishing, malware, or unencrypted data interception. It is highly advised to return to safety.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(48.dp))
            }
        }
    }
}



@Composable
private fun ThreatResultCard(result: UrlScanResult, onWhyFlagged: () -> Unit, onReset: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.semanticDanger.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.semanticDanger, modifier = Modifier.size(32.dp))
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text("${result.level.name} THREAT DETECTED", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.semanticDanger, fontWeight = FontWeight.Bold)
                    Text("Score: ${result.score}/100", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.semanticDanger.copy(alpha = 0.8f))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            
            TextButton(onClick = onWhyFlagged, modifier = Modifier.fillMaxWidth()) {
                Text("Why is this flagged?", color = MaterialTheme.colorScheme.primary)
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onReset, modifier = Modifier.weight(1f).height(48.dp), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.semanticDanger), shape = MaterialTheme.shapes.medium) {
                    Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("BLOCK", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SafeResultCard(result: UrlScanResult, onReset: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.semanticSafe.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.semanticSafe, modifier = Modifier.size(32.dp))
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text("LINK IS SAFE", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.semanticSafe, fontWeight = FontWeight.Bold)
                    Text("Score: ${result.score}/100 (Clean)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.semanticSafe.copy(alpha = 0.8f))
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(onClick = onReset, modifier = Modifier.fillMaxWidth().height(48.dp), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.semanticSafe), border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline), shape = MaterialTheme.shapes.medium) {
                Text("OPEN LINK", fontWeight = FontWeight.Bold)
            }
        }
    }
}
