package com.ashannauman.focuslock.ui.blocklist

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ashannauman.focuslock.R
import com.ashannauman.focuslock.ui.kit.*
import com.ashannauman.focuslock.util.WebsiteBlocklist
import com.ashannauman.focuslock.util.WebsiteLimits
import com.ashannauman.focuslock.util.domainOf

private data class Editing(val domain: String?, val minutes: Int?)

@Composable
fun WebsiteBlocklistScreen(onBackPressed: () -> Unit) {
    val context = LocalContext.current
    val blocked = remember { mutableStateListOf(*WebsiteBlocklist.getBlockedDomains().toTypedArray()) }
    val limits = remember { mutableStateMapOf<String, Long>().apply { putAll(WebsiteLimits.getDomainsWithLimits()) } }
    var editing by remember { mutableStateOf<Editing?>(null) }

    AppScreen(
        title = stringResource(R.string.website_blocklist),
        onBack = onBackPressed,
        bottomRoom = 108.dp,
        floating = {
            FloatingAction(stringResource(R.string.add_website), Icons.Rounded.Add) { editing = Editing(null, null) }
        }
    ) {
        item(key = "about") {
            Text(
                stringResource(R.string.blocked_websites_desc),
                Modifier.riseIn(1).padding(start = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (blocked.isEmpty() && limits.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    Icons.Rounded.Public, stringResource(R.string.no_websites_added),
                    stringResource(R.string.add_websites_desc), Modifier.riseIn(2)
                )
            }
        }
        if (blocked.isNotEmpty()) {
            item(key = "blockedLabel") { SectionLabel(stringResource(R.string.permanently_blocked), Modifier.riseIn(2)) }
            itemsIndexed(blocked, key = { _, domain -> "blocked_$domain" }) { index, domain ->
                DomainRow(
                    Icons.Rounded.Block, domain, stringResource(R.string.always_blocked), index, blocked.size,
                    onClick = { editing = Editing(domain, null) },
                    onRemove = {
                        WebsiteBlocklist.removeDomain(domain)
                        blocked.remove(domain)
                    },
                    Modifier.animateItem(tween(260), settle(), tween(160)).riseIn(3 + index)
                )
            }
        }
        if (limits.isNotEmpty()) {
            val domains = limits.keys.sorted()
            item(key = "limitLabel") { SectionLabel(stringResource(R.string.daily_limits), Modifier.riseIn(3)) }
            itemsIndexed(domains, key = { _, domain -> "limit_$domain" }) { index, domain ->
                val minutes = ((limits[domain] ?: 0L) / 60_000).toInt()
                DomainRow(
                    Icons.Rounded.HourglassBottom, domain,
                    stringResource(R.string.limit_format, shortDuration(context, minutes)), index, domains.size,
                    onClick = { editing = Editing(domain, minutes) },
                    onRemove = {
                        WebsiteLimits.removeLimit(domain)
                        limits.remove(domain)
                    },
                    Modifier.animateItem(tween(260), settle(), tween(160)).riseIn(4 + index)
                )
            }
        }
    }

    editing?.let { target ->
        EditSheet(target, onDismiss = { editing = null }) { domain, minutes ->
            target.domain?.let { old ->
                WebsiteBlocklist.removeDomain(old)
                blocked.remove(old)
                WebsiteLimits.removeLimit(old)
                limits.remove(old)
            }
            if (minutes != null) {
                if (minutes > 0) {
                    WebsiteLimits.setLimit(domain, minutes)
                    limits[domain] = minutes * 60_000L
                }
            } else {
                WebsiteBlocklist.addDomain(domain)
                if (domain !in blocked) blocked.add(domain)
            }
            editing = null
        }
    }
}

@Composable
private fun DomainRow(
    icon: ImageVector,
    domain: String,
    subtitle: String,
    index: Int,
    count: Int,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(bottom = 3.dp)
            .press(rowShape(index, count), onClick = onClick)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon)
        Spacer(Modifier.width(16.dp))
        RowText(domain, subtitle, Modifier.weight(1f))
        RoundButton(
            Icons.Rounded.Close, stringResource(R.string.delete), onRemove,
            container = Color.Transparent, content = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EditSheet(target: Editing, onDismiss: () -> Unit, onSave: (String, Int?) -> Unit) {
    var domain by remember { mutableStateOf(target.domain ?: "") }
    var limited by remember { mutableStateOf(target.minutes != null) }
    var minutes by remember { mutableIntStateOf(target.minutes ?: 30) }

    AppSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(
                stringResource(if (target.domain != null) R.string.edit_website else R.string.add_website),
                Modifier.padding(bottom = 18.dp), style = MaterialTheme.typography.headlineSmall
            )
            PlainField(domain, { domain = it }, stringResource(R.string.domain_hint), enabled = target.domain == null)
            Spacer(Modifier.height(16.dp))
            Segmented(
                listOf(stringResource(R.string.always_block), stringResource(R.string.daily_limit)),
                if (limited) 1 else 0, { limited = it == 1 }
            )
            Text(
                stringResource(if (limited) R.string.website_daily_limit_desc else R.string.website_always_block_desc),
                Modifier.padding(horizontal = 6.dp, vertical = 14.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            AnimatedVisibility(limited) {
                LimitStepper(minutes, { minutes = it }, listOf(5, 10, 15, 20, 30, 45, 60, 90, 120))
            }
            Spacer(Modifier.height(20.dp))
            PrimaryButton(
                stringResource(R.string.save),
                { onSave(domainOf(domain), if (limited) minutes else null) },
                enabled = domainOf(domain).isNotBlank() && (!limited || minutes > 0)
            )
        }
    }
}
