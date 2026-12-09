package de.simon.dankelmann.bluetoothlespam.ui.advertisement

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.icons.SfSymbol
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import de.simon.dankelmann.bluetoothlespam.Enums.AdvertisementQueueMode
import de.simon.dankelmann.bluetoothlespam.Enums.AdvertisementSetRange
import de.simon.dankelmann.bluetoothlespam.Enums.AdvertisementSetType
import de.simon.dankelmann.bluetoothlespam.Enums.AdvertisementState
import de.simon.dankelmann.bluetoothlespam.Enums.AdvertisementTarget
import de.simon.dankelmann.bluetoothlespam.Enums.getDrawableId
import de.simon.dankelmann.bluetoothlespam.Models.AdvertisementSet
import de.simon.dankelmann.bluetoothlespam.Models.AdvertisementSetList
import de.simon.dankelmann.bluetoothlespam.R
import de.simon.dankelmann.bluetoothlespam.ui.theme.AppGlassCard
import de.simon.dankelmann.bluetoothlespam.ui.theme.AppIosCheckbox
import de.simon.dankelmann.bluetoothlespam.ui.theme.LocalExtendedColors
import de.simon.dankelmann.bluetoothlespam.ui.theme.SpecterTopAppBarClearance
import de.simon.dankelmann.bluetoothlespam.ui.theme.StatusBadge
import de.simon.dankelmann.bluetoothlespam.ui.theme.StatusTone
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonLayout
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl

@Composable
fun AdvertisementScreen(
    isAdvertising: Boolean,
    target: AdvertisementTarget,
    collectionTitle: String,
    collectionSubtitle: String,
    collectionHint: String,
    currentSetTitle: String,
    currentSetSubtitle: String,
    queueMode: AdvertisementQueueMode,
    isLoadingSets: Boolean,
    advertisementSetLists: List<AdvertisementSetList>,
    revision: Int,
    onPlayClicked: () -> Unit,
    onQueueModeSelected: (AdvertisementQueueMode) -> Unit,
    onSetRowClicked: (groupIndex: Int, childIndex: Int, AdvertisementSet) -> Unit,
    onSetCheckedChanged: (AdvertisementSet, Boolean) -> Unit,
    onGroupCheckedChanged: (AdvertisementSetList, Boolean) -> Unit,
    allowCustomSwiftPairNames: Boolean,
    onRenameSwiftPairDevice: (AdvertisementSet, String) -> Unit,
) {
    val expandedGroups = remember(advertisementSetLists) {
        mutableStateMapOf<Int, Boolean>().apply {
            if (advertisementSetLists.size == 1) put(0, true)
        }
    }
    var editingSwiftPairSet by remember { mutableStateOf<AdvertisementSet?>(null) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().padding(top = SpecterTopAppBarClearance)) {
            HeaderSection(
                isAdvertising = isAdvertising,
                target = target,
                collectionTitle = collectionTitle,
                collectionSubtitle = collectionSubtitle,
                collectionHint = collectionHint,
                currentSetTitle = currentSetTitle,
                currentSetSubtitle = currentSetSubtitle,
                queueMode = queueMode,
                onPlayClicked = onPlayClicked,
                onQueueModeSelected = onQueueModeSelected,
            )

            if (isLoadingSets) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    advertisementSetLists.forEachIndexed { groupIndex, list ->
                        item(key = "group-$groupIndex-$revision") {
                            GroupHeaderRow(
                                list = list,
                                expanded = expandedGroups[groupIndex] == true,
                                onToggleExpanded = { expandedGroups[groupIndex] = expandedGroups[groupIndex] != true },
                                onGroupCheckedChanged = { checked -> onGroupCheckedChanged(list, checked) },
                            )
                        }

                        if (expandedGroups[groupIndex] == true) {
                            items(list.advertisementSets, key = { "set-$groupIndex-${it.id}-$revision" }) { set ->
                                val childIndex = list.advertisementSets.indexOf(set)
                                SetRow(
                                    set = set,
                                    onClick = { onSetRowClicked(groupIndex, childIndex, set) },
                                    onCheckedChanged = { checked -> onSetCheckedChanged(set, checked) },
                                    showEditButton = allowCustomSwiftPairNames &&
                                        set.type == AdvertisementSetType.ADVERTISEMENT_TYPE_SWIFT_PAIRING,
                                    onEditClicked = { editingSwiftPairSet = set },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val renameTarget = editingSwiftPairSet
    RenameSwiftPairDeviceDialog(
        set = renameTarget,
        onConfirm = { newName ->
            if (renameTarget != null) onRenameSwiftPairDevice(renameTarget, newName)
            editingSwiftPairSet = null
        },
        onDismiss = { editingSwiftPairSet = null },
    )
}

@Composable
private fun HeaderSection(
    isAdvertising: Boolean,
    target: AdvertisementTarget,
    collectionTitle: String,
    collectionSubtitle: String,
    collectionHint: String,
    currentSetTitle: String,
    currentSetSubtitle: String,
    queueMode: AdvertisementQueueMode,
    onPlayClicked: () -> Unit,
    onQueueModeSelected: (AdvertisementQueueMode) -> Unit,
) {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.advertisingdevices))
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = LottieConstants.IterateForever,
        isPlaying = isAdvertising,
    )

    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppGlassCard(contentPadding = PaddingValues(20.dp)) {
            if (isAdvertising) {
                StatusBadge(label = "Advertising", tone = StatusTone.WARNING, modifier = Modifier.padding(bottom = 8.dp))
            }
            LottieAnimation(
                composition = composition,
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(96.dp),
            )
            Text(text = collectionTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(text = collectionSubtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // Hints are optional (most collections have none); only show real ones. The old
            // "-" placeholder rendered as a stray grey pill under the subtitle.
            if (collectionHint != "-" && collectionHint.isNotBlank()) {
                Text(text = collectionHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlasmioSegmentedControl(
                    items = listOf(
                        AdvertisementQueueMode.ADVERTISEMENT_QUEUE_MODE_LINEAR to "Linear",
                        AdvertisementQueueMode.ADVERTISEMENT_QUEUE_MODE_RANDOM to "Random",
                    ),
                    selected = queueMode,
                    onSelected = onQueueModeSelected,
                    modifier = Modifier.weight(1f),
                )
                GlasmioIconButton(onClick = onPlayClicked) {
                    SfIcon(
                        symbol = if (isAdvertising) SfSymbol.PauseFilled else SfSymbol.PlayFilled,
                        contentDescription = if (isAdvertising) "Stop advertising" else "Start advertising",
                    )
                }
            }
        }

        AppGlassCard(contentPadding = PaddingValues(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(painter = painterResource(target.getDrawableId()), contentDescription = null, modifier = Modifier.size(26.dp))
                    }
                }
                Column(modifier = Modifier.padding(start = 12.dp)) {
                    Text(text = "Currently set", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (currentSetTitle == "-") {
                        // Placeholder bars read as broken content; state it plainly instead.
                        Text(
                            text = "Nothing playing",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    } else {
                        Text(text = currentSetTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                    if (currentSetSubtitle != "-") {
                        Text(text = currentSetSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupHeaderRow(
    list: AdvertisementSetList,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onGroupCheckedChanged: (Boolean) -> Unit,
) {
    val rotation by animateFloatAsState(targetValue = if (expanded) 180f else 0f, label = "chevron")
    val checkedCount = list.advertisementSets.count { it.isChecked }
    val checkedState = when {
        checkedCount == 0 -> ToggleableState.Off
        checkedCount == list.advertisementSets.size -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }
    val titleColor = if (list.currentlyAdvertising) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface

    AppGlassCard(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpanded)
                .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIosCheckbox(
                checked = checkedState == ToggleableState.On,
                indeterminate = checkedState == ToggleableState.Indeterminate,
                onCheckedChange = { onGroupCheckedChanged(checkedState != ToggleableState.On) },
            )
            Text(
                text = list.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                modifier = Modifier.weight(1f).padding(start = 4.dp),
            )
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.rotate(rotation).padding(end = 8.dp),
            )
        }
    }
}

@Composable
private fun SetRow(
    set: AdvertisementSet,
    onClick: () -> Unit,
    onCheckedChanged: (Boolean) -> Unit,
    showEditButton: Boolean,
    onEditClicked: () -> Unit,
) {
    val extendedColors = LocalExtendedColors.current
    val titleColor = when {
        set.currentlyAdvertising && set.advertisementState == AdvertisementState.ADVERTISEMENT_STATE_SUCCEEDED -> extendedColors.success
        set.currentlyAdvertising && set.advertisementState == AdvertisementState.ADVERTISEMENT_STATE_FAILED -> extendedColors.warning
        set.currentlyAdvertising -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }

    AppGlassCard(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = 12.dp, top = 2.dp, bottom = 2.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIosCheckbox(
                checked = set.isChecked,
                onCheckedChange = onCheckedChanged,
                modifier = Modifier.padding(start = 6.dp),
            )
            Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                Text(text = set.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = titleColor)
                Text(text = advertisementSetSubtitle(set), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (showEditButton) {
                GlasmioIconButton(onClick = onEditClicked, size = 40.dp) {
                    Icon(imageVector = Icons.Filled.Edit, contentDescription = "Edit device name")
                }
            }
        }
    }
}

@Composable
private fun RenameSwiftPairDeviceDialog(
    set: AdvertisementSet?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val visible = set != null
    val maxNameLength = 20
    var name by remember(set) { mutableStateOf(set?.title ?: "") }

    GlasmioAlertDialog(
        onDismissRequest = onDismiss,
        title = "Edit Device Name",
        visible = visible,
        buttonLayout = GlasmioAlertButtonLayout.SideBySide,
        buttons = listOf(
            GlasmioAlertButtonSpec(
                label = "Cancel",
                role = GlasmioAlertButtonRole.Cancel,
                onClick = onDismiss,
            ),
            GlasmioAlertButtonSpec(
                label = "Save",
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name.trim()) },
            ),
        ),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GlasmioTextField(
                value = name,
                onValueChange = { if (it.length <= maxNameLength) name = it },
                placeholder = "Device name",
                modifier = Modifier.fillMaxWidth(),
            )
            Text("${name.length}/$maxNameLength", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

internal fun advertisementSetSubtitle(advertisementSet: AdvertisementSet): String {
    val type = when (advertisementSet.type) {
        AdvertisementSetType.ADVERTISEMENT_TYPE_UNDEFINED -> "Undefined"
        AdvertisementSetType.ADVERTISEMENT_TYPE_SWIFT_PAIRING -> "Swift Pairing"
        AdvertisementSetType.ADVERTISEMENT_TYPE_FAST_PAIRING_DEVICE -> "Fast Pairing Device"
        AdvertisementSetType.ADVERTISEMENT_TYPE_FAST_PAIRING_PHONE_SETUP -> "Fast Pairing Phone Setup"
        AdvertisementSetType.ADVERTISEMENT_TYPE_FAST_PAIRING_NON_PRODUCTION -> "Fast Pairing Non Production"
        AdvertisementSetType.ADVERTISEMENT_TYPE_FAST_PAIRING_DEBUG -> "Fast Pairing Debug"
        AdvertisementSetType.ADVERTISEMENT_TYPE_CONTINUITY_NEW_DEVICE -> "New Device Popup"
        AdvertisementSetType.ADVERTISEMENT_TYPE_CONTINUITY_NOT_YOUR_DEVICE -> "Not your Device Popup"
        AdvertisementSetType.ADVERTISEMENT_TYPE_CONTINUITY_NEW_AIRTAG -> "New Airtag Popup"
        AdvertisementSetType.ADVERTISEMENT_TYPE_CONTINUITY_ACTION_MODALS -> "iOS Action Modal"
        AdvertisementSetType.ADVERTISEMENT_TYPE_CONTINUITY_IOS_17_CRASH -> "iOS 17 Crash"
        AdvertisementSetType.ADVERTISEMENT_TYPE_EASY_SETUP_WATCH -> "Easy Setup Watch"
        AdvertisementSetType.ADVERTISEMENT_TYPE_EASY_SETUP_BUDS -> "Easy Setup Buds"
        AdvertisementSetType.ADVERTISEMENT_TYPE_LOVESPOUSE_PLAY -> "Lovespouse Play"
        AdvertisementSetType.ADVERTISEMENT_TYPE_LOVESPOUSE_STOP -> "Lovespouse Stop"
        AdvertisementSetType.ADVERTISEMENT_TYPE_YANDEX -> "Yandex"
        AdvertisementSetType.ADVERTISEMENT_TYPE_XIAOMI_QUICK_CONNECT -> "Xiaomi Quick Connect"
    }

    val range = when (advertisementSet.range) {
        AdvertisementSetRange.ADVERTISEMENTSET_RANGE_CLOSE -> "Close"
        AdvertisementSetRange.ADVERTISEMENTSET_RANGE_MEDIUM -> "Medium"
        AdvertisementSetRange.ADVERTISEMENTSET_RANGE_FAR -> "Far"
        AdvertisementSetRange.ADVERTISEMENTSET_RANGE_UNKNOWN -> "Unknown"
    }

    return "Type: $type, Range: $range"
}
