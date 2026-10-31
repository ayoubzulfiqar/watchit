package com.ayoubzulfiqar.watchit.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayoubzulfiqar.watchit.domain.model.SiteCategory
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme

@Composable
fun CategoryFilterRow(
    selectedCategory: SiteCategory,
    onSelect: (SiteCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = WatchItTheme.colors

    val categories = listOf(
        SiteCategory.ALL to "All Sites",
        SiteCategory.VIDEO_SOCIAL to "Video & Social",
        SiteCategory.ANIME to "Anime Streams",
        SiteCategory.STREAMING to "Streaming Portals",
        SiteCategory.CUSTOM to "Custom Sites"
    )

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(categories) { (category, label) ->
            val isSelected = selectedCategory == category

            val bgModifier = if (isSelected) {
                Modifier.background(theme.gradientPrimary)
            } else {
                Modifier.background(theme.surface)
            }

            val borderModifier = if (isSelected) {
                Modifier.border(1.dp, theme.primary, RoundedCornerShape(20.dp))
            } else {
                Modifier.border(1.dp, theme.border, RoundedCornerShape(20.dp))
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .then(bgModifier)
                    .then(borderModifier)
                    .clickable { onSelect(category) }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (isSelected) {
                        if (theme.isDark) Color.Black else Color.White
                    } else {
                        theme.textSecondary
                    },
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}
