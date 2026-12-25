package com.ashannauman.focuslock.ui.kit

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.*
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Decelerates hard at the end: things arrive, they do not bounce around. */
val Glide: Easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

fun <T> settle(): SpringSpec<T> = spring(dampingRatio = 0.82f, stiffness = 380f)
fun <T> playful(): SpringSpec<T> = spring(dampingRatio = 0.6f, stiffness = 420f)

/** Runs a screen's opening once. Items that scroll in later, or on return, are simply there. */
class Entrance(alreadyPlayed: Boolean) {
    private val openedAt = SystemClock.uptimeMillis()
    private val played = alreadyPlayed
    val isOpening: Boolean get() = !played && SystemClock.uptimeMillis() - openedAt < WINDOW_MS

    companion object {
        const val WINDOW_MS = 700L
    }
}

val LocalEntrance = staticCompositionLocalOf { Entrance(alreadyPlayed = true) }

@Composable
fun EntranceScope(content: @Composable () -> Unit) {
    var played by rememberSaveable { mutableStateOf(false) }
    val entrance = remember { Entrance(played) }
    LaunchedEffect(Unit) {
        delay(Entrance.WINDOW_MS)
        played = true
    }
    CompositionLocalProvider(LocalEntrance provides entrance, content = content)
}

/** Lifts and fades an item into place, each [index] a beat after the one before. */
fun Modifier.riseIn(index: Int): Modifier = composed {
    val entrance = LocalEntrance.current
    val animate = remember { entrance.isOpening }
    val progress = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (animate) {
            progress.animateTo(
                1f,
                tween(620, delayMillis = index.coerceAtMost(9) * 55, easing = Glide)
            )
        }
    }
    graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = (1f - progress.value) * 36.dp.toPx()
    }
}

/** Clickable that gives slightly under the finger. */
fun Modifier.press(
    shape: Shape = RoundedCornerShape(24.dp),
    enabled: Boolean = true,
    role: Role? = Role.Button,
    label: String? = null,
    depth: Float = 0.965f,
    onClick: () -> Unit
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) depth else 1f, playful(), label = "press")
    graphicsLayer { scaleX = scale; scaleY = scale }
        .clip(shape)
        .clickable(
            interactionSource = source,
            indication = LocalIndication.current,
            enabled = enabled,
            role = role,
            onClickLabel = label,
            onClick = onClick
        )
}

/**
 * A loop from 0 to 1 for motion that never ends. It moves about 30 times a second rather than at the
 * screen's full rate, which these slow movements do not need, and stands still in battery saver or
 * when the phone's "remove animations" setting is on.
 */
@Composable
fun rememberLoop(periodMs: Int): State<Float> {
    val value = remember { mutableFloatStateOf(0f) }
    val saving = isBatterySaverOn()
    LaunchedEffect(periodMs, saving) {
        if (saving) return@LaunchedEffect
        var last = -1L
        while (true) {
            if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) {
                delay(1000)
                continue
            }
            withFrameMillis { now ->
                // Capped, so coming back to the app does not make things jump.
                val passed = if (last < 0) 0L else (now - last).coerceAtMost(100L)
                value.floatValue = (value.floatValue + passed.toFloat() / periodMs) % 1f
                last = now
            }
            delay(LOOP_REST_MS)
        }
    }
    return value
}

private const val LOOP_REST_MS = 26L

@Composable
private fun isBatterySaverOn(): Boolean {
    val context = LocalContext.current
    val power = remember(context) { context.getSystemService(PowerManager::class.java) }
    var on by remember { mutableStateOf(power.isPowerSaveMode) }
    DisposableEffect(context) {
        val receiver = object: BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                on = power.isPowerSaveMode
            }
        }
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose { context.unregisterReceiver(receiver) }
    }
    return on
}

/** Counts up from zero the first time a value appears, then moves between values. */
@Composable
fun animatedLong(target: Long, durationMs: Int = 900): State<Long> {
    val progress = remember { Animatable(0f) }
    var from by remember { mutableLongStateOf(0L) }
    var to by remember { mutableLongStateOf(0L) }
    LaunchedEffect(target) {
        from = from + ((to - from) * progress.value).toLong()
        to = target
        progress.snapTo(0f)
        launch { progress.animateTo(1f, tween(durationMs, easing = Glide)) }
    }
    return remember { derivedStateOf { from + ((to - from) * progress.value.toDouble()).toLong() } }
}

fun View.tick() {
    performHapticFeedback(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
}

fun View.confirm() {
    performHapticFeedback(HapticFeedbackConstants.CONFIRM)
}
