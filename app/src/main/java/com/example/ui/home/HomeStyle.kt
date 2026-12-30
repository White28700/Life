package com.example.ui.home

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.TaskCategory
import com.example.domain.scheduling.PlanTimelineItem
import com.example.domain.scheduling.TimeFormatting

/**
 * Home's visual language: bold, warm time-of-day gradients, a deep "ink" hero card, and
 * saturated category colors. Scoped to Home for now so other pages keep their current look.
 */
object HomePalette {
    val Ink = Color(0xFF15122B)
    val InkRaised = Color(0xFF221D42)
    val OnInk = Color(0xFFF7F5FF)
    val OnInkMuted = Color(0xFFB9B3D9)
    val Mint = Color(0xFF34D399)
    val MintDeep = Color(0xFF10B981)
    val Amber = Color(0xFFFFB020)
    val Coral = Color(0xFFFF6B5B)

    /** Sunrise, daytime, dusk and night gradients. */
    fun sky(nowMinutes: Int): List<Color> = when (nowMinutes / 60) {
        in 5..10 -> listOf(Color(0xFFFF7A59), Color(0xFFFFB457))
        in 11..16 -> listOf(Color(0xFF12B3A8), Color(0xFF3E7BFA))
        in 17..20 -> listOf(Color(0xFF7B5CFF), Color(0xFFFF5C93))
        else -> listOf(Color(0xFF2A2170), Color(0xFF7446E0))
    }

    fun skyBrush(nowMinutes: Int): Brush = Brush.linearGradient(sky(nowMinutes))

    fun categoryColor(category: TaskCategory): Color = when (category) {
        TaskCategory.ROUTINE -> Color(0xFF7B5CFF)
        TaskCategory.WORK -> Color(0xFF12A89D)
        TaskCategory.SCHOOL -> Color(0xFFFF7A2F)
        TaskCategory.HOUSEHOLD -> Color(0xFF6BAA2E)
        TaskCategory.PERSONAL -> Color(0xFFF2508B)
        TaskCategory.MEAL -> Color(0xFFF59E0B)
        TaskCategory.WELLNESS -> Color(0xFF1FA8E0)
    }
}

/** Short, human label for what kind of thing an item is. */
fun itemKindLabel(item: PlanTimelineItem): String = when {
    item.routineName != null -> item.routineName
    item.category == TaskCategory.SCHOOL -> "Class"
    item.category == TaskCategory.WORK -> "Work"
    item.category == TaskCategory.MEAL -> "Meal"
    else -> item.category.label
}

fun itemColor(item: PlanTimelineItem): Color =
    if (item.routineId != null) HomePalette.categoryColor(TaskCategory.ROUTINE)
    else HomePalette.categoryColor(item.category)

fun timeRange(item: PlanTimelineItem): String =
    "${TimeFormatting.formatMinutesOfDay(item.startTimeMinutes)} – " +
        TimeFormatting.formatMinutesOfDay(item.startTimeMinutes + item.estimatedMinutes)

/** "45 min", "1h 10m". */
fun friendlyDuration(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60}h"
    else -> "${minutes / 60}h ${minutes % 60}m"
}

/** Rounded, softly outlined surface used by every Home section. */
@Composable
fun HomeCard(
    modifier: Modifier = Modifier,
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        shadowElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .padding(contentPadding)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

/** Title row for a section; tapping the title collapses or expands it. */
@Composable
fun SectionHeader(
    title: String,
    icon: ImageVector,
    tint: Color,
    collapsed: Boolean,
    onToggleCollapsed: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .clickable(
                    role = Role.Button,
                    onClickLabel = if (collapsed) "Expand $title" else "Collapse $title",
                    onClick = onToggleCollapsed
                )
                .heightIn(min = 40.dp)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(icon = icon, tint = tint, size = 32.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = if (collapsed) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        trailing?.invoke()
    }
}

@Composable
fun IconBadge(icon: ImageVector, tint: Color, size: Dp = 36.dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.34f))
            .background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.56f))
    }
}

/** Small rounded label. */
@Composable
fun Pill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    textColor: Color = color,
    filled: Boolean = false,
    leading: ImageVector? = null
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(if (filled) color else color.copy(alpha = 0.15f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            Icon(leading, contentDescription = null, tint = textColor, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = textColor
        )
    }
}
