package com.ashannauman.focuslock.ui.kit

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.ashannauman.focuslock.R
import com.ashannauman.focuslock.ui.tabular
import kotlinx.coroutines.*

// Buttons

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    container: Color = MaterialTheme.colorScheme.primary,
    content: Color = MaterialTheme.colorScheme.onPrimary
) {
    val fade by animateFloatAsState(if (enabled) 1f else 0.38f, label = "enabled")
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .alpha(fade)
            .press(CircleShape, enabled = enabled, onClick = onClick)
            .background(container)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(22.dp), tint = content)
            Spacer(Modifier.width(10.dp))
        }
        Text(text, style = MaterialTheme.typography.titleMedium, color = content)
    }
}

@Composable
fun QuietButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    color: Color = MaterialTheme.colorScheme.primary,
    enabled: Boolean = true
) {
    val fade by animateFloatAsState(if (enabled) 1f else 0.38f, label = "enabled")
    Row(
        modifier
            .heightIn(min = 48.dp)
            .alpha(fade)
            .press(CircleShape, enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp), tint = color)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

@Composable
fun RoundButton(
    icon: ImageVector,
    label: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    enabled: Boolean = true,
    container: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: Color = MaterialTheme.colorScheme.onSurface
) {
    val fade by animateFloatAsState(if (enabled) 1f else 0.32f, label = "enabled")
    Box(
        modifier
            .size(size)
            .alpha(fade)
            .press(CircleShape, enabled = enabled, depth = 0.88f, onClick = onClick)
            .background(container),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, Modifier.size(size * 0.46f), tint = content)
    }
}

/** Round button that keeps stepping, faster and faster, while held. */
@Composable
fun StepButton(
    increase: Boolean,
    label: String,
    enabled: Boolean,
    onStep: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val step by rememberUpdatedState(onStep)
    val isEnabled by rememberUpdatedState(enabled)
    val view = LocalView.current
    var held by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (held) 0.86f else 1f, playful(), label = "step")
    val fade by animateFloatAsState(if (enabled) 1f else 0.32f, label = "enabled")

    Box(
        modifier
            .size(size)
            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = fade }
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .semantics {
                role = Role.Button
                contentDescription = label
                if (!enabled) disabled()
                onClick { if (isEnabled) step(); true }
            }
            .pointerInput(Unit) {
                coroutineScope {
                    awaitEachGesture {
                        awaitFirstDown()
                        if (!isEnabled) return@awaitEachGesture
                        held = true
                        val repeat = this@coroutineScope.launch {
                            var wait = 340L
                            delay(420)
                            while (isActive && isEnabled) {
                                step()
                                view.tick()
                                delay(wait)
                                wait = (wait * 0.82f).toLong().coerceAtLeast(45L)
                            }
                        }
                        val startedAt = System.currentTimeMillis()
                        val up = waitForUpOrCancellation()
                        repeat.cancel()
                        held = false
                        if (up != null && System.currentTimeMillis() - startedAt < 420 && isEnabled) {
                            view.tick()
                            step()
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            if (increase) Icons.Rounded.Add else Icons.Rounded.Remove,
            null,
            Modifier.size(size * 0.46f),
            tint = MaterialTheme.colorScheme.onSurface
        )
    }
}

// Choices

/** One choice out of a few; the marker slides to the one picked. */
@Composable
fun Segmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val position by animateFloatAsState(selected.toFloat(), settle(), label = "segment")
    val marker = MaterialTheme.colorScheme.surfaceBright
    val view = LocalView.current
    Row(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(5.dp)
            .drawBehind {
                val w = size.width / options.size
                drawRoundRect(
                    marker,
                    Offset(position * w, 0f),
                    Size(w, size.height),
                    CornerRadius(size.height / 2)
                )
            }
            .selectableGroup()
    ) {
        options.forEachIndexed { index, option ->
            val on = index == selected
            val color by animateColorAsState(
                if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                label = "segmentText"
            )
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .selectable(on, role = Role.RadioButton) {
                        if (!on) {
                            view.tick()
                            onSelect(index)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    option,
                    Modifier.padding(horizontal = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = color,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun Choice(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val container by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "choice"
    )
    val content by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        label = "choiceText"
    )
    Box(
        modifier
            .heightIn(min = 44.dp)
            .press(CircleShape, role = null, depth = 0.93f, onClick = onClick)
            .background(container)
            .semantics { this.selected = selected; role = Role.RadioButton }
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge.tabular, color = content, maxLines = 1)
    }
}

// Grouped rows

/** Rounded surface holding a set of related rows. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(color),
        content = content
    )
}

/** Shape for one row of a long list that should read as a single panel. */
fun rowShape(index: Int, count: Int): RoundedCornerShape {
    val big = 26.dp
    val small = 5.dp
    val top = if (index == 0) big else small
    val bottom = if (index == count - 1) big else small
    return RoundedCornerShape(top, top, bottom, bottom)
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier
            .padding(start = 6.dp, top = 26.dp, bottom = 10.dp)
            .semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
fun RowText(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    subtitleLines: Int = 3
) {
    Column(modifier) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = titleColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = subtitleLines,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null
) {
    val view = LocalView.current
    Row(
        modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Switch) {
                view.tick()
                onChange(it)
            }
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(16.dp))
        }
        RowText(title, subtitle, Modifier.weight(1f))
        Spacer(Modifier.width(16.dp))
        Toggle(checked)
    }
}

/** Switch whose thumb stretches as it travels, like a drop pulled along. */
@Composable
fun Toggle(checked: Boolean, modifier: Modifier = Modifier) {
    val lead by animateFloatAsState(
        if (checked) 1f else 0f, spring(0.78f, 700f), label = "toggleLead"
    )
    val trail by animateFloatAsState(
        if (checked) 1f else 0f, spring(0.9f, 260f), label = "toggleTrail"
    )
    val track by animateColorAsState(
        if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
        label = "track"
    )
    val thumb by animateColorAsState(
        if (checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "thumb"
    )
    Canvas(modifier.size(52.dp, 32.dp)) {
        drawRoundRect(track, cornerRadius = CornerRadius(size.height / 2))
        val r = 9.dp.toPx() + 3.dp.toPx() * trail.coerceIn(0f, 1f)
        val from = size.height / 2
        val to = size.width - size.height / 2
        val a = from + (to - from) * lead
        val b = from + (to - from) * trail
        drawRoundRect(
            thumb,
            Offset(minOf(a, b) - r, size.height / 2 - r),
            Size(kotlin.math.abs(a - b) + r * 2, r * 2),
            CornerRadius(r)
        )
    }
}

@Composable
fun Tick(checked: Boolean, modifier: Modifier = Modifier) {
    val progress by animateFloatAsState(if (checked) 1f else 0f, settle(), label = "tick")
    val fill = MaterialTheme.colorScheme.primary
    val mark = MaterialTheme.colorScheme.onPrimary
    val ring = MaterialTheme.colorScheme.outline
    Canvas(modifier.size(26.dp)) {
        val p = progress.coerceIn(0f, 1f)
        drawCircle(ring, size.minDimension / 2 - 1.dp.toPx(), style = strokeOf(1.75.dp.toPx()), alpha = 1f - p)
        drawCircle(fill, size.minDimension / 2 * progress.coerceAtLeast(0f))
        if (p > 0f) {
            val path = Path().apply {
                moveTo(size.width * 0.29f, size.height * 0.52f)
                lineTo(size.width * 0.44f, size.height * 0.66f)
                lineTo(size.width * 0.72f, size.height * 0.36f)
            }
            val measure = PathMeasure().apply { setPath(path, false) }
            val drawn = Path()
            measure.getSegment(0f, measure.length * p, drawn)
            drawPath(drawn, mark, style = strokeOf(2.4.dp.toPx()))
        }
    }
}

internal fun strokeOf(width: Float, dash: PathEffect? = null) = androidx.compose.ui.graphics.drawscope.Stroke(
    width, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dash
)

@Composable
fun IconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    content: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(container),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, Modifier.size(size * 0.48f), tint = content) }
}

/** An installed app's icon, loaded off the main thread and faded in. */
@Composable
fun AppIcon(packageName: String, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.packageManager.getApplicationIcon(packageName).toBitmap(144, 144).asImageBitmap()
            }.getOrNull()
        }
    }
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        AnimatedVisibility(icon != null, enter = fadeIn(tween(220)), exit = ExitTransition.None) {
            icon?.let { Image(it, null, Modifier.fillMaxSize()) }
        }
    }
}

@Composable
fun rememberAppLabel(packageName: String): String {
    val context = LocalContext.current
    val label by produceState(packageName, packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val pm = context.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
            }.getOrDefault(packageName)
        }
    }
    return label
}

// Text input

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    PlainField(
        value, onChange, stringResource(R.string.search_apps), modifier,
        leading = { Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        trailing = {
            AnimatedVisibility(value.isNotEmpty(), enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                IconButton({ onChange("") }) {
                    Icon(
                        Icons.Rounded.Close,
                        stringResource(R.string.reset),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        shape = CircleShape
    )
}

@Composable
fun PlainField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    shape: Shape = RoundedCornerShape(20.dp)
) {
    TextField(
        value, onChange, modifier.fillMaxWidth(),
        enabled = enabled,
        placeholder = { Text(label) },
        leadingIcon = leading,
        trailingIcon = trailing,
        singleLine = true,
        shape = shape,
        textStyle = MaterialTheme.typography.bodyLarge,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        )
    )
}

// Numbers that roll

/** Each character rolls on its own, so only the digits that change move. */
@Composable
fun RollingText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    downwards: Boolean = false
) {
    Row(modifier.clearAndSetSemantics { contentDescription = text }) {
        text.forEachIndexed { index, char ->
            // Counted from the end, so "9:59" becoming "10:00" keeps its columns.
            key(text.length - index) {
                AnimatedContent(
                    char,
                    transitionSpec = {
                        val direction = if (downwards) -1 else 1
                        (slideInVertically(tween(420, easing = Glide)) { it / 2 * direction } + fadeIn(tween(260)))
                            .togetherWith(
                                slideOutVertically(tween(420, easing = Glide)) { -it / 2 * direction } + fadeOut(tween(160))
                            )
                            .using(SizeTransform(clip = false))
                    },
                    label = "digit"
                ) { Text(it.toString(), style = if (downwards) style.tabular else style, color = color, maxLines = 1, softWrap = false) }
            }
        }
    }
}

// Nothing here yet

@Composable
fun EmptyState(icon: ImageVector, title: String, text: String?, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 44.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val loop by rememberLoop(5200)
        val ripple = MaterialTheme.colorScheme.primary
        Box(
            Modifier
                .size(120.dp)
                .drawBehind {
                    for (i in 0..2) {
                        val p = (loop + i / 3f) % 1f
                        drawCircle(
                            ripple,
                            size.minDimension * (0.26f + 0.24f * p),
                            style = strokeOf(1.5.dp.toPx()),
                            alpha = 0.32f * (1f - p)
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) { IconBadge(icon, size = 60.dp) }
        Spacer(Modifier.height(14.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        if (text != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.widthIn(max = 320.dp)
            )
        }
    }
}

/** Placeholder rows that breathe while a list is being read. */
@Composable
fun LoadingRows(count: Int = 7, modifier: Modifier = Modifier) {
    val loop by rememberLoop(1600)
    val color = MaterialTheme.colorScheme.surfaceContainerHigh
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(count) { i ->
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(76.dp)
                    .clip(rowShape(i, count))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
            ) {
                val phase = kotlin.math.sin((loop - i * 0.09f) * 2f * Math.PI.toFloat())
                val a = 0.72f + 0.28f * phase
                val pad = 18.dp.toPx()
                val icon = 40.dp.toPx()
                drawRoundRect(color, Offset(pad, (size.height - icon) / 2), Size(icon, icon), CornerRadius(12.dp.toPx()), alpha = a)
                val x = pad + icon + 16.dp.toPx()
                drawRoundRect(color, Offset(x, 22.dp.toPx()), Size(size.width * (0.28f + 0.07f * (i % 3)), 12.dp.toPx()), CornerRadius(6.dp.toPx()), alpha = a)
                drawRoundRect(color, Offset(x, 44.dp.toPx()), Size(size.width * 0.18f, 9.dp.toPx()), CornerRadius(5.dp.toPx()), alpha = a)
            }
        }
    }
}

val Strong = FontWeight(700)
