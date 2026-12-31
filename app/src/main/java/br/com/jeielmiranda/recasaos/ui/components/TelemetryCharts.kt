package br.com.jeielmiranda.recasaos.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import br.com.jeielmiranda.recasaos.R
import br.com.jeielmiranda.recasaos.ui.theme.AmberWarning
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteBorder
import br.com.jeielmiranda.recasaos.ui.theme.RoseError
import br.com.jeielmiranda.recasaos.ui.theme.TextSecondary
import br.com.jeielmiranda.recasaos.ui.theme.TextTertiary
import br.com.jeielmiranda.recasaos.util.Formatters

@Composable
fun MetricTelemetryCard(
    title: String,
    valuePercent: Double,
    subtitle: String?,
    icon: ImageVector,
    accentColor: Color,
    history: List<Float>,
    modifier: Modifier = Modifier
) {
    val dynamicColor = when {
        valuePercent >= 90.0 -> RoseError
        valuePercent >= 78.0 -> AmberWarning
        else -> accentColor
    }
    val animatedPercent by animateFloatAsState(
        targetValue = valuePercent.toFloat().coerceIn(0f, 100f),
        animationSpec = tween(durationMillis = 450),
        label = "metric_anim"
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, GraphiteBorder),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularGauge(
                    progress = animatedPercent / 100f,
                    color = dynamicColor,
                    icon = icon,
                    modifier = Modifier.size(54.dp)
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Text(
                        text = Formatters.formatPercent(animatedPercent.toDouble()),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            TelemetrySparkline(
                points = history,
                lineColor = dynamicColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (history.size > 1) {
                        stringResource(R.string.metric_samples_fmt, history.size)
                    } else {
                        stringResource(R.string.metric_waiting_history)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
                Text(
                    text = "0% – 100%",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
            }
        }
    }
}

@Composable
private fun CircularGauge(
    progress: Float,
    color: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 5.5.dp.toPx()
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun TelemetrySparkline(
    points: List<Float>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    val gridColor = GraphiteBorder.copy(alpha = 0.5f)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Linhas horizontais de referência (25%, 50%, 75%)
        listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
            val y = h * frac
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1f
            )
        }

        if (points.isEmpty()) return@Canvas

        val effectivePoints = if (points.size == 1) listOf(points.first(), points.first()) else points
        val stepX = w / (effectivePoints.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()

        effectivePoints.forEachIndexed { index, rawVal ->
            val x = index * stepX
            val normalized = (rawVal / 100f).coerceIn(0f, 1f)
            val y = h - (normalized * (h - 6f)) - 3f
            if (index == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo((effectivePoints.size - 1) * stepX, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent),
                startY = 0f,
                endY = h
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Ponto mais recente destacado
        val lastNorm = (effectivePoints.last() / 100f).coerceIn(0f, 1f)
        val lastX = (effectivePoints.size - 1) * stepX
        val lastY = h - (lastNorm * (h - 6f)) - 3f
        drawCircle(color = lineColor.copy(alpha = 0.28f), radius = 6.dp.toPx(), center = Offset(lastX, lastY))
        drawCircle(color = lineColor, radius = 3.dp.toPx(), center = Offset(lastX, lastY))
    }
}
