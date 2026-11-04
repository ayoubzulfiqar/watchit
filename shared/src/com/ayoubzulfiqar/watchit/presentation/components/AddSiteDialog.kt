package com.ayoubzulfiqar.watchit.presentation.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.ayoubzulfiqar.watchit.domain.model.SiteCategory
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import com.ayoubzulfiqar.watchit.domain.model.UserAgentType
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme

/**
 * Add / edit dialog for a custom website.
 *
 * @param existing when non-null the dialog edits that site (id is preserved).
 * @param initialUrl / [initialName] prefill for "bookmark this page" flows.
 * @param categorySuggestions categories already in the catalog, shown as tappable chips.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun AddSiteDialog(
    onDismiss: () -> Unit,
    onAdd: (SiteConfig) -> Unit,
    existing: SiteConfig? = null,
    initialUrl: String = "",
    initialName: String = "",
    categorySuggestions: List<String> = emptyList(),
    onOpenJsonDialog: (() -> Unit)? = null
) {
    val theme = WatchItTheme.colors
    val isEdit = existing != null

    var name by remember { mutableStateOf(existing?.name ?: initialName) }
    var url by remember { mutableStateOf(existing?.url ?: initialUrl) }
    var categoryInput by remember {
        mutableStateOf(existing?.category?.takeIf { !it.equals(SiteCategory.CUSTOM, ignoreCase = true) } ?: "")
    }
    var adBlockEnabled by remember { mutableStateOf(existing?.isAdBlockEnabled ?: true) }
    var desktopMode by remember { mutableStateOf(existing?.userAgentType == UserAgentType.DESKTOP) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = theme.primary,
        unfocusedBorderColor = theme.border,
        focusedLabelColor = theme.primary,
        unfocusedLabelColor = theme.textSecondary,
        focusedTextColor = theme.textPrimary,
        unfocusedTextColor = theme.textPrimary,
        cursorColor = theme.primary,
        errorBorderColor = theme.accentPink,
        errorLabelColor = theme.accentPink
    )

    fun submit() {
        val trimmedName = name.trim()
        val trimmedUrl = url.trim()
        if (trimmedUrl.isBlank()) {
            errorMessage = "Enter the website URL."
            return
        }
        val cleanUrl = if (trimmedUrl.startsWith("http://", ignoreCase = true) || trimmedUrl.startsWith("https://", ignoreCase = true)) {
            trimmedUrl
        } else {
            "https://$trimmedUrl"
        }
        val domain = SiteConfig.extractDomain(cleanUrl)
        if (cleanUrl.contains(' ') || domain.isBlank() || (!domain.contains('.') && domain != "localhost")) {
            errorMessage = "That doesn't look like a valid URL (e.g. https://example.com)."
            return
        }
        val finalName = trimmedName.ifBlank {
            domain.substringBefore('.').replaceFirstChar { it.uppercase() }
        }
        val finalCategory = categoryInput.trim().ifBlank { SiteCategory.CUSTOM }
        val site = (existing ?: SiteConfig()).copy(
            id = existing?.id ?: "custom_${cleanUrl.hashCode()}",
            name = finalName,
            url = cleanUrl,
            domain = domain,
            category = finalCategory,
            isAdBlockEnabled = adBlockEnabled,
            userAgentType = if (desktopMode) UserAgentType.DESKTOP else UserAgentType.MOBILE,
            isCustom = true
        )
        onAdd(site)
        onDismiss()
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isEdit) "Edit Website" else "Add Custom Website",
                        color = theme.primary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(CyberIcons.Close, contentDescription = "Close", tint = theme.textMuted, modifier = Modifier.size(16.dp))
                    }
                }

                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        errorMessage = null
                    },
                    label = { Text("Homepage URL") },
                    placeholder = { Text("https://example.com", color = theme.textMuted) },
                    singleLine = true,
                    isError = errorMessage != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Site Name (optional)") },
                    placeholder = { Text("Derived from the domain if empty", color = theme.textMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = categoryInput,
                    onValueChange = { categoryInput = it },
                    label = { Text("Category (optional)") },
                    placeholder = { Text("e.g. Anime, Sports, News", color = theme.textMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                val suggestions = remember(categorySuggestions) {
                    categorySuggestions.filter { !it.equals(SiteCategory.CUSTOM, ignoreCase = true) }.take(8)
                }
                if (suggestions.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        suggestions.forEach { suggestion ->
                            val selected = categoryInput.equals(suggestion, ignoreCase = true)
                            Text(
                                text = SiteCategory.formatLabel(suggestion),
                                color = if (selected) theme.onPrimary else theme.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) theme.primary else theme.surfaceVariant)
                                    .border(1.dp, if (selected) theme.primary else theme.border, RoundedCornerShape(8.dp))
                                    .clickable { categoryInput = if (selected) "" else suggestion }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                errorMessage?.let { msg ->
                    Text(text = msg, color = theme.accentPink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                DialogSwitchRow(
                    label = "Enable Ad & Clutter Shield",
                    checked = adBlockEnabled,
                    onCheckedChange = { adBlockEnabled = it }
                )
                DialogSwitchRow(
                    label = "Open in Desktop mode",
                    checked = desktopMode,
                    onCheckedChange = { desktopMode = it }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onOpenJsonDialog != null && !isEdit) {
                        TextButton(
                            onClick = {
                                onDismiss()
                                onOpenJsonDialog()
                            },
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Icon(
                                imageVector = CyberIcons.Code,
                                contentDescription = null,
                                tint = theme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "JSON Catalog",
                                color = theme.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onDismiss) {
                            Text("Cancel", color = theme.textSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { submit() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.primary,
                                contentColor = theme.onPrimary
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(if (isEdit) "Save" else "Add Site", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val theme = WatchItTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, color = theme.textPrimary, fontSize = 13.sp)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = theme.onPrimary,
                checkedTrackColor = theme.primary
            )
        )
    }
}
