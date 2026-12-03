package de.simon.dankelmann.bluetoothlespam.ui.phoneStats

import android.bluetooth.le.ScanResult
import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.simon.dankelmann.bluetoothlespam.BleSpamApplication
import de.simon.dankelmann.bluetoothlespam.Helpers.AppleContinuityParser
import de.simon.dankelmann.bluetoothlespam.Interfaces.Callbacks.IBluetoothLeScanCallback
import de.simon.dankelmann.bluetoothlespam.Models.BluetoothLeScanResult
import de.simon.dankelmann.bluetoothlespam.Models.FlipperDeviceScanResult
import de.simon.dankelmann.bluetoothlespam.Models.SpamPackageScanResult
import de.simon.dankelmann.bluetoothlespam.Interfaces.Services.ScanConsumers
import de.simon.dankelmann.bluetoothlespam.Services.BluetoothLeScanForegroundService
import kotlinx.coroutines.delay
import java.time.LocalDateTime

private const val LOG_TAG = "PhoneStatsRoute"

/**
 * One row in the phone-stats list: a nearby Apple device + its currently
 * broadcast coarse state. No phone number / identity recovery — see
 * [AppleContinuityParser].
 */
data class PhoneStatsEntry(
    val address: String,
    val name: String,
    val info: AppleContinuityParser.AppleNearbyInfo?,
    val proximity: AppleContinuityParser.AppleProximityInfo?,
    val rssi: Int,
    val lastSeen: LocalDateTime,
    val manufacturerIds: List<Int> = emptyList(),
    val serviceUuids: List<String> = emptyList(),
)

/** Route entry point for the Apple "Phone stats" screen. */
@Composable
fun PhoneStatsRoute() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val devices = remember { mutableStateListOf<PhoneStatsEntry>() }
    val isScanning = remember { mutableStateOf(false) }
    val removeLostDevices = remember { mutableStateOf(true) }
    val nameCache = remember { mutableMapOf<String, String>() }

    LaunchedEffect(removeLostDevices.value) {
        while (removeLostDevices.value) {
            delay(1_000)
            val cutoff = LocalDateTime.now().minusSeconds(1)
            devices.removeAll { it.lastSeen.isBefore(cutoff) }
        }
    }

    // The start/stop intents are asynchronous: a late scan result can arrive after a stop
    // request and would otherwise latch the UI back to "scanning". Keep this state derived
    // from the scan service until the consumer is actually removed.
    LaunchedEffect(Unit) {
        val scanService = (context.applicationContext as BleSpamApplication).scanService
        while (true) {
            isScanning.value = scanService.hasConsumer(ScanConsumers.PHONE_STATS)
            delay(400)
        }
    }

    val callback = remember {
        object : IBluetoothLeScanCallback {
            override fun onScanResult(scanResult: ScanResult) {
                val parsed = try {
                    BluetoothLeScanResult.parseFromScanResult(context, scanResult)
                } catch (t: Throwable) {
                    Log.w(LOG_TAG, "Failed to parse scan result", t)
                    return
                }

                val key = parsed.address
                if (parsed.deviceName.isNotBlank()) {
                    nameCache[key] = parsed.deviceName
                }
                val scanService = (context.applicationContext as BleSpamApplication).scanService
                if (scanService.hasConsumer(ScanConsumers.PHONE_STATS)) {
                    isScanning.value = true
                }

                val apple = parsed.appleNearbyInfo
                val proximity = parsed.appleProximityInfo
                val resolvedName = parsed.deviceName
                    .ifBlank { nameCache[key] ?: "" }
                    .ifBlank { bondedDeviceName(context, key) ?: "" }

                if (apple != null || proximity != null) {
                    Log.d(LOG_TAG, "Apple device ${parsed.address} name='${parsed.deviceName}' nearby=${apple != null} proximity=${proximity?.modelName}")
                }

                val entry = PhoneStatsEntry(
                    address = key,
                    name = resolvedName,
                    info = apple,
                    proximity = proximity,
                    rssi = parsed.rssi,
                    lastSeen = LocalDateTime.now(),
                    manufacturerIds = parsed.manufacturerSpecificData.keys.toList().sorted(),
                    serviceUuids = parsed.serviceUuids.map { it.toString() }.sorted(),
                )
                upsert(devices, entry, nameCache)
            }

            override fun onFlipperDeviceDetected(flipperDeviceScanResult: FlipperDeviceScanResult, alreadyKnown: Boolean) {}
            override fun onFlipperListUpdated() {}
            override fun onSpamResultPackageDetected(spamPackageScanResult: SpamPackageScanResult, alreadyKnown: Boolean) {}
            override fun onSpamResultPackageListUpdated() {}
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val scanService = (context.applicationContext as BleSpamApplication).scanService
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    scanService.addBluetoothLeScanServiceCallback(callback)
                    isScanning.value = scanService.hasConsumer(ScanConsumers.PHONE_STATS)
                }
                Lifecycle.Event.ON_PAUSE -> scanService.removeBluetoothLeScanServiceCallback(callback)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val scanning by isScanning
    val pairedAddresses = remember(scanning, devices.size) { bondedDeviceAddresses(context) }

    PhoneStatsScreen(
        isScanning = scanning,
        devices = devices,
        pairedAddresses = pairedAddresses,
        removeLostDevices = removeLostDevices.value,
        onRemoveLostDevicesChanged = { removeLostDevices.value = it },
        onToggleClicked = { onToggleButtonClicked(context, isScanning) },
        onClearClicked = { devices.clear() }
    )
}

private fun upsert(
    list: SnapshotStateList<PhoneStatsEntry>,
    entry: PhoneStatsEntry,
    nameCache: MutableMap<String, String>
) {
    val oldIndex = list.indexOfFirst { it.address == entry.address }
    if (oldIndex != -1) {
        val existing = list[oldIndex]
        val name = entry.name.ifBlank { existing.name }
        if (name.isNotBlank()) nameCache[entry.address] = name
        list[oldIndex] = entry.copy(
            name = name,
            info = entry.info ?: existing.info,
            proximity = entry.proximity ?: existing.proximity,
            manufacturerIds = if (entry.manufacturerIds.isNotEmpty()) entry.manufacturerIds else existing.manufacturerIds,
            serviceUuids = if (entry.serviceUuids.isNotEmpty()) entry.serviceUuids else existing.serviceUuids,
        )
    } else {
        if (entry.name.isNotBlank()) nameCache[entry.address] = entry.name
        list.add(entry)
    }
}

private fun bondedDeviceName(context: Context, address: String): String? {
    return try {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager
        manager?.adapter?.bondedDevices?.firstOrNull { it.address == address }?.name?.takeIf { it.isNotBlank() }
    } catch (_: SecurityException) {
        null
    } catch (_: Throwable) {
        null
    }
}

private fun bondedDeviceAddresses(context: Context): Set<String> {
    return try {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager
        manager?.adapter?.bondedDevices?.map { it.address }?.toSet() ?: emptySet()
    } catch (_: SecurityException) {
        emptySet()
    } catch (_: Throwable) {
        emptySet()
    }
}

private fun onToggleButtonClicked(context: Context, isScanning: androidx.compose.runtime.MutableState<Boolean>) {
    val scanService = (context.applicationContext as BleSpamApplication).scanService
    if (scanService.hasConsumer(ScanConsumers.PHONE_STATS)) {
        BluetoothLeScanForegroundService.stopService(context, ScanConsumers.PHONE_STATS)
        isScanning.value = false
    } else {
        BluetoothLeScanForegroundService.startService(context, ScanConsumers.PHONE_STATS)
        isScanning.value = true
    }
}
