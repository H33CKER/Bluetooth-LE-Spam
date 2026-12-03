package de.simon.dankelmann.bluetoothlespam.Models

import android.Manifest
import android.bluetooth.le.ScanResult
import android.content.Context
import android.os.ParcelUuid
import androidx.core.util.forEach
import de.simon.dankelmann.bluetoothlespam.Helpers.AppleContinuityParser
import de.simon.dankelmann.bluetoothlespam.PermissionCheck.PermissionCheck
import java.time.LocalDateTime

open class BluetoothLeScanResult {
    private val logTag = "BluetoothLeScanResult"
    var deviceName = ""
    var address = ""
    var scanRecord = byteArrayOf()
    var rssi = 0
    var firstSeen = LocalDateTime.now()
    var lastSeen = LocalDateTime.now()
    private val _serviceUuids = mutableListOf<ParcelUuid>()
    private val _manufacturerSpecificData = mutableMapOf<Int, ByteArray>()
    
    val serviceUuids: List<ParcelUuid>
        get() = _serviceUuids

    val manufacturerSpecificData: Map<Int, ByteArray>
        get() = _manufacturerSpecificData

    /**
     * Apple Continuity "Nearby Info" (type 0x10) parsed from Apple manufacturer
     * data (company id 0x004C), or null if this is not an Apple device / no
     * Nearby message is present. Passively reads already-broadcast fields only;
     * no phone-number or identity recovery. See [AppleContinuityParser].
     */
    val appleNearbyInfo: AppleContinuityParser.AppleNearbyInfo?
        get() = AppleContinuityParser.parseNearby(_manufacturerSpecificData)

    /** Human-readable Apple device state ("Home screen", "Lock screen", ...) or "Unknown". */
    val appleState: String
        get() = appleNearbyInfo?.state ?: AppleContinuityParser.UNKNOWN_STATE

    /**
     * Apple Continuity "Proximity Pairing" (type 0x07) parsed from Apple manufacturer
     * data (company id 0x004C), or null if absent. Used to identify AirPods/Beats models.
     */
    val appleProximityInfo: AppleContinuityParser.AppleProximityInfo?
        get() = AppleContinuityParser.parseProximityPairing(_manufacturerSpecificData)
    
    fun parseFromBluetoothLeScanResult(bluetoothLeScanResult: BluetoothLeScanResult) {
        deviceName = bluetoothLeScanResult.deviceName
        address = bluetoothLeScanResult.address
        scanRecord = bluetoothLeScanResult.scanRecord
        rssi = bluetoothLeScanResult.rssi
        firstSeen = bluetoothLeScanResult.firstSeen
        lastSeen = bluetoothLeScanResult.lastSeen
        _serviceUuids.clear()
        _serviceUuids.addAll(bluetoothLeScanResult.serviceUuids)
        _manufacturerSpecificData.clear()
        _manufacturerSpecificData.putAll(bluetoothLeScanResult.manufacturerSpecificData)
    }

    companion object {
        private const val _logTag = "BluetoothLeScanResult"

        fun parseFromScanResult(context: Context, scanResult: ScanResult): BluetoothLeScanResult {
            val model = BluetoothLeScanResult()

            scanResult.scanRecord?.let { record ->
                model.scanRecord = record.bytes

                record.serviceUuids?.let { uuids ->
                    model._serviceUuids.addAll(uuids)
                }

                record.manufacturerSpecificData?.let { msd ->
                    msd.forEach { manufacturerId, data ->
                        model._manufacturerSpecificData[manufacturerId] = data
                    }
                }

                record.deviceName?.takeIf { it.isNotBlank() }?.let { name ->
                    model.deviceName = name
                }
            }

            model.address = scanResult.device.address

            if (PermissionCheck.checkPermission(Manifest.permission.BLUETOOTH_CONNECT, context)) {
                scanResult.device?.name?.takeIf { it.isNotBlank() }?.let { name ->
                    model.deviceName = name
                }
            }

            model.rssi = scanResult.rssi
            
            return model
        }
    }
}