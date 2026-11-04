package com.ayoubzulfiqar.watchit.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayoubzulfiqar.watchit.domain.download.MediaStreamInfo
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme

/**
 * Desktop has no embedded Chromium yet, so the player hands the page to the system browser and
 * keeps the WatchIt chrome (history, catalog) working.
 */
@Composable
actual fun PlatformWebPlayer(
    site: SiteConfig,
    initialUrl: String,
    modifier: Modifier,
    isDesktopMode: Boolean,
    onTitleChanged: (String) -> Unit,
    onUrlChanged: (String) -> Unit,
    onProgressChanged: (Int) -> Unit,
    onBlockedCountChanged: (Int) -> Unit,
    canGoBackState: (Boolean) -> Unit,
    canGoForwardState: (Boolean) -> Unit,
    controllerRef: (WebPlayerController) -> Unit,
    onMediaDetected: (MediaStreamInfo) -> Unit,
    onPlaybackProgress: (Float) -> Unit,
    onShieldEvent: (ShieldEvent) -> Unit,
    onPageError: (PageLoadError?) -> Unit
) {
    val theme = WatchItTheme.colors

    val controller = remember(initialUrl) {
        object : WebPlayerController {
            override fun reload() {
                PlatformMediaHandler.openInBrowser(initialUrl)
            }

            override fun loadUrl(url: String) {
                PlatformMediaHandler.openInBrowser(url)
                onUrlChanged(url)
            }
        }
    }

    LaunchedEffect(initialUrl) {
        controllerRef(controller)
        onUrlChanged(initialUrl)
        onTitleChanged(site.name)
        onProgressChanged(100)
        canGoBackState(false)
        canGoForwardState(false)
    }

    Box(modifier = modifier.fillMaxSize().background(theme.background), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .padding(24.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(theme.surface)
                .border(1.dp, theme.border, RoundedCornerShape(20.dp))
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(CyberIcons.Globe, contentDescription = null, tint = theme.primary, modifier = Modifier.size(44.dp))
            Text(site.name, color = theme.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(text = initialUrl, color = theme.textMuted, fontSize = 12.sp, textAlign = TextAlign.Center)
            Text(
                text = "The embedded Chromium player is available on Android. On desktop, WatchIt opens sites in your default browser.",
                color = theme.textSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { PlatformMediaHandler.openInBrowser(initialUrl) },
                    colors = ButtonDefaults.buttonColors(containerColor = theme.primary, contentColor = theme.onPrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(CyberIcons.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open in browser", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { PlatformMediaHandler.shareText(initialUrl) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.primary),
                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.primary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(CyberIcons.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Copy link", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
