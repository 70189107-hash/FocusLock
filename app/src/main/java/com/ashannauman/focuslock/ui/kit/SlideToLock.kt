package com.ashannauman.focuslock.ui.kit

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.ashannauman.focuslock.ui.LocalAppExtras
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Drag the open padlock across; it snaps shut at the end and [onLocked] runs.
 * [onProgress] reports the travel, so the orb above can fill along with it.
 */
@Composable
fun SlideToLock(
    label: String,
    description: String,
    onProgress: (Float) -> Unit,
    onLocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    // Plain state, not an Animatable: a late drag event must never be able to cancel the ending.
    var offset by remember { mutableFloatStateOf(0f) }
    var busy by remember { mutableStateOf(false) }
    val locked by rememberUpdatedState(onLocked)
    val report by rememberUpdatedState(onProgress)
    val loop by rememberLoop(2600)
    val extras = LocalAppExtras.current
    var travel by remember { mutableFloatStateOf(0f) }
    val progress = { if (travel > 0f) (offset / travel).coerceIn(0f, 1f) else 0f }
    val flick = with(LocalDensity.current) { 600.dp.toPx() }
    val thumb = with(LocalDensity.current) { 72.dp.toPx() }

    // The whole bar listens, so the finger need not land exactly on the padlock.
    Box(
        modifier
            .fillMaxWidth()
            .height(72.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = description
                onClick { locked(); true }
            }
            .onSizeChanged { travel = (it.width - thumb).coerceAtLeast(0f) }
            .draggable(
                rememberDraggableState { delta ->
                    if (!busy) {
                        val before = progress()
                        offset = (offset + delta).coerceIn(0f, travel)
                        val now = progress()
                        if ((before * 12).toInt() != (now * 12).toInt()) view.tick()
                    }
                },
                Orientation.Horizontal,
                onDragStopped = { velocity ->
                    if (!busy) scope.launch {
                        busy = true
                        try {
                            if (progress() > 0.65f || (progress() > 0.25f && velocity > flick)) {
                                animate(offset, travel, animationSpec = tween(160)) { x, _ -> offset = x }
                                view.confirm()
                                locked()
                                delay(900)
                            }
                            animate(offset, 0f, animationSpec = settle()) { x, _ -> offset = x }
                        } finally {
                            busy = false
                        }
                    }
                }
            )
    ) {
        LaunchedEffect(Unit) { snapshotFlow { progress() }.collect { report(it) } }

        val ink = MaterialTheme.colorScheme.onSurfaceVariant
        val bright = MaterialTheme.colorScheme.onSurface
        Text(
            label,
            Modifier
                .align(Alignment.Center)
                .padding(start = 40.dp)
                .graphicsLayer {
                    alpha = (1f - progress() * 2.2f).coerceIn(0f, 1f)
                    translationX = progress() * 48.dp.toPx()
                },
            style = MaterialTheme.typography.titleMedium.copy(
                // A glint that runs the way the finger should.
                brush = Brush.linearGradient(
                    0f to ink, 0.5f to bright, 1f to ink,
                    start = Offset(-160f + loop * 620f, 0f),
                    end = Offset(-20f + loop * 620f, 0f)
                )
            )
        )

        val warm = extras.warm
        val rest = MaterialTheme.colorScheme.primary
        val onRest = MaterialTheme.colorScheme.onPrimary
        // The trail the thumb leaves behind.
        Canvas(Modifier.fillMaxSize()) {
            val p = progress()
            if (p > 0.01f) {
                drawRoundRect(
                    lerp(rest, warm.deep, p),
                    size = Size(offset + size.height, size.height),
                    cornerRadius = CornerRadius(size.height / 2),
                    alpha = 0.16f + 0.5f * p
                )
            }
        }
        Canvas(
            Modifier
                .offset { IntOffset(offset.roundToInt(), 0) }
                .padding(6.dp)
                .size(60.dp)
        ) {
            val p = progress()
            drawCircle(lerp(rest, warm.deep, p))
            val unit = size.width / 24f * 0.62f
            translate(size.width / 2 - 12 * unit, size.height / 2 - 12 * unit) {
                padlock(unit, p, lerp(onRest, Color.White, p))
            }
        }
    }
}

/** A padlock on a 24-unit grid; [closed] runs from 0 (shackle swung open) to 1 (shut). */
fun DrawScope.padlock(unit: Float, closed: Float, color: Color) {
    val open = 1f - ((closed - 0.35f) / 0.65f).coerceIn(0f, 1f)
    val shackle = Path().apply {
        moveTo(7.6f * unit, 11.5f * unit)
        lineTo(7.6f * unit, 7.6f * unit)
        cubicTo(7.6f * unit, 1.9f * unit, 16.4f * unit, 1.9f * unit, 16.4f * unit, 7.6f * unit)
        lineTo(16.4f * unit, (11.5f - 1.6f * open) * unit)
    }
    rotate(-22f * open, Offset(7.6f * unit, 10.5f * unit)) {
        translate(0f, -1.1f * open * unit) {
            drawPath(shackle, color, style = strokeOf(2.3f * unit))
        }
    }
    drawRoundRect(
        color,
        Offset(4.4f * unit, 10.4f * unit),
        Size(15.2f * unit, 11.2f * unit),
        CornerRadius(3.4f * unit)
    )
}
