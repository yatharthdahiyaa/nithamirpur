package com.example.netprismm.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Http
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

import com.example.netprismm.ui.theme.semanticInfo
import com.example.netprismm.ui.theme.semanticSafe
import com.example.netprismm.ui.theme.semanticWarning

@Composable
fun ProtocolChip(protocol: String, modifier: Modifier = Modifier) {
    val (icon, color) = when (protocol.uppercase()) {
        "HTTP" -> Icons.Filled.Http to MaterialTheme.semanticWarning
        "HTTPS" -> Icons.Filled.Lock to MaterialTheme.semanticSafe
        "DNS" -> Icons.Filled.Language to MaterialTheme.semanticInfo
        "TCP" -> Icons.Filled.SyncAlt to MaterialTheme.colorScheme.onSurfaceVariant
        "UDP" -> Icons.Filled.SyncAlt to MaterialTheme.colorScheme.onSurfaceVariant
        else -> Icons.Filled.SyncAlt to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = protocol,
                tint = color,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = protocol.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}
