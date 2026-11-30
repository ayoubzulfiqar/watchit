package com.ayoubzulfiqar.watchit.presentation.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayoubzulfiqar.watchit.domain.model.SiteCategory
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import com.ayoubzulfiqar.watchit.domain.model.UserAgentType
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SiteCard(
    site: SiteConfig,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val themeColors = WatchItTheme.colors

    val initials = remember(site.name) {
        site.name.trim().take(2).uppercase().ifBlank { "?" }
    }

    val categoryColor = remember(site.category, themeColors) {
        when (site.category.uppercase()) {
            SiteCategory.VIDEO_SOCIAL -> themeColors.primary
            SiteCategory.ANIME -> themeColors.secondary
            SiteCategory.CUSTOM -> themeColors.accentGreen
            else -> {
                val palette = listOf(
                    themeColors.primary,
                    themeColors.secondary,
                    themeColors.accentGreen,
                    themeColors.accentAmber,
                    themeColors.accentPink
                )
                val index = (site.category.lowercase().hashCode() and 0x7FFFFFFF) % palette.size
                palette[index]
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(126.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(themeColors.surface)
            .border(1.dp, if (site.isFavorite) themeColors.accentAmber.copy(alpha = 0.45f) else themeColors.border, RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onOpen, onLongClick = onEdit)
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Header Row: Avatar + actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(themeColors.surfaceVariant)
                    .border(1.dp, themeColors.borderSubtle, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    color = themeColors.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                if (site.isCustom && onEdit != null) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = CyberIcons.Edit,
                            contentDescription = "Edit Site",
                            tint = themeColors.textMuted,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                if (site.isCustom && onDelete != null) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = CyberIcons.Delete,
                            contentDescription = "Delete Site",
                            tint = themeColors.accentPink.copy(alpha = 0.8f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(44.dp)) {
                    Icon(
                        imageVector = CyberIcons.Star,
                        contentDescription = if (site.isFavorite) "Remove from favorites" else "Add to favorites",
                        tint = if (site.isFavorite) themeColors.accentAmber else themeColors.textMuted.copy(alpha = 0.35f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Site Details
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = site.name,
                color = themeColors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = site.domain,
                color = themeColors.textSecondary,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Footer Badges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = SiteCategory.formatLabel(site.category),
                color = categoryColor,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .background(categoryColor.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            )

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (site.userAgentType == UserAgentType.DESKTOP) {
                    Text(
                        text = "PC",
                        color = themeColors.secondary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .background(themeColors.secondary.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
                if (site.isAdBlockEnabled) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(
                            imageVector = CyberIcons.Shield,
                            contentDescription = "Shield Active",
                            tint = themeColors.accentGreen,
                            modifier = Modifier.size(10.dp)
                        )
                        Text(
                            text = "Shielded",
                            color = themeColors.accentGreen,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
