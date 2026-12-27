package com.planner.tracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.categoryColorFromHex

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategorySelector(
    categories: List<CategoryEntity>,
    selected: Set<String>,
    onSelectChange: (Set<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PlannerTheme.colors
    val haptic = LocalHapticFeedback.current
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        categories.forEach { category ->
            val catColor = categoryColorFromHex(category.colorHex)
            val isSelected = selected.contains(category.name)
            val fg = if (isSelected) {
                if (catColor.luminance() > 0.55f) colors.onLightSurface else colors.white
            } else {
                colors.textPrimary
            }
            val shape = RoundedCornerShape(PlannerRadius.pill)
            Surface(
                shape = shape,
                color = if (isSelected) catColor else colors.cardElevated,
                border = BorderStroke(1.dp, if (isSelected) catColor else colors.hairline),
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .clip(shape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val next = if (isSelected) selected - category.name else selected + category.name
                        onSelectChange(next)
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!isSelected) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(catColor))
                    }
                    Text(
                        text = category.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = fg
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategorySelector(
    categories: List<CategoryEntity>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    onAddClick: (() -> Unit)? = null
) {
    val colors = PlannerTheme.colors
    val haptic = LocalHapticFeedback.current
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        categories.forEach { category ->
            val catColor = categoryColorFromHex(category.colorHex)
            val isSelected = category.name == selected
            val badge = when (category.entryType) {
                "COUNT" -> "횟수"
                "BOTH" -> "혼합"
                else -> ""
            }
            val fg = if (isSelected) {
                if (catColor.luminance() > 0.55f) colors.onLightSurface else colors.white
            } else {
                colors.textPrimary
            }
            val shape = RoundedCornerShape(PlannerRadius.pill)
            Surface(
                shape = shape,
                color = if (isSelected) catColor else colors.cardElevated,
                border = BorderStroke(1.dp, if (isSelected) catColor else colors.hairline),
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .clip(shape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(category.name)
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!isSelected) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(catColor))
                    }
                    Text(
                        text = category.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = fg
                    )
                    if (badge.isNotEmpty()) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = fg.copy(alpha = if (isSelected) 0.85f else 0.65f)
                        )
                    }
                }
            }
        }
        if (onAddClick != null) {
            val shape = RoundedCornerShape(PlannerRadius.pill)
            Surface(
                shape = shape,
                color = colors.card,
                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .clip(shape)
                    .clickable(onClick = onAddClick)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "카테고리 추가",
                        tint = colors.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "추가",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
