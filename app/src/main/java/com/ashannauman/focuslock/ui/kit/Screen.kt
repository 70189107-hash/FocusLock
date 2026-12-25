package com.ashannauman.focuslock.ui.kit

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ashannauman.focuslock.R

val ScreenMargin = 20.dp

/** Room the floating navigation bar needs at the end of a tab's content. */
val NavBarRoom = 104.dp

/**
 * Every scrolling screen: a large title that scrolls away and reappears, small, in a bar on top.
 * [bottomRoom] keeps the last item clear of whatever floats over the bottom edge.
 */
@Composable
fun AppScreen(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    bottomRoom: Dp = 28.dp,
    state: LazyListState = rememberLazyListState(),
    actions: @Composable RowScope.() -> Unit = {},
    floating: @Composable BoxScope.() -> Unit = {},
    content: LazyListScope.() -> Unit
) = EntranceScope {
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navigation = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val barHeight = 60.dp
    val collapsed by remember { derivedStateOf { state.firstVisibleItemIndex > 0 } }
    val bar by animateFloatAsState(if (collapsed) 1f else 0f, tween(260, easing = Glide), label = "bar")
    val background = MaterialTheme.colorScheme.background

    Box(
        modifier
            .fillMaxSize()
            .background(background)
    ) {
        LazyColumn(
            Modifier
                .fillMaxSize()
                .imePadding(),
            state = state,
            contentPadding = PaddingValues(
                start = ScreenMargin,
                end = ScreenMargin,
                top = status + if (onBack != null) barHeight else 0.dp,
                bottom = navigation + bottomRoom
            )
        ) {
            item(key = "title") {
                Text(
                    title,
                    Modifier
                        .riseIn(0)
                        .padding(start = 4.dp, top = 8.dp, bottom = 20.dp, end = if (onBack == null) 104.dp else 4.dp)
                        .semantics { heading() },
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            content()
        }

        Box(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        Brush.verticalGradient(
                            0f to background, 0.78f to background.copy(alpha = 0.96f), 1f to Color.Transparent
                        ),
                        size = Size(size.width, size.height + 14.dp.toPx()),
                        alpha = if (onBack != null) 1f else bar
                    )
                }
                .statusBarsPadding()
                .height(barHeight)
                .padding(horizontal = 14.dp)
        ) {
            if (onBack != null) {
                RoundButton(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    stringResource(R.string.back),
                    onBack,
                    Modifier.align(Alignment.CenterStart)
                )
            }
            Text(
                title,
                Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 64.dp)
                    .graphicsLayer {
                        alpha = bar
                        translationY = (1f - bar) * 14.dp.toPx()
                    }
                    .clearAndSetSemantics { },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
        floating()
    }
}

/** The one main action of a screen, floating over the end of its list. */
@Composable
fun BoxScope.FloatingAction(text: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(bottom = 20.dp)
            .riseIn(5)
            .shadow(14.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.35f))
            .height(58.dp)
            .press(CircleShape, onClick = onClick)
            .background(MaterialTheme.colorScheme.primary)
            .padding(start = 20.dp, end = 26.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onPrimary)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimary)
    }
}

class NavItem(val icon: ImageVector, val label: String)

/** Floating bar. The marker glides between tabs and stretches while it moves. */
@Composable
fun NavPill(
    items: List<NavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var last by remember { mutableIntStateOf(selected.coerceAtLeast(0)) }
    if (selected >= 0) last = selected
    val lead by animateFloatAsState(last.toFloat(), spring(0.8f, 520f), label = "navLead")
    val trail by animateFloatAsState(last.toFloat(), spring(0.9f, 190f), label = "navTrail")
    val marker = MaterialTheme.colorScheme.primary
    val background = MaterialTheme.colorScheme.background
    val view = LocalView.current

    Box(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(0f to Color.Transparent, 0.42f to background.copy(alpha = 0.94f), 0.7f to background))
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .height(66.dp)
                .shadow(18.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.25f))
                .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                .padding(6.dp)
                .drawBehind {
                    val w = size.width / items.size
                    val left = minOf(lead, trail) * w
                    val right = (maxOf(lead, trail) + 1f) * w
                    drawRoundRect(
                        marker,
                        Offset(left, 0f),
                        Size(right - left, size.height),
                        CornerRadius(size.height / 2)
                    )
                }
                .selectableGroup()
        ) {
            items.forEachIndexed { index, item ->
                val on = index == selected
                val color by animateColorAsState(
                    if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    tween(260), label = "navColor"
                )
                val lift by animateFloatAsState(if (on) 1f else 0f, playful(), label = "navLift")
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .selectable(on, role = Role.Tab) {
                            if (!on) view.tick()
                            onSelect(index)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        item.icon, null,
                        Modifier
                            .size(23.dp)
                            .graphicsLayer {
                                scaleX = 1f + 0.1f * lift
                                scaleY = 1f + 0.1f * lift
                            },
                        tint = color
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        item.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = color,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 12.dp, bottom = 10.dp)
                    .size(36.dp, 4.dp)
                    .background(MaterialTheme.colorScheme.outline, CircleShape)
            )
        }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 20.dp),
            content = content
        )
    }
}
