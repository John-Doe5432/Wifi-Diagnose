package de.example.wifidiagnose.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import de.example.wifidiagnose.data.SIGNAL_HISTORY_SIZE

/**
 * Liniendiagramm der Signalstärke. Oben = stark (-30 dBm), unten = schwach (-100 dBm).
 * Neueste Messung rechts; fehlende Messungen (null) erzeugen eine Lücke.
 */
@Composable
fun SignalChart(samples: List<Int?>, lineColor: Color, modifier: Modifier = Modifier) {
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(140.dp)
    ) {
        val maxDbm = -30f
        val minDbm = -100f
        val range = maxDbm - minDbm

        for (level in listOf(-40f, -60f, -80f)) {
            val y = size.height * (maxDbm - level) / range
            drawLine(
                color = grid,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
            )
        }

        if (samples.size < 2) return@Canvas

        val step = size.width / (SIGNAL_HISTORY_SIZE - 1)
        val startX = (SIGNAL_HISTORY_SIZE - samples.size) * step
        val path = Path()
        var penDown = false

        samples.forEachIndexed { index, value ->
            if (value == null) {
                penDown = false
                return@forEachIndexed
            }
            val x = startX + index * step
            val y = size.height * (maxDbm - value.coerceIn(-100, -30).toFloat()) / range
            if (penDown) {
                path.lineTo(x, y)
            } else {
                path.moveTo(x, y)
                penDown = true
            }
        }

        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
