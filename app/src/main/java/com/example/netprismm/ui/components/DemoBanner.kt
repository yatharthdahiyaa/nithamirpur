package com.example.netprismm.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke

@Composable
fun DemoBanner(
    isDemoMode: Boolean,
    onExitDemo: () -> Unit,
    onStartReal: () -> Unit
) {
    AnimatedVisibility(
        visible = isDemoMode,
        enter = slideInVertically() + fadeIn(),
        exit = slideOutVertically() + fadeOut()
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFFFFB300).copy(alpha = 0.12f)
            ),
            border = BorderStroke(1.dp, Color(0xFFFFB300)),
            shape = RoundedCornerShape(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Pulsing dot
                    val pulse = rememberInfiniteTransition()
                    val alpha by pulse.animateFloat(
                        initialValue = 0.4f, targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            tween(800), RepeatMode.Reverse)
                    )
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                Color(0xFFFFB300).copy(alpha = alpha),
                                CircleShape
                            )
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("DEMO MODE ACTIVE",
                            color = Color(0xFFFFB300),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp)
                        Text("Simulated threat data",
                            color = Color(0xFF8B949E),
                            fontSize = 10.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Switch to real mode
                    OutlinedButton(
                        onClick = {
                            onExitDemo()
                            onStartReal()
                        },
                        border = BorderStroke(1.dp, Color(0xFF00FF88)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("GO LIVE", color = Color(0xFF00FF88),
                            fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    // Exit demo
                    OutlinedButton(
                        onClick = onExitDemo,
                        border = BorderStroke(1.dp, Color(0xFFFFB300)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("EXIT", color = Color(0xFFFFB300),
                            fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
