package com.ayoubzulfiqar.watchit.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import com.ayoubzulfiqar.watchit.domain.settings.AppSettings
import com.ayoubzulfiqar.watchit.domain.shield.ShieldFilterList
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme

/**
 * Per-page shield report: counters, the hosts that were blocked on this page (with a one-tap
 * "Allow" escape hatch for broken sites) and the active protection layers.
 */
@Composable
fun ShieldStatsModal(
    site: SiteConfig,
    blockedCount: Int,
    onDismiss: () -> Unit,
    blockedHosts: Map<String, Int> = emptyMap(),
    cosmeticRemoved: Int = 0,
    onAllowHost: ((String) -> Unit)? = null
) {
    val theme = WatchItTheme.colors
    val topHosts = remember(blockedHosts) {
        blockedHosts.entries.sortedByDescending { it.value }.take(12)
    }

    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(theme.surface)
                .border(1.dp, theme.border, RoundedCornerShape(20.dp))
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(CyberIcons.Shield, contentDescription = "Shield", tint = theme.accentGreen, modifier = Modifier.size(20.dp))
                        Text("Shield Protection", color = theme.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(CyberIcons.Close, contentDescription = "Close", tint = theme.textMuted, modifier = Modifier.size(16.dp))
                    }
                }

                HorizontalDivider(color = theme.border)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile(label = "Blocked here", value = "$blockedCount", accent = theme.accentGreen, modifier = Modifier.weight(1f))
                    StatTile(label = "Cleaned", value = "$cosmeticRemoved", accent = theme.primary, modifier = Modifier.weight(1f))
                    StatTile(label = "Lifetime", value = "${AppSettings.totalBlockedCounter}", accent = theme.secondary, modifier = Modifier.weight(1f))
                }

                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Target domain: ${site.domain}", color = theme.textSecondary, fontSize = 12.sp)
                    Text(
                        text = "Site shield ${if (site.isAdBlockEnabled) "ON" else "OFF"} • Global ${if (AppSettings.isGlobalShieldEnabled) "ON" else "OFF"} • Popups ${if (AppSettings.isAggressivePopupBlocking) "Aggressive" else "Relaxed"} • Cosmetic ${if (AppSettings.isCosmeticFiltering) "ON" else "OFF"}",
                        color = theme.textMuted,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "Host database: ${ShieldFilterList.curatedEntryCount} built-in + ${ShieldFilterList.dynamicEntryCount} from filter lists" +
                            (if (ShieldFilterList.userAllowCount > 0) " • ${ShieldFilterList.userAllowCount} allowed" else ""),
                        color = theme.textMuted,
                        fontSize = 11.sp
                    )
                }

                if (topHosts.isNotEmpty()) {
                    Text("BLOCKED ON THIS PAGE", color = theme.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(theme.surfaceVariant)
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        topHosts.forEach { (host, count) ->
                            val source = ShieldFilterList.blockSource(host) ?: "Policy"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(host, color = theme.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("$count request${if (count == 1) "" else "s"} • $source", color = theme.textMuted, fontSize = 10.5.sp)
                                }
                                if (onAllowHost != null && host.contains('.') && !host.endsWith(" link")) {
                                    TextButton(onClick = { onAllowHost(host) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                                        Text("Allow", color = theme.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text = "If a video does not play, allowing its CDN host here reloads the page with that host unblocked.",
                        color = theme.textMuted,
                        fontSize = 10.5.sp
                    )
                } else {
                    Text(
                        text = if (blockedCount == 0) "Nothing needed blocking on this page yet." else "Blocked requests will be listed here as they happen.",
                        color = theme.textMuted,
                        fontSize = 12.sp
                    )
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = theme.primary, contentColor = theme.onPrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, accent: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    val theme = WatchItTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(theme.surfaceVariant)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(value, color = accent, fontSize = 18.sp, fontWeight = FontWeight.Black)
        Text(label, color = theme.textSecondary, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
