package com.example.omniagent.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.omniagent.data.model.TelemetrySample
import com.example.ui.theme.*
import java.util.Locale

/**
 * Pure Jetpack Compose Canvas telemetry chart visualizing live Snapdragon thermal °C history
 * (with 42°C throttle threshold), available RAM %, and cumulative task/IPC throughput bars.
 */
@Composable
fun LiveTelemetryChartCard(
    samples: List<TelemetrySample>,
    onExportCsv: (() -> Unit)? = null,
    onExportJson: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val latest = samples.lastOrNull()
    val chartDesc = if (latest != null) {
        "Live telemetry chart: ${String.format(Locale.US, "%.1f", latest.tempC)} degrees Celsius, ${latest.availRamPct.toInt()} percent RAM free, ${samples.size} samples"
    } else {
        "Live telemetry chart awaiting samples"
    }

    val amberColor = HiveAmberPrimary
    val cyanColor = HiveCyanAccent
    val emeraldColor = HiveEmeraldGreen
    val dangerColor = HiveCrimsonRed
    val gridColor = HiveBorder

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = HiveSurfaceCard,
        border = BorderStroke(1.dp, HiveBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_telemetry_chart_card")
            .semantics { contentDescription = chartDesc }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "LIVE THERMAL & THROUGHPUT",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = HiveTextPrimary
                    )
                    Text(
                        text = "${samples.size} samples • 42°C throttle guard",
                        fontSize = 9.sp,
                        color = HiveTextMuted
                    )
                }
                if (latest != null) {
                    Text(
                        text = "${String.format(Locale.US, "%.1f", latest.tempC)}°C • ${latest.availRamPct.toInt()}% RAM",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = if (latest.tempC >= 42.0) dangerColor else amberColor
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(124.dp)
                    .background(HiveObsidian, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    if (w <= 0f || h <= 0f) return@Canvas

                    // Horizontal guide lines
                    for (i in 0..3) {
                        val y = h * (i / 3f)
                        drawLine(
                            color = gridColor.copy(alpha = 0.45f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1f
                        )
                    }

                    // 42.0°C thermal throttle threshold dashed line (range: 20°C..55°C)
                    val minTemp = 20f
                    val maxTemp = 55f
                    val throttleY = h * (1f - ((42f - minTemp) / (maxTemp - minTemp)).coerceIn(0f, 1f))
                    drawLine(
                        color = dangerColor.copy(alpha = 0.7f),
                        start = Offset(0f, throttleY),
                        end = Offset(w, throttleY),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )

                    if (samples.isEmpty()) return@Canvas

                    val count = samples.size
                    val stepX = if (count <= 1) 0f else w / (count - 1).toFloat()

                    // Throughput delta bars (emerald)
                    val maxDelta = samples.mapIndexed { idx, s ->
                        if (idx == 0) 1 else (s.tasksCompleted + s.eventsCount) - (samples[idx - 1].tasksCompleted + samples[idx - 1].eventsCount)
                    }.maxOfOrNull { it.coerceAtLeast(1) } ?: 1

                    val barWidth = (w / count.coerceAtLeast(8).toFloat() * 0.45f).coerceAtLeast(3f)
                    samples.forEachIndexed { idx, s ->
                        val delta = if (idx == 0) 0 else ((s.tasksCompleted + s.eventsCount) - (samples[idx - 1].tasksCompleted + samples[idx - 1].eventsCount)).coerceAtLeast(0)
                        if (delta > 0) {
                            val barH = (delta.toFloat() / maxDelta.toFloat()) * (h * 0.42f)
                            val cx = if (count <= 1) w / 2f else idx * stepX
                            drawRoundRect(
                                color = emeraldColor.copy(alpha = 0.35f),
                                topLeft = Offset((cx - barWidth / 2f).coerceIn(0f, w - barWidth), h - barH),
                                size = Size(barWidth, barH),
                                cornerRadius = CornerRadius(3f, 3f)
                            )
                        }
                    }

                    // RAM % line (cyan)
                    val ramPath = Path()
                    samples.forEachIndexed { idx, s ->
                        val x = if (count <= 1) w / 2f else idx * stepX
                        val y = h * (1f - (s.availRamPct.coerceIn(0f, 100f) / 100f))
                        if (idx == 0) ramPath.moveTo(x, y) else ramPath.lineTo(x, y)
                    }
                    if (count > 1) {
                        drawPath(
                            path = ramPath,
                            color = cyanColor.copy(alpha = 0.9f),
                            style = Stroke(width = 2.5f, cap = StrokeCap.Round)
                        )
                    }

                    // Thermal °C line + subtle gradient area (amber)
                    val tempPath = Path()
                    val tempFill = Path()
                    samples.forEachIndexed { idx, s ->
                        val x = if (count <= 1) w / 2f else idx * stepX
                        val norm = ((s.tempC.toFloat() - minTemp) / (maxTemp - minTemp)).coerceIn(0f, 1f)
                        val y = h * (1f - norm)
                        if (idx == 0) {
                            tempPath.moveTo(x, y)
                            tempFill.moveTo(x, h)
                            tempFill.lineTo(x, y)
                        } else {
                            tempPath.lineTo(x, y)
                            tempFill.lineTo(x, y)
                        }
                        if (idx == count - 1) {
                            tempFill.lineTo(x, h)
                            tempFill.close()
                        }
                    }

                    if (count > 1) {
                        drawPath(
                            path = tempFill,
                            brush = Brush.verticalGradient(
                                colors = listOf(amberColor.copy(alpha = 0.25f), Color.Transparent)
                            )
                        )
                        drawPath(
                            path = tempPath,
                            color = amberColor,
                            style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                        )
                    }

                    // Highlight latest reading dot
                    val lastSample = samples.last()
                    val lastX = if (count <= 1) w / 2f else w
                    val lastTempY = h * (1f - ((lastSample.tempC.toFloat() - minTemp) / (maxTemp - minTemp)).coerceIn(0f, 1f))
                    val lastRamY = h * (1f - (lastSample.availRamPct.coerceIn(0f, 100f) / 100f))
                    drawCircle(color = cyanColor, radius = 4.5f, center = Offset(lastX, lastRamY))
                    drawCircle(
                        color = if (lastSample.tempC >= 42.0) dangerColor else amberColor,
                        radius = 5.5f,
                        center = Offset(lastX, lastTempY)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendChip(color = amberColor, label = "Thermal °C")
                LegendChip(color = cyanColor, label = "Free RAM %")
                LegendChip(color = emeraldColor, label = "Throughput")
                LegendChip(color = dangerColor, label = "42°C Cap")
            }

            if (onExportCsv != null || onExportJson != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onExportCsv != null) {
                        androidx.compose.material3.OutlinedButton(
                            onClick = onExportCsv,
                            border = BorderStroke(1.dp, HiveCyanAccent.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_export_telemetry_csv")
                        ) {
                            Text(
                                text = "Export CSV",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = HiveCyanAccent
                            )
                        }
                    }
                    if (onExportJson != null) {
                        androidx.compose.material3.OutlinedButton(
                            onClick = onExportJson,
                            border = BorderStroke(1.dp, HiveAmberPrimary.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_export_telemetry_json")
                        ) {
                            Text(
                                text = "Export JSON",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = HiveAmberPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact thermal sparkline for the DeX live telemetry supporting pane.
 */
@Composable
fun CompactThermalSparkline(
    samples: List<TelemetrySample>,
    modifier: Modifier = Modifier
) {
    val lineColor = HiveAmberPrimary
    val dangerColor = HiveCrimsonRed
    val bgColor = HiveObsidian

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .background(bgColor, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .semantics { contentDescription = "Thermal history sparkline with ${samples.size} samples" }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val minTemp = 20f
            val maxTemp = 55f
            val throttleY = h * (1f - ((42f - minTemp) / (maxTemp - minTemp)).coerceIn(0f, 1f))
            drawLine(
                color = dangerColor.copy(alpha = 0.5f),
                start = Offset(0f, throttleY),
                end = Offset(w, throttleY),
                strokeWidth = 1.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )
            if (samples.size < 2) return@Canvas
            val stepX = w / (samples.size - 1).toFloat()
            val path = Path()
            samples.forEachIndexed { idx, s ->
                val x = idx * stepX
                val y = h * (1f - ((s.tempC.toFloat() - minTemp) / (maxTemp - minTemp)).coerceIn(0f, 1f))
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path = path, color = lineColor, style = Stroke(width = 2.5f, cap = StrokeCap.Round))
        }
    }
}

@Composable
private fun LegendChip(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(color, CircleShape)
        )
        Text(
            text = label,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            color = HiveTextSecondary
        )
    }
}
