package com.ashannauman.focuslock

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.ashannauman.focuslock.ui.LocalAppExtras
import com.ashannauman.focuslock.ui.AppTheme
import com.ashannauman.focuslock.ui.drawEdgeToEdge
import com.ashannauman.focuslock.ui.kit.*
import com.ashannauman.focuslock.ui.tabular
import com.ashannauman.focuslock.util.PermissionStatus
import com.ashannauman.focuslock.util.PermissionType
import com.ashannauman.focuslock.util.checkAllPermissions

class PermissionsCheckActivity: ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        drawEdgeToEdge()
        setContent { AppTheme { PermissionsScreen(onBackClick = { finish() }) } }
    }
}

@SuppressLint("BatteryLife")
private fun Activity.request(type: PermissionType) {
    when (type) {
        PermissionType.ACCESSIBILITY -> startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        PermissionType.USAGE_STATS -> startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        PermissionType.NOTIFICATION ->
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)

        PermissionType.BATTERY_OPTIMIZATION -> startActivity(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:$packageName".toUri())
        )

        PermissionType.DND -> startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
    }
}

@Composable
fun PermissionsScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    var permissions by remember { mutableStateOf(context.checkAllPermissions()) }
    LifecycleResumeEffect(Unit) {
        permissions = context.checkAllPermissions()
        if (permissions.all { it.isGranted }) onBackClick()
        onPauseOrDispose { }
    }
    val granted = permissions.count { it.isGranted }
    val level by animateFloatAsState(
        granted / permissions.size.toFloat(), tween(1200, easing = Glide), label = "granted"
    )

    AppScreen(title = stringResource(R.string.required_permissions), onBack = onBackClick) {
        item(key = "progress") {
            Row(Modifier.riseIn(1).padding(bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                LiquidOrb({ level }, LocalAppExtras.current.calm, Modifier.size(128.dp)) { color ->
                    Text(
                        "$granted/${permissions.size}",
                        style = MaterialTheme.typography.headlineSmall.tabular, color = color
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.permissions_description),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        itemsIndexed(permissions, key = { _, it -> it.type }) { index, permission ->
            PermissionCard(
                permission, { (context as? Activity)?.request(permission.type) },
                Modifier.riseIn(2 + index).padding(bottom = 12.dp)
            )
        }
    }
}

@Composable
private fun PermissionCard(permission: PermissionStatus, onGrant: () -> Unit, modifier: Modifier) {
    Panel(modifier) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(permission.type.icon)
                Spacer(Modifier.width(16.dp))
                Text(permission.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (permission.isGranted) {
                    Text(
                        stringResource(R.string.granted), Modifier.padding(horizontal = 10.dp),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary
                    )
                    Tick(true)
                }
            }
            AnimatedVisibility(!permission.isGranted) {
                Column {
                    Text(
                        permission.description, Modifier.padding(top = 14.dp, bottom = 16.dp),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PrimaryButton(stringResource(R.string.grant), onGrant)
                }
            }
        }
    }
}

private val PermissionType.icon: ImageVector
    get() = when (this) {
        PermissionType.ACCESSIBILITY -> Icons.Rounded.AccessibilityNew
        PermissionType.USAGE_STATS -> Icons.Rounded.QueryStats
        PermissionType.NOTIFICATION -> Icons.Rounded.Notifications
        PermissionType.BATTERY_OPTIMIZATION -> Icons.Rounded.BatteryChargingFull
        PermissionType.DND -> Icons.Rounded.DoNotDisturbOn
    }
