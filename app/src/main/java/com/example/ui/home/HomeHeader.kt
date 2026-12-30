package com.example.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.EpochDays
import com.example.domain.platform.WeatherSnapshot
import com.example.domain.scheduling.TimeFormatting

private val TextShadow = Shadow(color = Color(0x55000000), blurRadius = 8f)

fun weatherLabel(code: Int): String = when (code) {
    0 -> "Clear"
    1 -> "Mostly clear"
    2 -> "Partly cloudy"
    3 -> "Cloudy"
    45, 48 -> "Foggy"
    in 51..57 -> "Drizzle"
    in 61..67 -> "Rain"
    in 71..77 -> "Snow"
    in 80..82 -> "Showers"
    85, 86 -> "Snow showers"
    in 95..99 -> "Thunderstorms"
    else -> "Weather"
}

fun weatherIcon(code: Int, isDay: Boolean): ImageVector = when (code) {
    0, 1 -> if (isDay) Icons.Filled.WbSunny else Icons.Filled.NightsStay
    2 -> Icons.Filled.WbCloudy
    3, 45, 48 -> Icons.Filled.Cloud
    in 51..67, in 80..82 -> Icons.Filled.Umbrella
    in 71..77, 85, 86 -> Icons.Filled.AcUnit
    in 95..99 -> Icons.Filled.Thunderstorm
    else -> Icons.Filled.WbCloudy
}

@Composable
fun HomeHeader(
    greeting: String,
    name: String?,
    dateLine: String,
    contextLine: String,
    nowMinutes: Int,
    weather: WeatherSnapshot?,
    weatherEnabled: Boolean,
    streakDays: Int,
    compact: Boolean,
    onWeatherClick: () -> Unit,
    onStreakClick: () -> Unit,
    onOpenProfile: () -> Unit,
    onCustomize: () -> Unit,
    onSendCheckIn: () -> Unit,
    onPersonalSetup: () -> Unit
) {
    val sky = HomePalette.sky(nowMinutes)
    val background = MaterialTheme.colorScheme.background
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 200.dp else 244.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_home_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Time-of-day color wash, then a soft fade into the page.
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(sky[0].copy(alpha = 0.78f), sky[1].copy(alpha = 0.58f))))
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.72f to Color.Transparent,
                        1f to background
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WeatherChip(weather = weather, enabled = weatherEnabled, onClick = onWeatherClick)
                Spacer(Modifier.weight(1f))
                GlassChip(
                    onClick = onStreakClick,
                    label = "$streakDays-day streak, open rewards"
                ) {
                    Icon(Icons.Filled.LocalFireDepartment, null, tint = Color(0xFFFFD166), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("$streakDays", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
                HeaderMenu(onCustomize = onCustomize, onSendCheckIn = onSendCheckIn, onPersonalSetup = onPersonalSetup)
                IconButton(onClick = onOpenProfile) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.24f))
                            .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = "Profile and settings", tint = Color.White)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = dateLine,
                    style = MaterialTheme.typography.labelLarge.copy(shadow = TextShadow),
                    color = Color.White.copy(alpha = 0.92f)
                )
                Text(
                    text = if (name != null) "$greeting, $name" else greeting,
                    style = MaterialTheme.typography.headlineLarge.copy(shadow = TextShadow),
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = contextLine,
                    style = MaterialTheme.typography.bodyMedium.copy(shadow = TextShadow),
                    color = Color.White.copy(alpha = 0.95f),
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun GlassChip(onClick: () -> Unit, label: String, content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.22f))
            .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) { content() }
}

@Composable
private fun WeatherChip(weather: WeatherSnapshot?, enabled: Boolean, onClick: () -> Unit) {
    if (weather != null) {
        GlassChip(onClick = onClick, label = "${weatherLabel(weather.weatherCode)}, ${weather.temperatureNow} degrees") {
            Icon(weatherIcon(weather.weatherCode, weather.isDay), null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                "${weather.temperatureNow}°",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                "  H ${weather.high}° · L ${weather.low}°",
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelMedium
            )
        }
    } else {
        GlassChip(onClick = onClick, label = if (enabled) "Loading weather" else "Show weather") {
            Icon(Icons.Filled.LocationOn, null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                if (enabled) "Getting weather…" else "Add weather",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun HeaderMenu(onCustomize: () -> Unit, onSendCheckIn: () -> Unit, onPersonalSetup: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = "Home options", tint = Color.White)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Customize Home") },
                leadingIcon = { Icon(Icons.Filled.Dashboard, null) },
                onClick = { open = false; onCustomize() }
            )
            DropdownMenuItem(
                text = { Text("Personal setup") },
                leadingIcon = { Icon(Icons.Filled.Tune, null) },
                onClick = { open = false; onPersonalSetup() }
            )
            DropdownMenuItem(
                text = { Text("Send me a check-in now") },
                leadingIcon = { Icon(Icons.Filled.NotificationsActive, null) },
                onClick = { open = false; onSendCheckIn() }
            )
        }
    }
}

/** What the week strip shows under each day. */
data class DayMarks(val itemCount: Int, val hasFixed: Boolean)

@Composable
fun WeekStrip(
    todayEpochDay: Long,
    selectedEpochDay: Long,
    nowMinutes: Int,
    marksFor: (Long) -> DayMarks,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val weekStart = selectedEpochDay - EpochDays.weekdayIndexMonZero(selectedEpochDay)
    val (year, month, _) = EpochDays.civil(selectedEpochDay)
    val sky = HomePalette.sky(nowMinutes)
    HomeCard(modifier = modifier, contentPadding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${TimeFormatting.MONTH_FULL.getOrElse(month - 1) { "" }} $year",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 6.dp)
            )
            Spacer(Modifier.weight(1f))
            AnimatedVisibility(visible = selectedEpochDay != todayEpochDay, enter = fadeIn(), exit = fadeOut()) {
                Pill(
                    text = "Back to today",
                    color = sky[0],
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { onSelect(todayEpochDay) }
                )
            }
            IconButton(onClick = { onSelect(selectedEpochDay - 7) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous week")
            }
            IconButton(onClick = { onSelect(selectedEpochDay + 7) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next week")
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            for (i in 0 until 7) {
                val day = weekStart + i
                val marks = marksFor(day)
                DayCell(
                    weekdayLetter = TimeFormatting.WEEKDAY_SHORT.getOrElse(i) { "" }.take(3),
                    dayNumber = EpochDays.civil(day).third,
                    isToday = day == todayEpochDay,
                    isSelected = day == selectedEpochDay,
                    isPast = day < todayEpochDay,
                    marks = marks,
                    sky = sky,
                    onClick = { onSelect(day) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DayCell(
    weekdayLetter: String,
    dayNumber: Int,
    isToday: Boolean,
    isSelected: Boolean,
    isPast: Boolean,
    marks: DayMarks,
    sky: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val textColor = when {
        isSelected -> Color.White
        isPast -> onSurface.copy(alpha = 0.45f)
        else -> onSurface
    }
    val description = buildString {
        append("$weekdayLetter $dayNumber")
        if (isToday) append(", today")
        append(", ${marks.itemCount} item${if (marks.itemCount == 1) "" else "s"}")
        if (marks.hasFixed) append(", has commitments")
    }
    Column(
        modifier = modifier
            .padding(horizontal = 2.dp)
            .widthIn(min = 40.dp)
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (isSelected) Modifier.background(Brush.verticalGradient(sky))
                else if (isToday) Modifier.border(1.5.dp, sky[0], RoundedCornerShape(16.dp))
                else Modifier
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = weekdayLetter,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) Color.White.copy(alpha = 0.9f) else textColor.copy(alpha = 0.7f)
        )
        Text(
            text = "$dayNumber",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
            color = textColor
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.height(6.dp)
        ) {
            val dotColor = if (isSelected) Color.White else sky[0]
            repeat(minOf(marks.itemCount, 3)) { index ->
                val isFixedDot = marks.hasFixed && index == 0
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .then(
                            if (isFixedDot) Modifier.border(1.2.dp, dotColor, CircleShape)
                            else Modifier.background(dotColor.copy(alpha = if (isPast && !isSelected) 0.45f else 1f))
                        )
                )
            }
        }
    }
}

/** Shared text style for big white numbers on the hero card. */
val HeroNumberStyle: TextStyle
    @Composable get() = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold)
