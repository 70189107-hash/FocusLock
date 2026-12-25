package com.ashannauman.focuslock.ui.kit

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ashannauman.focuslock.ui.LocalAppExtras
import com.ashannauman.focuslock.ui.tabular
import java.time.LocalTime
import kotlin.math.ceil

/** Rounds the top of the scale to whole, easily halved amounts of time. */
private fun niceTop(minutes: Float): Float {
    val steps = floatArrayOf(4f, 10f, 20f, 30f, 60f, 120f, 180f, 240f, 360f, 480f, 600f, 720f, 960f, 1200f, 1440f)
    return steps.firstOrNull { it >= minutes } ?: (ceil(minutes / 240f) * 240f)
}

/**
 * Minutes per day (or week). Bars grow in one after another; tapping one selects it,
 * shows its value and quiets the rest. [line] draws a dashed reference, such as an average.
 */
@Composable
fun MinuteBars(
    values: List<Float>,
    labels: List<String>,
    format: (Int) -> String,
    modifier: Modifier = Modifier,
    selected: Int? = null,
    onSelect: ((Int) -> Unit)? = null,
    line: Pair<String, Float>? = null,
    height: Dp = 210.dp
) {
    val color = LocalAppExtras.current.chart
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val grid = MaterialTheme.colorScheme.outlineVariant
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val small = MaterialTheme.typography.labelSmall.tabular
    val strong = MaterialTheme.typography.labelMedium.tabular
    val measurer = rememberTextMeasurer()
    val view = LocalView.current

    val top = remember(values, line) { niceTop(maxOf(values.maxOrNull() ?: 0f, line?.second ?: 0f, 1f)) }
    val scaleTop by animateFloatAsState(top, tween(600, easing = Glide), label = "scale")
    val tallest = values.indices.maxByOrNull { values[it] }?.takeIf { values[it] > 0f }
    val bars = values.mapIndexed { i, value ->
        key(i) {
            val bar = remember { Animatable(0f) }
            val first = remember { mutableStateOf(true) }
            LaunchedEffect(value) {
                val wait = if (first.value) 140 + i * 60 else i * 24
                first.value = false
                bar.animateTo(value, tween(720, delayMillis = wait, easing = Glide))
            }
            val dim = animateFloatAsState(if (selected == null || selected == i) 1f else 0.32f, label = "dim")
            bar to dim
        }
    }

    BoxWithConstraints(modifier.fillMaxWidth().height(height)) {
        val axis = with(androidx.compose.ui.platform.LocalDensity.current) {
            (maxOf(
                measurer.measure(format(top.toInt()), small).size.width,
                measurer.measure(format((top / 2).toInt()), small).size.width
            )).toDp() + 10.dp
        }
        Canvas(Modifier.fillMaxSize()) {
            val plotW = size.width - axis.toPx()
            val y0 = size.height - 26.dp.toPx()
            val yTop = 26.dp.toPx()
            fun y(v: Float) = y0 - (y0 - yTop) * (v / scaleTop).coerceIn(0f, 1.1f)

            for (step in listOf(0f, 0.5f, 1f)) {
                val v = top * step
                drawLine(grid, Offset(0f, y(v)), Offset(plotW, y(v)), 1.dp.toPx())
                if (step > 0f) {
                    val text = measurer.measure(format(v.toInt()), small)
                    drawText(text, muted, Offset(size.width - text.size.width, y(v) - text.size.height / 2f))
                }
            }

            val slot = plotW / values.size.coerceAtLeast(1)
            val w = minOf(24.dp.toPx(), slot - 6.dp.toPx())
            bars.forEachIndexed { i, (bar, dim) ->
                val x = slot * i + (slot - w) / 2
                val v = bar.value
                if (v > 0f) {
                    val yv = minOf(y(v), y0 - 3.dp.toPx())
                    val r = CornerRadius(minOf(4.dp.toPx(), (y0 - yv) / 2))
                    val shape = Path().apply { addRoundRect(RoundRect(Rect(x, yv, x + w, y0), topLeft = r, topRight = r)) }
                    if (dim.value < 1f) drawPath(shape, surface)
                    drawPath(shape, color, alpha = dim.value)
                }
                val on = selected == i
                val label = measurer.measure(
                    labels.getOrElse(i) { "" }, if (on) strong else small,
                    overflow = TextOverflow.Clip, maxLines = 1
                )
                drawText(
                    label, if (on) ink else muted,
                    Offset(slot * i + (slot - label.size.width) / 2, y0 + 8.dp.toPx())
                )
                if (on || (selected == null && i == tallest && line == null)) {
                    val text = measurer.measure(format(values[i].toInt()), strong)
                    val tx = (slot * i + (slot - text.size.width) / 2).coerceIn(0f, (plotW - text.size.width).coerceAtLeast(0f))
                    val ty = y(v) - text.size.height - 5.dp.toPx()
                    drawRect(
                        surface, Offset(tx - 3.dp.toPx(), ty),
                        Size(text.size.width + 6.dp.toPx(), text.size.height.toFloat())
                    )
                    drawText(text, ink, Offset(tx, ty))
                }
            }

            if (line != null && line.second > 0f) {
                val yl = y(line.second)
                drawLine(
                    ink, Offset(0f, yl), Offset(plotW, yl), 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())), alpha = 0.75f
                )
                val text = measurer.measure("${line.first} ${format(line.second.toInt())}", small)
                val above = yl - text.size.height - 4.dp.toPx()
                drawRect(
                    surface, Offset(0f, above),
                    Size(text.size.width + 6.dp.toPx(), text.size.height.toFloat()), alpha = 0.9f
                )
                drawText(text, ink, Offset(0f, above))
            }
        }
        // Whole-column targets, which also read the numbers out to TalkBack.
        Row(Modifier.fillMaxSize().padding(end = axis)) {
            values.forEachIndexed { i, value ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(
                            if (onSelect != null) Modifier.selectable(
                                selected == i, remember { MutableInteractionSource() }, null
                            ) {
                                view.tick()
                                onSelect(i)
                            } else Modifier
                        )
                        .semantics { contentDescription = "${labels.getOrElse(i) { "" }}, ${format(value.toInt())}" }
                )
            }
        }
    }
}

/** A day from midnight to midnight, the stretch a routine covers, and where we are now. */
@Composable
fun DayBand(start: LocalTime, end: LocalTime, active: Boolean, modifier: Modifier = Modifier) {
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) { reveal.animateTo(1f, tween(800, delayMillis = 180, easing = Glide)) }
    val from by animateFloatAsState(start.toSecondOfDay() / 86_400f, settle(), label = "from")
    val to by animateFloatAsState(end.toSecondOfDay() / 86_400f, settle(), label = "to")
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val fill = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val now = MaterialTheme.colorScheme.onSurface
    val paper = MaterialTheme.colorScheme.surfaceContainer
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val small = MaterialTheme.typography.labelSmall.tabular
    val measurer = rememberTextMeasurer()
    val time = remember { LocalTime.now().toSecondOfDay() / 86_400f }

    Canvas(modifier.fillMaxWidth().height(36.dp)) {
        val h = 10.dp.toPx()
        val y = 4.dp.toPx()
        val r = CornerRadius(h / 2)
        drawRoundRect(track, Offset(0f, y), Size(size.width, h), r)
        fun band(a: Float, b: Float) {
            val width = (b - a) * size.width * reveal.value
            if (width > 0f) drawRoundRect(fill, Offset(a * size.width, y), Size(maxOf(width, h), h), r)
        }
        if (to > from) band(from, to) else {
            band(from, 1f)
            band(0f, to)
        }
        val x = time * size.width
        drawRoundRect(paper, Offset(x - 3.5.dp.toPx(), 0f), Size(7.dp.toPx(), h + y * 2), CornerRadius(4.dp.toPx()))
        drawRoundRect(now, Offset(x - 1.5.dp.toPx(), 0f), Size(3.dp.toPx(), h + y * 2), CornerRadius(2.dp.toPx()))
        listOf("0", "6", "12", "18", "24").forEachIndexed { i, hour ->
            val text = measurer.measure(hour, small)
            val tx = (size.width * i / 4f - text.size.width / 2f).coerceIn(0f, size.width - text.size.width)
            drawText(text, muted, Offset(tx, y * 2 + h + 3.dp.toPx()))
        }
    }
}
