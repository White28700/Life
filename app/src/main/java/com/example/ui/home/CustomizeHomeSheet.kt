package com.example.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.UserPreferences
import com.example.domain.scheduling.HomeMode

/**
 * Lets the user reorder, show/hide and simplify Home. Every change is saved right away
 * (DataStore), so the layout survives restarts and is included in backups.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizeHomeSheet(
    prefs: UserPreferences,
    mode: HomeMode,
    onDismiss: () -> Unit,
    onUpdateLayout: (List<String>, Set<String>, Set<String>, Boolean) -> Unit,
    onEnableWeather: () -> Unit,
    onDisableWeather: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val order = run {
        val saved = prefs.homeSectionOrder.mapNotNull { HomeSection.fromId(it) }.distinct()
        if (saved.isEmpty()) HomeLayout.defaultOrder(mode) else saved + HomeSection.entries.filter { it !in saved }
    }
    val hidden = prefs.homeHiddenSections
    val collapsed = prefs.homeCollapsedSections

    fun save(
        newOrder: List<HomeSection> = order,
        newHidden: Set<String> = hidden,
        simple: Boolean = prefs.homeSimpleMode
    ) = onUpdateLayout(newOrder.map { it.id }, newHidden, collapsed, simple)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, modifier = Modifier.statusBarsPadding()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("Customize Home", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "Choose what you see and in what order. Until you change the order, Home rearranges " +
                    "itself for morning, daytime and evening.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            ToggleRow(
                title = "Simple layout",
                subtitle = "Just Now, Up next and priorities",
                checked = prefs.homeSimpleMode,
                onChange = { save(simple = it) }
            )
            ToggleRow(
                title = "Weather",
                subtitle = "Uses your approximate location · free Open-Meteo service",
                checked = prefs.weatherEnabled,
                onChange = { if (it) onEnableWeather() else onDisableWeather() }
            )
            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            Text(
                "Sections",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (prefs.homeSimpleMode) {
                Text(
                    "Turn off Simple layout to arrange every section.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            order.forEachIndexed { index, section ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(section.title, style = MaterialTheme.typography.titleSmall)
                        Text(section.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(
                        enabled = index > 0 && !prefs.homeSimpleMode,
                        onClick = { save(newOrder = order.toMutableList().apply { add(index - 1, removeAt(index)) }) }
                    ) { Icon(Icons.Filled.KeyboardArrowUp, "Move ${section.title} up") }
                    IconButton(
                        enabled = index < order.lastIndex && !prefs.homeSimpleMode,
                        onClick = { save(newOrder = order.toMutableList().apply { add(index + 1, removeAt(index)) }) }
                    ) { Icon(Icons.Filled.KeyboardArrowDown, "Move ${section.title} down") }
                    Spacer(Modifier.width(4.dp))
                    Switch(
                        checked = section.id !in hidden,
                        enabled = section != HomeSection.NOW,
                        onCheckedChange = { show ->
                            save(newHidden = if (show) hidden - section.id else hidden + section.id)
                        }
                    )
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Briefing shows", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            BriefingItem.entries.forEach { item ->
                ToggleRow(
                    title = item.title,
                    subtitle = null,
                    checked = item.id !in hidden,
                    onChange = { show -> save(newHidden = if (show) hidden - item.id else hidden + item.id) }
                )
            }

            TextButton(
                onClick = { onUpdateLayout(emptyList(), emptySet(), emptySet(), false) },
                modifier = Modifier.padding(top = 8.dp)
            ) { Text("Reset Home to default") }
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
