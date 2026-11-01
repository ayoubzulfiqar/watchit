package com.ayoubzulfiqar.watchit.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme

@Composable
fun SiteCard(
    site: SiteConfig,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val themeColors = WatchItTheme.colors

    val initials = remember(site.name) {
        site.name.take(2).uppercase()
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
                val index = (site.category.hashCode() and 0x7FFFFFFF) % palette.size
                palette[index]
            }
        }
    }

    // Direct flattened single-container column layout
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(126.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(themeColors.surface)
            .border(1.dp, themeColors.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen)
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Header Row: Avatar + Favorite Icon & Optional Delete
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Monogram Avatar Container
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (site.isCustom && onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = CyberIcons.Delete,
                            contentDescription = "Delete Site",
                            tint = themeColors.accentPink.copy(alpha = 0.8f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                // Favorite Toggle
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = CyberIcons.Star,
                        contentDescription = "Favorite",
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
            // Category Chip
            Text(
                text = SiteCategory.formatLabel(site.category),
                color = categoryColor,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .background(categoryColor.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            )

            // Shield Badge
            if (site.isAdBlockEnabled) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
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
