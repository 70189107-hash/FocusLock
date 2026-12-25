package com.ashannauman.focuslock.ui.kit

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ashannauman.focuslock.R
import com.ashannauman.focuslock.ui.LocalAppExtras
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

const val MAX_DIAL_MINUTES = 12 * 60 + 59

fun shortDuration(context: android.content.Context, minutes: Int): String = when {
    minutes < 60 -> context.getString(R.string.minutes_short_format, minutes)
    minutes % 60 == 0 -> context.getString(R.string.hours_short_format, minutes / 60)
    else -> context.getString(R.string.hour_min_short_suffix, minutes / 60, minutes % 60)
}

/**
 * Sixty minutes to a turn. Drag around the ring to set the time; keep going past the top
 * to add hours. The buttons underneath step one minute, or run while held.
 */
@Composable
fun DurationDial(
    minutes: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    color: Color = LocalAppExtras.current.warm.top
) {
    val context = LocalContext.current
    val view = LocalView.current
    val current by rememberUpdatedState(minutes)
    val change by rememberUpdatedState(onChange)
    val shown by animateFloatAsState(minutes.toFloat(), settle(), label = "dial")
    var held by remember { mutableStateOf(false) }
    val grip by animateFloatAsState(if (held) 1f else 0f, playful(), label = "grip")
    val description = stringResource(R.string.minutes)

    val ink = MaterialTheme.colorScheme.onSurface
    val faint = MaterialTheme.colorScheme.outline
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val knob = MaterialTheme.colorScheme.surfaceBright

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .widthIn(max = 300.dp)
                .fillMaxWidth(0.78f)
                .aspectRatio(1f),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .semantics {
                        contentDescription = description
                        stateDescription = shortDuration(context, minutes)
                        progressBarRangeInfo = ProgressBarRangeInfo(minutes.toFloat(), 0f..MAX_DIAL_MINUTES.toFloat())
                        setProgress {
                            change(it.roundToInt().coerceIn(0, MAX_DIAL_MINUTES))
                            true
                        }
                    }
                    .pointerInput(Unit) {
                        var angle = 0f
                        var exact = 0f
                        var tracking = false
                        fun angleAt(p: Offset) = atan2(p.y - size.height / 2f, p.x - size.width / 2f)
                        detectDragGestures(
                            onDragStart = { p ->
                                // Only the ring turns the dial, so the page still scrolls elsewhere.
                                tracking = hypot(p.x - size.width / 2f, p.y - size.height / 2f) > size.width * 0.27f
                                angle = angleAt(p)
                                exact = current.toFloat()
                                held = tracking
                            },
                            onDragEnd = { held = false },
                            onDragCancel = { held = false }
                        ) { input, _ ->
                            if (!tracking) return@detectDragGestures
                            input.consume()
                            var delta = angleAt(input.position) - angle
                            if (delta > PI) delta -= (2 * PI).toFloat()
                            if (delta < -PI) delta += (2 * PI).toFloat()
                            angle += delta
                            exact = (exact + delta / (2 * PI).toFloat() * 60f).coerceIn(0f, MAX_DIAL_MINUTES.toFloat())
                            val next = exact.roundToInt()
                            if (next != current) {
                                view.tick()
                                change(next)
                            }
                        }
                    }
            ) {
                val ring = 22.dp.toPx()
                val radius = size.minDimension / 2 - ring / 2 - 6.dp.toPx()
                val sweep = shown / 60f * 360f
                val turn = sweep % 360f

                // Minute marks inside the ring; the ones already passed are lit.
                for (i in 0 until 60) {
                    val a = (i * 6f - 90f) * PI.toFloat() / 180f
                    val major = i % 5 == 0
                    val outer = radius - ring / 2 - 10.dp.toPx()
                    val inner = outer - (if (major) 9.dp else 4.dp).toPx()
                    val lit = sweep >= 360f || i * 6f <= turn && shown > 0.2f
                    drawLine(
                        if (lit) color else faint,
                        center + Offset(cos(a) * inner, sin(a) * inner),
                        center + Offset(cos(a) * outer, sin(a) * outer),
                        (if (major) 2.dp else 1.5.dp).toPx(),
                        alpha = if (lit) 1f else if (major) 0.8f else 0.45f,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                }

                val box = Size(radius * 2, radius * 2)
                val at = Offset(center.x - radius, center.y - radius)
                drawCircle(track, radius, style = strokeOf(ring))
                if (sweep >= 360f) drawCircle(color, radius, style = strokeOf(ring), alpha = 0.42f)
                if (turn > 0.1f) drawArc(color, -90f, turn, false, at, box, style = strokeOf(ring))

                val a = (turn - 90f) * PI.toFloat() / 180f
                val spot = center + Offset(cos(a) * radius, sin(a) * radius)
                val r = ring / 2 + (3.dp.toPx() + 5.dp.toPx() * grip)
                drawCircle(Color.Black, r + 2.dp.toPx(), spot + Offset(0f, 2.dp.toPx()), alpha = 0.10f)
                drawCircle(knob, r, spot)
                drawCircle(color, r * 0.42f, spot)
            }
            RollingText(
                shortDuration(context, minutes),
                MaterialTheme.typography.displayMedium,
                Modifier.graphicsLayer {
                    val s = (if (minutes >= 600) 0.72f else if (minutes > 60 && minutes % 60 != 0) 0.84f else 1f) + 0.04f * grip
                    scaleX = s
                    scaleY = s
                },
                color = ink
            )
        }
        Row(
            Modifier.padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            StepButton(false, stringResource(R.string.decrease_minutes), minutes > 0, { change((current - 1).coerceAtLeast(0)) }, size = 52.dp)
            StepButton(true, stringResource(R.string.increase_minutes), minutes < MAX_DIAL_MINUTES, { change((current + 1).coerceAtMost(MAX_DIAL_MINUTES)) }, size = 52.dp)
        }
    }
}
