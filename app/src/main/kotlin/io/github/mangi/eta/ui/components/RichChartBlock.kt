package io.github.mangi.eta.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal data class ChartSpec(
    val type: String,
    val title: String?,
    val labels: List<String>,
    val values: List<Float>,
)

/** 解析整条消息就是 ```chart {json}``` 的情况。 */
internal fun parseChartSpec(content: String): ChartSpec? {
    val trimmed = content.trim()
    if (!trimmed.startsWith("```chart")) return null
    val start = trimmed.indexOf('{')
    val end = trimmed.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    return runCatching {
        val o = JSONObject(trimmed.substring(start, end + 1))
        val labels = o.optJSONArray("labels")?.let { a -> List(a.length()) { a.optString(it) } }.orEmpty()
        val values = o.optJSONArray("values")?.let { a -> List(a.length()) { a.optDouble(it, 0.0).toFloat() } }.orEmpty()
        if (values.isEmpty()) return null
        ChartSpec(
            type = o.optString("type", "bar").lowercase(),
            title = o.optString("title").takeIf { it.isNotBlank() },
            labels = labels,
            values = values,
        )
    }.getOrNull()
}

private val ChartPalette = listOf(
    Color(0xFF5B8DEF), Color(0xFF8E7CF3), Color(0xFF63C7B2),
    Color(0xFFF2A65A), Color(0xFFE06C9F), Color(0xFF6FB1FC),
)

@Composable
internal fun RichChartBlock(spec: ChartSpec, modifier: Modifier = Modifier) {
    val scheme = MiuixTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(scheme.surfaceContainerHigh)
            .padding(14.dp),
    ) {
        spec.title?.let {
            Text(
                text = it,
                style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
        }
        val grid = scheme.onSurface.copy(alpha = 0.12f)
        val primary = scheme.primary
        Canvas(modifier = Modifier.fillMaxWidth().height(180.dp)) {
            val w = size.width
            val h = size.height
            when (spec.type) {
                "pie", "donut" -> {
                    val total = spec.values.sum().takeIf { it > 0f } ?: 1f
                    val diameter = minOf(w, h) * 0.86f
                    val topLeft = Offset((w - diameter) / 2f, (h - diameter) / 2f)
                    var startAngle = -90f
                    spec.values.forEachIndexed { i, v ->
                        val sweep = v / total * 360f
                        drawArc(
                            color = ChartPalette[i % ChartPalette.size],
                            startAngle = startAngle,
                            sweepAngle = sweep - 1.2f,
                            useCenter = spec.type == "pie",
                            topLeft = topLeft,
                            size = Size(diameter, diameter),
                        )
                        startAngle += sweep
                    }
                    if (spec.type == "donut") {
                        drawCircle(color = scheme.surfaceContainerHigh, radius = diameter * 0.30f, center = center)
                    }
                }
                else -> {
                    val maxV = spec.values.maxOrNull()?.takeIf { it > 0f } ?: 1f
                    val padBottom = 10f
                    val usableH = h - padBottom
                    // 网格线
                    for (g in 0..4) {
                        val y = usableH * g / 4f
                        drawLine(grid, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                    }
                    if (spec.type == "line") {
                        val step = if (spec.values.size > 1) w / (spec.values.size - 1) else w
                        val pts = spec.values.mapIndexed { i, v ->
                            Offset(i * step, usableH * (1f - v / maxV))
                        }
                        val path = Path().apply {
                            moveTo(pts.first().x, pts.first().y)
                            pts.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        drawPath(path, color = primary, style = Stroke(width = 4f, cap = StrokeCap.Round))
                        pts.forEach { drawCircle(primary, radius = 5f, center = it) }
                    } else {
                        val gap = w / (spec.values.size * 5f)
                        val barW = (w - gap * (spec.values.size + 1)) / spec.values.size
                        spec.values.forEachIndexed { i, v ->
                            val left = gap + i * (barW + gap)
                            val bh = usableH * (v / maxV)
                            drawRoundRect(
                                color = ChartPalette[i % ChartPalette.size],
                                topLeft = Offset(left, usableH - bh),
                                size = Size(barW, bh),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f),
                            )
                        }
                    }
                }
            }
        }
        if (spec.labels.isNotEmpty() && spec.type != "pie" && spec.type != "donut") {
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                spec.labels.take(12).forEach { label ->
                    Text(
                        text = label,
                        style = MiuixTheme.textStyles.footnote2.copy(fontSize = 10.sp),
                        color = scheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
