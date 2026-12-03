package de.simon.dankelmann.bluetoothlespam.Interfaces.Services

import de.simon.dankelmann.bluetoothlespam.Interfaces.Callbacks.IBluetoothLeScanCallback
import de.simon.dankelmann.bluetoothlespam.Models.FlipperDeviceScanResult
import de.simon.dankelmann.bluetoothlespam.Models.SpamPackageScanResult

object ScanConsumers {
    const val SPAM_DETECTOR = "spam_detector"
    const val PHONE_STATS = "phone_stats"
}

interface IBluetoothLeScanService {
    fun startScanning()
    fun stopScanning()
    fun startScanning(consumer: String)
    fun stopScanning(consumer: String)
    fun hasConsumer(consumer: String): Boolean

    fun isScanning(): Boolean

    fun getFlipperDevicesList(): MutableList<FlipperDeviceScanResult>
    fun getSpamPackageScanResultList(): MutableList<SpamPackageScanResult>

    fun addBluetoothLeScanServiceCallback(callback: IBluetoothLeScanCallback)
    fun removeBluetoothLeScanServiceCallback(callback: IBluetoothLeScanCallback)
}
