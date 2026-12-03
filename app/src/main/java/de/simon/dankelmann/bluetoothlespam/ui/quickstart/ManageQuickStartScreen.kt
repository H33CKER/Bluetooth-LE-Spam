package de.simon.dankelmann.bluetoothlespam.ui.quickstart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.simon.dankelmann.bluetoothlespam.ui.theme.AppGlassCard
import de.simon.dankelmann.bluetoothlespam.ui.theme.FloatingNavBarClearance
import de.simon.dankelmann.bluetoothlespam.ui.theme.SpecterTopAppBarClearance
import io.github.neoruaa.glasmio.ui.GlasmioSwitch

/** A pickable row on the Manage Quick Start screen -- one per premade or custom group. */
data class QuickStartPickerItem(
    val id: Int,
    val title: String,
    val isQuickStart: Boolean,
)

@Composable
fun ManageQuickStartScreen(
    premadeGroups: List<QuickStartPickerItem>,
    customGroups: List<QuickStartPickerItem>,
    onToggle: (QuickStartPickerItem) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = SpecterTopAppBarClearance + 12.dp,
            bottom = FloatingNavBarClearance + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Choose which groups appear on the Start screen.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        if (premadeGroups.isNotEmpty()) {
            item { SectionLabel("Premade groups") }
            items(premadeGroups, key = { "premade-${it.id}" }) { item -> PickerRow(item, onToggle) }
        }

        if (customGroups.isNotEmpty()) {
            item { SectionLabel("Custom groups") }
            items(customGroups, key = { "custom-${it.id}" }) { item -> PickerRow(item, onToggle) }
        }

        if (premadeGroups.isEmpty() && customGroups.isEmpty()) {
            item {
                AppGlassCard {
                    Text(
                        text = "No groups available yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )
}

@Composable
private fun PickerRow(item: QuickStartPickerItem, onToggle: (QuickStartPickerItem) -> Unit) {
    AppGlassCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            GlasmioSwitch(
                checked = item.isQuickStart,
                onCheckedChange = { onToggle(item) },
            )
        }
    }
}
