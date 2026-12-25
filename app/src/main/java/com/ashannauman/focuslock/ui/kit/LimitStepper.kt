package com.ashannauman.focuslock.ui.kit

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ashannauman.focuslock.R

/** A time limit in minutes. With [zeroLabel], zero is allowed and means something of its own. */
@Composable
fun LimitStepper(
    minutes: Int,
    onChange: (Int) -> Unit,
    presets: List<Int>,
    zeroLabel: String? = null
) {
    val context = LocalContext.current
    val current by rememberUpdatedState(minutes)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StepButton(
                false, stringResource(R.string.decrease_by_one_minute), minutes > 0,
                { onChange((current - 1).coerceAtLeast(0)) }, size = 52.dp
            )
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (minutes == 0 && zeroLabel != null) {
                    androidx.compose.material3.Text(
                        zeroLabel, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.error
                    )
                } else {
                    RollingText(
                        shortDuration(context, minutes), MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            StepButton(
                true, stringResource(R.string.increase_by_one_minute), true, { onChange(current + 1) }, size = 52.dp
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier
                .clip(CircleShape)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { preset ->
                Choice(
                    if (preset == 0 && zeroLabel != null) zeroLabel else shortDuration(context, preset),
                    minutes == preset, { onChange(preset) }
                )
            }
        }
    }
}
