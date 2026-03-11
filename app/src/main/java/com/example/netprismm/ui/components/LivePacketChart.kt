package com.example.netprismm.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.netprismm.data.ParsedPacket

@Composable
fun LivePacketChart(
    packets: List<ParsedPacket>,
    modifier: Modifier = Modifier
) {
    // Build per-second data points from last 30 seconds
    val now = System.currentTimeMillis()
    val windowMs = 30_000L
    val bucketMs = 1_000L
    val bucketCount = 30

    data class ChartPoint(
        val tcp: Int, val udp: Int,
        val dns: Int, val http: Int
    )

    // ✅ Debounce calculation — only recomputes every 2 seconds (Crashing fix)
    val dataPoints = remember(
        (System.currentTimeMillis() / 2000L) // changes every 2 seconds
    ) {
        (0 until bucketCount).map { i ->
            val bucketStart = now - (bucketCount - i) * bucketMs
            val bucketEnd = bucketStart + bucketMs
            val bucket = packets.filter {
                it.timestamp in bucketStart until bucketEnd
            }
            ChartPoint(
                tcp = bucket.count {
                    it.protocol == "TCP" && it.dstPort != 443 },
                udp = bucket.count { it.protocol == "UDP" },
                dns = bucket.count { it.dstPort == 53 },
                http = bucket.count {
                    it.dstPort == 443 || it.dstPort == 80 }
            )
        }
    }

    val maxVal = remember(dataPoints) {
        dataPoints.maxOf {
            maxOf(it.tcp, it.udp, it.dns, it.http)
        }.coerceAtLeast(5).toFloat()
    }

    // Animate chart on data change
    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(500),
        label = "chartAnim"
    )

    Column(modifier = modifier) {
        // Chart title row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Live Packet Flow",
                color = Color(0xFFE6EDF3),
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp)
            // Live indicator
            val pulse = rememberInfiniteTransition(label = "pulse")
            val alpha by pulse.animateFloat(
                initialValue = 0.3f, targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    tween(800), RepeatMode.Reverse),
                label = "alpha"
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(6.dp)
                        .background(
                            Color(0xFFFF4444).copy(alpha = alpha),
                            CircleShape)
                )
                Spacer(Modifier.width(4.dp))
                Text("LIVE", color = Color(0xFFFF4444),
                    fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }

        // The Canvas Chart
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val w = size.width
            val h = size.height
            val stepX = w / (bucketCount - 1).toFloat()
            val padTop = 10f
            val padBottom = 20f
            val chartH = h - padTop - padBottom

            // Draw grid lines
            (0..4).forEach { i ->
                val y = padTop + (chartH / 4f) * i
                drawLine(
                    color = Color(0xFF30363D),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1f
                )
            }

            // Draw line for each protocol
            data class LineSpec(
                val color: Color,
                val values: List<Int>
            )

            val lines = listOf(
                LineSpec(Color(0xFF58A6FF),
                    dataPoints.map { it.tcp }),   // TCP — Blue
                LineSpec(Color(0xFFFFB300),
                    dataPoints.map { it.udp }),   // UDP — Amber
                LineSpec(Color(0xFFBC8CFF),
                    dataPoints.map { it.dns }),   // DNS — Purple
                LineSpec(Color(0xFF00FF88),
                    dataPoints.map { it.http })   // HTTPS — Green
            )

            lines.forEach { line ->
                val path = Path()
                dataPoints.forEachIndexed { index, _ ->
                    val x = index * stepX
                    val rawY = line.values[index].toFloat() / maxVal
                    val y = padTop + chartH - (rawY * chartH * animProgress)

                    if (index == 0) path.moveTo(x, y)
                    else {
                        // Smooth curve using cubic bezier
                        val prevX = (index - 1) * stepX
                        val prevY = padTop + chartH -
                            (line.values[index - 1].toFloat() /
                                maxVal * chartH * animProgress)
                        path.cubicTo(
                            prevX + stepX / 2, prevY,
                            x - stepX / 2, y,
                            x, y
                        )
                    }
                }

                // Draw glow (thick, transparent)
                drawPath(
                    path = path,
                    color = line.color.copy(alpha = 0.15f),
                    style = Stroke(width = 6f)
                )
                // Draw line (thin, solid)
                drawPath(
                    path = path,
                    color = line.color,
                    style = Stroke(
                        width = 2f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // Draw dot at latest point
                val lastX = (bucketCount - 1) * stepX
                val lastY = padTop + chartH -
                    (line.values.last().toFloat() /
                        maxVal * chartH * animProgress)
                drawCircle(
                    color = line.color,
                    radius = 4f,
                    center = Offset(lastX, lastY)
                )
            }

            // X axis time labels
            drawContext.canvas.nativeCanvas.apply {
                val paint = android.graphics.Paint().apply {
                    color = android.graphics.Color.parseColor("#8B949E")
                    textSize = 20f
                    textAlign = android.graphics.Paint.Align.CENTER
                }
                drawText("30s ago", 0f, h, paint)
                drawText("15s ago", w / 2, h, paint)
                drawText("Now", w, h, paint)
            }
        }

        Spacer(Modifier.height(8.dp))

        // Legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            listOf(
                Pair(Color(0xFF58A6FF), "TCP"),
                Pair(Color(0xFFFFB300), "UDP"),
                Pair(Color(0xFFBC8CFF), "DNS"),
                Pair(Color(0xFF00FF88), "HTTPS")
            ).forEach { (color, label) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .width(16.dp)
                            .height(2.dp)
                            .background(color)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(label, color = color,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}
