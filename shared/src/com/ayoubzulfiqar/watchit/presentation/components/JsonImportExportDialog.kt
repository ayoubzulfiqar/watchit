package com.ayoubzulfiqar.watchit.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.ayoubzulfiqar.watchit.data.local.rememberFilePicker
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class JsonDialogTab {
    IMPORT,
    EXPORT
}

@Composable
fun JsonImportExportDialog(
    onDismiss: () -> Unit,
    onImport: (String) -> Result<Int>,
    currentJsonProvider: () -> String
) {
    val theme = WatchItTheme.colors
    val clipboardManager = LocalClipboardManager.current

    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf(JsonDialogTab.IMPORT) }
    var isImporting by remember { mutableStateOf(false) }
    var inputJson by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val exportedJson = remember(selectedTab) {
        if (selectedTab == JsonDialogTab.EXPORT) currentJsonProvider() else ""
    }

    val pickFile = rememberFilePicker { fileName, content ->
        inputJson = content
        isError = false
        statusMessage = "Loaded '$fileName' (${content.length} chars). Tap IMPORT SITES to apply."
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
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header & Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "JSON SITE CATALOG",
                        color = theme.primary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = CyberIcons.Close,
                            contentDescription = "Close",
                            tint = theme.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Tabs: IMPORT vs EXPORT
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(theme.surfaceVariant)
                        .padding(3.dp)
                ) {
                    JsonDialogTab.entries.forEach { tab ->
                        val selected = selectedTab == tab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) theme.primary else Color.Transparent)
                                .clickable {
                                    selectedTab = tab
                                    statusMessage = null
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (tab == JsonDialogTab.IMPORT) "IMPORT JSON" else "EXPORT JSON",
                                color = if (selected) theme.onPrimary else theme.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (selectedTab == JsonDialogTab.IMPORT) {
                    Text(
                        text = "Paste a JSON array of sites, a single site object, or pick a .json file:",
                        color = theme.textSecondary,
                        fontSize = 12.sp
                    )

                    OutlinedTextField(
                        value = inputJson,
                        onValueChange = {
                            inputJson = it
                            statusMessage = null
                        },
                        placeholder = {
                            Text(
                                "[\n  {\n    \"name\": \"My Anime\",\n    \"url\": \"https://animex.one\"\n  }\n]",
                                color = theme.textMuted.copy(alpha = 0.5f),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = theme.primary,
                            unfocusedBorderColor = theme.border,
                            focusedTextColor = theme.textPrimary,
                            unfocusedTextColor = theme.textPrimary,
                            focusedContainerColor = theme.background,
                            unfocusedContainerColor = theme.background,
                            cursorColor = theme.primary
                        ),
                        textStyle = LocalTextStyle.current.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp),
                        shape = RoundedCornerShape(12.dp)
                    )

                    // Quick input helpers
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SmallActionChip(
                            label = "Paste",
                            icon = CyberIcons.ContentPaste,
                            onClick = {
                                val text = clipboardManager.getText()?.text.orEmpty()
                                if (text.isBlank()) {
                                    isError = true
                                    statusMessage = "Clipboard is empty."
                                } else {
                                    inputJson = text
                                    isError = false
                                    statusMessage = null
                                }
                            }
                        )
                        SmallActionChip(label = "Pick file", icon = CyberIcons.FolderOpen, onClick = { pickFile() })
                        SmallActionChip(
                            label = "Sample",
                            icon = CyberIcons.Code,
                            onClick = {
                                inputJson = SAMPLE_CATALOG
                                statusMessage = null
                            }
                        )
                        if (inputJson.isNotEmpty()) {
                            SmallActionChip(label = "Clear", icon = CyberIcons.Clear, onClick = {
                                inputJson = ""
                                statusMessage = null
                            })
                        }
                    }

                    // Status Message Banner
                    statusMessage?.let { msg ->
                        StatusBanner(message = msg, isError = isError)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                val payload = inputJson
                                isImporting = true
                                scope.launch {
                                    val result = withContext(Dispatchers.Default) { onImport(payload) }
                                    isImporting = false
                                    if (result.isSuccess) {
                                        val count = result.getOrNull() ?: 0
                                        isError = false
                                        statusMessage = "Successfully imported $count websites!"
                                        inputJson = ""
                                    } else {
                                        isError = true
                                        statusMessage = result.exceptionOrNull()?.message ?: "Failed to parse JSON"
                                    }
                                }
                            },
                            enabled = inputJson.isNotBlank() && !isImporting,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.primary,
                                contentColor = theme.onPrimary
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            if (isImporting) {
                                CircularProgressIndicator(color = theme.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(if (isImporting) "IMPORTING..." else "IMPORT SITES", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                } else {
                    Text(
                        text = "Your current site catalog in JSON format:",
                        color = theme.textSecondary,
                        fontSize = 12.sp
                    )

                    OutlinedTextField(
                        value = exportedJson,
                        onValueChange = {},
                        readOnly = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = theme.border,
                            unfocusedBorderColor = theme.border,
                            focusedTextColor = theme.textPrimary,
                            unfocusedTextColor = theme.textPrimary,
                            focusedContainerColor = theme.background,
                            unfocusedContainerColor = theme.background
                        ),
                        textStyle = LocalTextStyle.current.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        shape = RoundedCornerShape(12.dp)
                    )

                    statusMessage?.let { msg ->
                        StatusBanner(message = msg, isError = false)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(exportedJson))
                                statusMessage = "Copied ${exportedJson.lines().size} lines to clipboard!"
                            },
                            enabled = exportedJson.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.primary,
                                contentColor = theme.onPrimary
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = CyberIcons.ContentCopy,
                                contentDescription = "Copy",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("COPY JSON", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val theme = WatchItTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(theme.surfaceVariant)
            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = theme.primary, modifier = Modifier.size(13.dp))
        Text(label, color = theme.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun StatusBanner(message: String, isError: Boolean, onDismiss: (() -> Unit)? = null) {
    val theme = WatchItTheme.colors
    val accent = if (isError) theme.accentPink else theme.accentGreen
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(alpha = 0.15f))
            .border(1.dp, accent, RoundedCornerShape(8.dp))
            .padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isError) CyberIcons.Error else CyberIcons.CheckCircle,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = message,
            color = accent,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        if (onDismiss != null) {
            IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                Icon(CyberIcons.Close, contentDescription = "Dismiss", tint = accent, modifier = Modifier.size(14.dp))
            }
        }
    }
}

private val SAMPLE_CATALOG = """
[
  {
    "name": "Crunchy Anime",
    "url": "https://crunchyroll.com",
    "category": "Anime Streams"
  },
  {
    "name": "Manga Dex",
    "url": "https://mangadex.org",
    "category": "Manga"
  },
  {
    "name": "Viki Rakuten",
    "url": "https://viki.com",
    "category": "Korean Drama"
  },
  {
    "name": "Twitch Gaming",
    "url": "https://twitch.tv",
    "category": "Gaming",
    "userAgentType": "DESKTOP"
  },
  {
    "name": "ESPN Live",
    "url": "https://espn.com",
    "category": "Sports Live"
  },
  {
    "name": "TechCrunch",
    "url": "https://techcrunch.com",
    "category": "Tech News",
    "isAdBlockEnabled": true
  }
]
""".trimIndent()
