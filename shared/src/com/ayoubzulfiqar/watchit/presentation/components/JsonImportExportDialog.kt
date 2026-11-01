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
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme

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

    var selectedTab by remember { mutableStateOf(JsonDialogTab.IMPORT) }
    var inputJson by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val exportedJson = remember(selectedTab) {
        if (selectedTab == JsonDialogTab.EXPORT) currentJsonProvider() else ""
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
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selectedTab == JsonDialogTab.IMPORT) theme.primary else Color.Transparent)
                            .clickable {
                                selectedTab = JsonDialogTab.IMPORT
                                statusMessage = null
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "IMPORT JSON",
                            color = if (selectedTab == JsonDialogTab.IMPORT) Color.Black else theme.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selectedTab == JsonDialogTab.EXPORT) theme.primary else Color.Transparent)
                            .clickable {
                                selectedTab = JsonDialogTab.EXPORT
                                statusMessage = null
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "EXPORT JSON",
                            color = if (selectedTab == JsonDialogTab.EXPORT) Color.Black else theme.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (selectedTab == JsonDialogTab.IMPORT) {
                    // Import Mode
                    Text(
                        text = "Paste a JSON array of sites or a single site object below:",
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

                    // Status Message Banner
                    statusMessage?.let { msg ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isError) theme.accentPink.copy(alpha = 0.15f) else theme.accentGreen.copy(alpha = 0.15f))
                                .border(1.dp, if (isError) theme.accentPink else theme.accentGreen, RoundedCornerShape(8.dp))
                                .padding(8.dp)
                        ) {
                            Text(
                                text = msg,
                                color = if (isError) theme.accentPink else theme.accentGreen,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Import Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                inputJson = """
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
                                        "category": "Gaming"
                                      },
                                      {
                                        "name": "ESPN Live",
                                        "url": "https://espn.com",
                                        "category": "Sports Live"
                                      },
                                      {
                                        "name": "TechCrunch",
                                        "url": "https://techcrunch.com",
                                        "category": "Tech News"
                                      }
                                    ]
                                """.trimIndent()
                                statusMessage = null
                            }
                        ) {
                            Text("Sample Template", color = theme.secondary, fontSize = 12.sp)
                        }

                        Button(
                            onClick = {
                                val result = onImport(inputJson)
                                if (result.isSuccess) {
                                    val count = result.getOrNull() ?: 0
                                    isError = false
                                    statusMessage = "Successfully imported $count websites!"
                                    inputJson = ""
                                } else {
                                    isError = true
                                    statusMessage = result.exceptionOrNull()?.message ?: "Failed to parse JSON"
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.primary,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("IMPORT SITES", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                } else {
                    // Export Mode
                    Text(
                        text = "Your current custom site configurations in JSON format:",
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
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.accentGreen.copy(alpha = 0.15f))
                                .border(1.dp, theme.accentGreen, RoundedCornerShape(8.dp))
                                .padding(8.dp)
                        ) {
                            Text(
                                text = msg,
                                color = theme.accentGreen,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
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
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.primary,
                                contentColor = Color.Black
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
