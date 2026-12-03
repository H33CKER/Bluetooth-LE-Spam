package de.simon.dankelmann.bluetoothlespam.ui.phoneStats

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import io.github.neoruaa.glasmio.ui.GlasmioSwitch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.simon.dankelmann.bluetoothlespam.ui.theme.AppEmptyState
import de.simon.dankelmann.bluetoothlespam.ui.theme.AppGlassCard
import de.simon.dankelmann.bluetoothlespam.ui.theme.FloatingNavBarClearance
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDateTime

private enum class NearbyFilter(val label: String) {
    ALL("All"),
    NAMED("Named"),
    APPLE("Apple"),
    PAIRED("Paired"),
}

private enum class NearbySort(val label: String) {
    RSSI("Signal strength"),
    DISCOVERY("Discovery order"),
}

@Composable
fun PhoneStatsScreen(
    isScanning: Boolean,
    devices: List<PhoneStatsEntry>,
    pairedAddresses: Set<String> = emptySet(),
    removeLostDevices: Boolean = true,
    onRemoveLostDevicesChanged: (Boolean) -> Unit = {},
    onToggleClicked: () -> Unit,
    onClearClicked: () -> Unit,
) {
    var nowEpochSecond by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
    LaunchedEffect(isScanning, devices.isNotEmpty()) {
        if (isScanning || devices.isNotEmpty()) {
            while (true) {
                nowEpochSecond = System.currentTimeMillis() / 1000
                delay(1_000)
            }
        }
    }
    var selectedFilter by remember { mutableStateOf(NearbyFilter.ALL) }
    var selectedSort by remember { mutableStateOf(NearbySort.RSSI) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val displayedDevices = remember(devices, selectedFilter, selectedSort, pairedAddresses, nowEpochSecond) {
        val filtered = devices.filter { entry ->
            when (selectedFilter) {
                NearbyFilter.ALL -> true
                NearbyFilter.NAMED -> entry.name.isNotBlank()
                NearbyFilter.APPLE -> entry.info != null || entry.proximity != null
                NearbyFilter.PAIRED -> entry.address in pairedAddresses
            }
        }
        when (selectedSort) {
            NearbySort.RSSI -> filtered.sortedByDescending { it.rssi }
            NearbySort.DISCOVERY -> filtered
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp,
            bottom = FloatingNavBarClearance + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Nearby",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            )
        }
        item {
            AppGlassCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Nearby Devices", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${displayedDevices.size} visible · ${if (isScanning) "scanning" else "paused"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlasmioMenu(
                            expanded = sortMenuExpanded,
                            onExpandedChange = { sortMenuExpanded = it },
                            itemCount = NearbySort.entries.size,
                            menuWidth = 210.dp,
                            anchor = { open ->
                                GlasmioIconButton(onClick = open, size = 40.dp) {
                                    Icon(imageVector = Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort", modifier = Modifier.size(20.dp))
                                }
                            },
                        ) { backdrop, close ->
                            NearbySort.entries.forEach { mode ->
                                GlasmioMenuItem(
                                    title = mode.label,
                                    onClick = {
                                        selectedSort = mode
                                        close()
                                    },
                                    systemName = if (selectedSort == mode) "checkmark" else null,
                                    backdrop = backdrop,
                                )
                            }
                        }
                        GlasmioIconButton(onClick = onClearClicked, size = 40.dp) {
                            Icon(imageVector = Icons.Filled.Refresh, contentDescription = "Clear", modifier = Modifier.size(20.dp))
                        }
                        GlasmioIconButton(onClick = onToggleClicked, size = 40.dp) {
                            Icon(
                                imageVector = if (isScanning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isScanning) "Stop" else "Scan",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                GlasmioSegmentedControl(
                    items = NearbyFilter.entries.map { it to it.label },
                    selected = selectedFilter,
                    onSelected = { selectedFilter = it },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Remove lost devices", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            "Hide devices when signal is lost",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    GlasmioSwitch(checked = removeLostDevices, onCheckedChange = onRemoveLostDevicesChanged)
                }
            }
        }

        if (displayedDevices.isEmpty()) {
            item {
                AppGlassCard(contentPadding = PaddingValues(16.dp)) {
                    AppEmptyState(
                        title = when {
                            !isScanning -> "Scanning paused"
                            devices.isEmpty() -> "No nearby devices yet"
                            else -> "No matching devices"
                        },
                        message = when {
                            !isScanning -> "Tap play to scan for nearby devices."
                            devices.isEmpty() -> "Keep scanning and nearby BLE devices will appear here."
                            else -> "Try a different filter."
                        },
                    )
                }
            }
        } else {
            items(items = displayedDevices, key = { it.address }) { entry ->
                val ageSeconds = Duration.between(entry.lastSeen, LocalDateTime.now()).seconds
                PhoneStatsCard(entry, isStale = ageSeconds >= 3)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhoneStatsCard(entry: PhoneStatsEntry, isStale: Boolean) {
    var expanded by remember(entry.address) { mutableStateOf(false) }
    val info = entry.info
    val proximity = entry.proximity
    val title = proximity?.modelName ?: entry.name.ifBlank {
        when {
            entry.info != null -> "Apple Device (Nearby Info)"
            else -> "Unknown device"
        }
    }

    AppGlassCard(
        onClick = { expanded = !expanded },
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth().animateContentSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (entry.name.isBlank() && proximity == null && info == null) {
                        Text(text = entry.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (proximity != null) {
                        val gen = proximity.generation?.let { " · Gen $it" } ?: ""
                        Text(
                            text = "${if (proximity.isAirPods) "AirPods" else "Not AirPods"} (${proximity.deviceFamily})$gen",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (proximity != null && entry.name.isNotBlank() && entry.name != proximity.modelName) {
                        Text(text = entry.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (info != null) {
                    StatePill(info.state, info.isKnownState)
                } else if (proximity != null) {
                    StatePill(if (proximity.isKnownModel) "Detected" else "Apple", proximity.isKnownModel)
                }
            }

            Text(
                text = when {
                    proximity != null -> buildProximitySummary(proximity)
                    isStale -> "Signal lost · last ${entry.rssi} dBm"
                    else -> "RSSI ${entry.rssi} dBm"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (isStale) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )

            if (expanded) {
                Text(
                    text = entry.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )

                if (proximity != null) {
                    Text(
                        text = "Model 0x%04X · lid ${proximity.lidState} · color 0x%02X".format(proximity.modelCode, proximity.colorCode ?: 0),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FlagChip("Left in ear", proximity.isLeftInEar)
                        FlagChip("Right in ear", proximity.isRightInEar)
                        FlagChip("Left charging", proximity.isLeftCharging)
                        FlagChip("Right charging", proximity.isRightCharging)
                        FlagChip("Case charging", proximity.isCaseCharging)
                    }
                }

                if (info != null) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FlagChip("On home screen", info.isOnHomeScreen)
                        FlagChip("Not on lock screen", !info.isOnLockScreen && info.isKnownState)
                        FlagChip("Locked", info.isOnLockScreen)
                        FlagChip("Screen off", info.isScreenOff)
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FlagChip("Incoming call", info.isIncomingCall)
                        FlagChip("Outgoing call", info.isOutgoingCall)
                        FlagChip("Calling", info.isCalling)
                        FlagChip("Idle", info.isIdle)
                    }
                    Text(
                        text = if (isStale) "Signal lost · last RSSI ${entry.rssi} dBm · status 0x%02x · wifi 0x%02x".format(info.rawStatus, info.rawWifiByte)
                        else "RSSI ${entry.rssi} dBm · status 0x%02x · wifi 0x%02x".format(info.rawStatus, info.rawWifiByte),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isStale) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                } else {
                    Text(
                        text = if (isStale) "Signal lost · last RSSI ${entry.rssi} dBm" else "RSSI ${entry.rssi} dBm",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isStale) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    if (entry.manufacturerIds.isNotEmpty()) {
                        Text(
                            text = "Manufacturer IDs: " + entry.manufacturerIds.joinToString { "0x%04X".format(it) },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    if (entry.serviceUuids.isNotEmpty()) {
                        Text(
                            text = "Services: " + entry.serviceUuids.joinToString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun buildProximitySummary(proximity: de.simon.dankelmann.bluetoothlespam.Helpers.AppleContinuityParser.AppleProximityInfo): String {
    fun pct(value: Int?, charging: Boolean): String {
        val base = value?.let { "$it%" } ?: "?"
        return if (charging) "$base (Charging)" else base
    }
    return "L ${pct(proximity.leftBatteryPercent, proximity.isLeftCharging)} · R ${pct(proximity.rightBatteryPercent, proximity.isRightCharging)} · Case ${pct(proximity.caseBatteryPercent, proximity.isCaseCharging)}"
}

@Composable
private fun StatePill(state: String, known: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (known) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text = state,
            style = MaterialTheme.typography.labelMedium,
            color = if (known) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun FlagChip(label: String, active: Boolean) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
