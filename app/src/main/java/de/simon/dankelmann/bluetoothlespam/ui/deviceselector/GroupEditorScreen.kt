package de.simon.dankelmann.bluetoothlespam.ui.deviceselector

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import de.simon.dankelmann.bluetoothlespam.Database.Dao.CollectionWithLists
import de.simon.dankelmann.bluetoothlespam.Database.Entities.AdvertisementSetListEntity
import de.simon.dankelmann.bluetoothlespam.ui.theme.AppGlassCard
import de.simon.dankelmann.bluetoothlespam.ui.theme.AppIosCheckbox
import de.simon.dankelmann.bluetoothlespam.ui.theme.FloatingNavBarClearance
import de.simon.dankelmann.bluetoothlespam.ui.theme.SpecterTopAppBarClearance
import io.github.neoruaa.glasmio.ui.GlasmioButton

@Composable
fun GroupEditorScreen(
    groupName: String,
    onGroupNameChanged: (String) -> Unit,
    collections: List<CollectionWithLists>,
    selectedListIds: Set<Int>,
    onToggleCollection: (CollectionWithLists) -> Unit,
    onToggleList: (AdvertisementSetListEntity) -> Unit,
    onSave: () -> Unit,
) {
    val expandedCollections = remember { mutableStateMapOf<Int, Boolean>() }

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
                text = "Create a custom group",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        item {
            AppGlassCard(contentPadding = PaddingValues(16.dp)) {
                OutlinedTextField(
                    value = groupName,
                    onValueChange = onGroupNameChanged,
                    label = { Text("Group name") },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
        }

        items(collections, key = { it.collection.id }) { collectionWithLists ->
            val listIds = collectionWithLists.lists.map { it.id }
            val checkedCount = listIds.count { it in selectedListIds }
            val checkedState = when {
                checkedCount == 0 -> ToggleableState.Off
                checkedCount == listIds.size -> ToggleableState.On
                else -> ToggleableState.Indeterminate
            }
            val expanded = expandedCollections[collectionWithLists.collection.id] == true
            val rotation by animateFloatAsState(targetValue = if (expanded) 180f else 0f, label = "chevron")

            AppGlassCard(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandedCollections[collectionWithLists.collection.id] = !expanded }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIosCheckbox(
                        checked = checkedState == ToggleableState.On,
                        indeterminate = checkedState == ToggleableState.Indeterminate,
                        onCheckedChange = { onToggleCollection(collectionWithLists) },
                    )
                    Text(
                        text = collectionWithLists.collection.title,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f).padding(start = 12.dp),
                    )
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.rotate(rotation).padding(end = 8.dp),
                    )
                }

                if (expanded) {
                    Column(modifier = Modifier.padding(start = 24.dp, bottom = 8.dp)) {
                        collectionWithLists.lists.forEach { list ->
                            val checked = list.id in selectedListIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleList(list) }
                                    .padding(vertical = 2.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppIosCheckbox(
                                    checked = checked,
                                    onCheckedChange = { onToggleList(list) },
                                )
                                Text(
                                    text = list.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(start = 12.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            GlasmioButton(
                onClick = onSave,
                enabled = groupName.isNotBlank() && selectedListIds.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Save group")
            }
        }
    }
}
