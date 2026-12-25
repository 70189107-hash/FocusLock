package com.ashannauman.focuslock.ui.about

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.ashannauman.focuslock.BuildConfig
import com.ashannauman.focuslock.LinkRow
import com.ashannauman.focuslock.R
import com.ashannauman.focuslock.ui.LocalAppExtras
import com.ashannauman.focuslock.ui.kit.*
import com.ashannauman.focuslock.ui.tabular

@Composable
fun AboutScreen(onBackPressed: () -> Unit) {
    val context = LocalContext.current
    fun open(url: String) = context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))

    AppScreen(title = stringResource(R.string.about), onBack = onBackPressed) {
        item(key = "app") {
            Column(Modifier.fillMaxWidth().riseIn(1), horizontalAlignment = Alignment.CenterHorizontally) {
                LiquidOrb(
                    level = { 0.5f },
                    liquid = LocalAppExtras.current.calm,
                    modifier = Modifier.size(190.dp)
                )
                Text(
                    stringResource(R.string.app_name),
                    Modifier.padding(top = 4.dp), style = MaterialTheme.typography.headlineLarge
                )
                Text(
                    stringResource(R.string.version_label, BuildConfig.VERSION_NAME),
                    Modifier
                        .padding(top = 10.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium.tabular,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    stringResource(R.string.about_description),
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
                )
            }
        }
        item(key = "developer") {
            Panel(Modifier.riseIn(2)) {
                LinkRow(
                    Icons.Rounded.Person, "Ashan Ahmed Nauman",
                    stringResource(R.string.developer_label) + " · " + stringResource(R.string.view_github_profile),
                    { open("https://github.com/70189107-hash") }
                )
            }
        }
        // The licence of the original code requires this notice and link to stay visible.
        item(key = "original") {
            Panel(Modifier.riseIn(3).padding(top = 12.dp)) {
                LinkRow(
                    Icons.Rounded.Code, stringResource(R.string.based_on_reef),
                    "© 2023–2026 Pranav Purwar · MIT License",
                    { open("https://github.com/PranavPurwar/Reef") }
                )
            }
        }
        item(key = "foss") {
            Text(
                stringResource(R.string.foss_label),
                Modifier.fillMaxWidth().padding(top = 24.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
            )
        }
    }
}
