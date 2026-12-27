package com.ashannauman.focuslock.ui.whitelist

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.UserHandle
import android.widget.Toast
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import com.ashannauman.focuslock.R
import com.ashannauman.focuslock.ui.kit.*

data class WhitelistedApp(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap,
    val isWhitelisted: Boolean,
    val isEssential: Boolean,
    val user: UserHandle
)

sealed interface AllowedAppsState {
    data object Loading: AllowedAppsState
    data class Success(val apps: List<WhitelistedApp>): AllowedAppsState
}

@Composable
fun WhitelistScreen(
    onBackPress: () -> Unit,
    uiState: AllowedAppsState,
    isStrictSession: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onToggle: (WhitelistedApp) -> Unit,
) {
    val context = LocalContext.current
    var removing by remember { mutableStateOf<WhitelistedApp?>(null) }
    removing?.let { app -> RemoveDialog(app, { onToggle(app) }) { removing = null } }

    AppScreen(title = stringResource(R.string.whitelist_apps_title), onBack = onBackPress) {
        item(key = "search") {
            Column(Modifier.riseIn(1).padding(bottom = 16.dp)) {
                Text(
                    stringResource(R.string.whitelist_apps_desc),
                    Modifier.padding(start = 4.dp, bottom = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isStrictSession) StrictNote(Modifier.padding(bottom = 16.dp))
                SearchField(searchQuery, onSearchQueryChange)
            }
        }
        when (uiState) {
            AllowedAppsState.Loading -> item(key = "loading") { LoadingRows(9) }
            is AllowedAppsState.Success -> {
                val apps = uiState.apps
                if (apps.isEmpty()) {
                    item(key = "empty") { EmptyState(Icons.Rounded.SearchOff, stringResource(R.string.no_apps_found), null) }
                }
                itemsIndexed(apps, key = { _, app -> app.packageName + app.user.hashCode() }) { index, app ->
                    AllowedAppRow(
                        app, index, apps.size,
                        locked = !canToggle(app, isStrictSession),
                        onToggle = {
                            when {
                                !canToggle(app, isStrictSession) -> Toast.makeText(
                                    context,
                                    if (app.isWhitelisted) R.string.strict_essential else R.string.strict_no_add,
                                    Toast.LENGTH_SHORT
                                ).show()

                                isStrictSession -> removing = app
                                else -> onToggle(app)
                            }
                        },
                        modifier = Modifier
                            .animateItem(tween(240), settle(), tween(140))
                            .riseIn(2 + index)
                    )
                }
            }
        }
    }
}

@Composable
private fun RemoveDialog(app: WhitelistedApp, onRemove: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(stringResource(R.string.strict_remove_title, app.label)) },
        text = { Text(stringResource(R.string.strict_remove_warning)) },
        confirmButton = {
            TextButton({
                onRemove()
                onDismiss()
            }) { Text(stringResource(R.string.strict_remove)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun StrictNote(modifier: Modifier) {
    Panel(modifier, color = MaterialTheme.colorScheme.tertiaryContainer) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Lock, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onTertiaryContainer)
            Spacer(Modifier.width(14.dp))
            Text(
                stringResource(R.string.strict_whitelist_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
        }
    }
}

@Composable
private fun AllowedAppRow(
    app: WhitelistedApp, index: Int, count: Int, locked: Boolean, onToggle: () -> Unit, modifier: Modifier
) {
    val view = LocalView.current
    Row(
        modifier
            .fillMaxWidth()
            .padding(bottom = 3.dp)
            .clip(rowShape(index, count))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .toggleable(app.isWhitelisted, role = Role.Checkbox) {
                view.tick()
                onToggle()
            }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(app.icon, null, Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)))
        Spacer(Modifier.width(16.dp))
        Text(
            app.label, Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(12.dp))
        if (locked) {
            Icon(
                Icons.Rounded.Lock,
                stringResource(if (app.isWhitelisted) R.string.strict_essential else R.string.strict_no_add),
                Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(10.dp))
        }
        Tick(app.isWhitelisted)
    }
}

fun Drawable.toBitmap(): Bitmap {
    if (this is BitmapDrawable) {
        return bitmap
    }
    val bitmap = createBitmap(
        intrinsicWidth.takeIf { it > 0 } ?: 1,
        intrinsicHeight.takeIf { it > 0 } ?: 1,
        Bitmap.Config.ARGB_8888
    )
    val canvas = Canvas(bitmap)
    setBounds(0, 0, canvas.width, canvas.height)
    draw(canvas)
    return bitmap
}
