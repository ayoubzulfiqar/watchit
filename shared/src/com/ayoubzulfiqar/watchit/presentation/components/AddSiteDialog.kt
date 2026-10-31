package com.ayoubzulfiqar.watchit.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.ayoubzulfiqar.watchit.domain.model.SiteCategory
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme

@Composable
fun AddSiteDialog(
    onDismiss: () -> Unit,
    onAdd: (SiteConfig) -> Unit
) {
    val theme = WatchItTheme.colors
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(SiteCategory.CUSTOM) }
    var adBlockEnabled by remember { mutableStateOf(true) }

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
                Text(
                    text = "Add Custom Website",
                    color = theme.primary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Site Name (e.g. MyAnime)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = theme.primary,
                        unfocusedBorderColor = theme.border,
                        focusedLabelColor = theme.primary,
                        unfocusedLabelColor = theme.textSecondary,
                        focusedTextColor = theme.textPrimary,
                        unfocusedTextColor = theme.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Homepage URL (https://...)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = theme.primary,
                        unfocusedBorderColor = theme.border,
                        focusedLabelColor = theme.primary,
                        unfocusedLabelColor = theme.textSecondary,
                        focusedTextColor = theme.textPrimary,
                        unfocusedTextColor = theme.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Enable Ad & Clutter Shield",
                        color = theme.textPrimary,
                        fontSize = 13.sp
                    )
                    Switch(
                        checked = adBlockEnabled,
                        onCheckedChange = { adBlockEnabled = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = if (theme.isDark) Color.Black else Color.White,
                            checkedTrackColor = theme.primary
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = theme.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (name.isNotBlank() && url.isNotBlank()) {
                                val cleanUrl = if (url.startsWith("http://") || url.startsWith("https://")) {
                                    url.trim()
                                } else {
                                    "https://${url.trim()}"
                                }
                                val domain = SiteConfig.extractDomain(cleanUrl)
                                val site = SiteConfig(
                                    id = "custom_${cleanUrl.hashCode()}",
                                    name = name.trim(),
                                    url = cleanUrl,
                                    domain = domain,
                                    category = selectedCategory,
                                    isAdBlockEnabled = adBlockEnabled,
                                    isCustom = true
                                )
                                onAdd(site)
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = theme.primary,
                            contentColor = if (theme.isDark) Color.Black else Color.White
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Add Site", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
