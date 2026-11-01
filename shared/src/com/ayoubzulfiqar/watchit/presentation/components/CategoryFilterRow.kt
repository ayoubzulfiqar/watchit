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
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme

@Immutable
data class CategoryChipData(
    val id: String,
    val label: String,
    val count: Int
)

@Composable
fun CategoryFilterRow(
    categories: List<CategoryChipData>,
    selectedCategoryId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (categories.isEmpty()) return

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(
            items = categories,
            key = { it.id },
            contentType = { "category_chip" }
        ) { chip ->
            val isSelected = chip.id.equals(selectedCategoryId, ignoreCase = true)
            CategoryChipItem(
                chip = chip,
                isSelected = isSelected,
                onClick = { onSelect(chip.id) }
            )
        }
    }
}

@Composable
private fun CategoryChipItem(
    chip: CategoryChipData,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = WatchItTheme.colors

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

    val textColor = if (isSelected) {
        if (theme.isDark) Color.Black else Color.White
    } else {
        theme.textSecondary
    }

    val countBadgeBg = if (isSelected) {
        if (theme.isDark) Color.Black.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.28f)
    } else {
        theme.surfaceHigh
    }

    val countTextColor = if (isSelected) {
        if (theme.isDark) Color.Black else Color.White
    } else {
        theme.primary
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .then(bgModifier)
            .then(borderModifier)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = chip.label,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        )

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(countBadgeBg)
                .padding(horizontal = 6.dp, vertical = 1.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${chip.count}",
                color = countTextColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
