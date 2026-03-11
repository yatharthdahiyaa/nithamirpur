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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.netprismm.ui.theme.semanticDanger
import com.example.netprismm.ui.theme.semanticSafe
import com.example.netprismm.ui.theme.semanticWarning

enum class ThreatLevel { SAFE, WARNING, DANGER }

@Composable
fun ThreatBadge(level: ThreatLevel, modifier: Modifier = Modifier) {
    val (color, icon, text) = when (level) {
        ThreatLevel.SAFE -> Triple(MaterialTheme.semanticSafe, Icons.Filled.Security, "SAFE")
        ThreatLevel.WARNING -> Triple(MaterialTheme.semanticWarning, Icons.Filled.Info, "SUSPICIOUS")
        ThreatLevel.DANGER -> Triple(MaterialTheme.semanticDanger, Icons.Filled.Warning, "DANGER")
    }

    val shape = RoundedCornerShape(4.dp)
    
    Box(
        modifier = modifier
            .clip(shape)
            .background(color.copy(alpha = 0.15f))
            .border(1.dp, color.copy(alpha = 0.5f), shape)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = color,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = color
            )
        }
    }
}
