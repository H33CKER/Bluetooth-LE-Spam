package de.simon.dankelmann.bluetoothlespam.Services

import android.app.Notification
import android.app.Notification.FOREGROUND_SERVICE_IMMEDIATE
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import de.simon.dankelmann.bluetoothlespam.BleSpamApplication
import de.simon.dankelmann.bluetoothlespam.Enums.stringRes
import de.simon.dankelmann.bluetoothlespam.Interfaces.Callbacks.IBluetoothLeScanCallback
import de.simon.dankelmann.bluetoothlespam.Interfaces.Services.IBluetoothLeScanService
import de.simon.dankelmann.bluetoothlespam.Interfaces.Services.ScanConsumers
import de.simon.dankelmann.bluetoothlespam.MainActivity
import de.simon.dankelmann.bluetoothlespam.Models.FlipperDeviceScanResult
import de.simon.dankelmann.bluetoothlespam.Models.SpamPackageScanResult
import de.simon.dankelmann.bluetoothlespam.Navigation.SpecterDestinations
import de.simon.dankelmann.bluetoothlespam.R

class BluetoothLeScanForegroundService: IBluetoothLeScanCallback, Service() {

    private val _channelId = "BluetoothLeSpamScanService"
    private val _channelName = "Bluetooth Le Spam Scan Service"
    private val _channelDescription = "Bluetooth Le Spam Notifications"

    private val _binder: IBinder = LocalBinder()

    private var notifyOnNewSpam = true
    private var notifyOnNewFlipper = true

    private val activeConsumers = mutableSetOf<String>()

    companion object {
        private val _logTag = "AdvertisementScanForegroundService"
        private const val REQUEST_CODE_OPEN_APP = 1002
        private const val EXTRA_CONSUMER = "scan_consumer"
        private const val ACTION_STOP_CONSUMER = "de.simon.dankelmann.bluetoothlespam.action.STOP_SCAN_CONSUMER"

        fun startService(context: Context, consumer: String = ScanConsumers.SPAM_DETECTOR) {
            val startIntent = Intent(context, BluetoothLeScanForegroundService::class.java).apply {
                putExtra(EXTRA_CONSUMER, consumer)
            }
            ContextCompat.startForegroundService(context, startIntent)
        }

        fun stopService(context: Context, consumer: String = ScanConsumers.SPAM_DETECTOR) {
            val stopIntent = Intent(context, BluetoothLeScanForegroundService::class.java).apply {
                action = ACTION_STOP_CONSUMER
                putExtra(EXTRA_CONSUMER, consumer)
            }
            ContextCompat.startForegroundService(context, stopIntent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(
            2,
            createNotification(
                getString(R.string.spam_detecting_title),
                getString(R.string.spam_detecting_text),
                false
            )
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val consumer = intent?.getStringExtra(EXTRA_CONSUMER) ?: ScanConsumers.SPAM_DETECTOR
        val scanService = (applicationContext as BleSpamApplication).scanService

        if (intent?.action == ACTION_STOP_CONSUMER) {
            activeConsumers.remove(consumer)
            scanService.stopScanning(consumer)
            if (activeConsumers.isEmpty()) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            updateForegroundNotification()
            return START_STICKY
        }

        Log.d(_logTag, "Started BLE Scan Foreground Service consumer=$consumer")
        activeConsumers.add(consumer)
        scanService.addBluetoothLeScanServiceCallback(this)
        scanService.startScanning(consumer)
        updateForegroundNotification()

        return START_STICKY
    }

    override fun onBind(intent: Intent): IBinder? {
        return _binder
    }

    inner class LocalBinder : Binder() {
        val service: BluetoothLeScanForegroundService
            get() = this@BluetoothLeScanForegroundService
    }

    override fun onDestroy() {
        Log.d(_logTag, "Destroying the Service")
        super.onDestroy()

        val scanService = (applicationContext as BleSpamApplication).scanService
        activeConsumers.toList().forEach { scanService.stopScanning(it) }
        activeConsumers.clear()
        scanService.removeBluetoothLeScanServiceCallback(this)
    }

    private fun updateForegroundNotification() {
        val spamActive = activeConsumers.contains(ScanConsumers.SPAM_DETECTOR)
        val title = if (spamActive) getString(R.string.spam_detecting_title) else "Nearby Scanning"
        val text = if (spamActive) getString(R.string.spam_detecting_text) else "Scanning for nearby devices"
        val notification = createNotification(title, text, true)
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(2, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            val mChannel = NotificationChannel(_channelId, _channelName, NotificationManager.IMPORTANCE_HIGH)
            mChannel.description = _channelDescription
            mChannel.enableLights(true)
            mChannel.lightColor = Color.BLUE
            notificationManager.createNotificationChannel(mChannel)
        }
    }

    private fun createNotification(
        title: String,
        subTitle: String,
        alertOnlyOnce: Boolean
    ): Notification {

        val destination = if (activeConsumers.contains(ScanConsumers.SPAM_DETECTOR)) {
            SpecterDestinations.SPAM_DETECTOR
        } else {
            SpecterDestinations.PHONE_STATS
        }
        val targetIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_DESTINATION, destination)
        }
        // requestCode distinct from AdvertisementForegroundService's — PendingIntent equality
        // ignores extras, so a shared requestCode would let one service's notification tap
        // silently start pointing at the other's destination once both had fired.
        val pendingIntentTargeted = PendingIntent.getActivity(
            this,
            REQUEST_CODE_OPEN_APP,
            targetIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notificationView = RemoteViews(packageName, R.layout.bluetooth_le_scan_foreground_service_notification)
        notificationView.setTextViewText(
            R.id.bluetoothLeScanningForegroundNotificationTitle,
            title
        )
        notificationView.setTextViewText(
            R.id.bluetoothLeScanningForegroundNotificationSubTitle,
            subTitle
        )

        return NotificationCompat.Builder(this, _channelId)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(subTitle)
            .setSmallIcon(R.drawable.bluetooth)
            .setContentIntent(pendingIntentTargeted)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setChannelId(_channelId)
            .setOngoing(true)
            .setOnlyAlertOnce(alertOnlyOnce)
            .setCustomBigContentView(notificationView)
            .setCustomContentView(notificationView)
            .setForegroundServiceBehavior(FOREGROUND_SERVICE_IMMEDIATE).build()
    }

    private fun updateNotification(title:String, subTitle: String, alertOnlyOnce:Boolean, id:Int){
        val scanService = (applicationContext as BleSpamApplication).scanService
        if (scanService.isScanning()) {
            val notification = createNotification(title, subTitle, alertOnlyOnce)
            val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.notify(id, notification)
        }
    }

    override fun onScanResult(scanResult: ScanResult) {
        //var model = BluetoothLeScanResult.parseFromScanResult(scanResult)
        //updateNotification(model.deviceName)
    }

    override fun onFlipperDeviceDetected(flipperDeviceScanResult: FlipperDeviceScanResult, alreadyKnown: Boolean) {
        if (!activeConsumers.contains(ScanConsumers.SPAM_DETECTOR)) return
        if(!alreadyKnown || notifyOnNewFlipper){
            updateNotification("New Flipper: " + flipperDeviceScanResult.deviceName, "${flipperDeviceScanResult.address} | ${flipperDeviceScanResult.rssi} dBm", !notifyOnNewFlipper, 2)
        }
        notifyOnNewFlipper = false
    }

    override fun onFlipperListUpdated() {
        if (!activeConsumers.contains(ScanConsumers.SPAM_DETECTOR)) return
        val scanService = (applicationContext as BleSpamApplication).scanService
        if (scanService.getFlipperDevicesList().isEmpty()) {
            notifyOnNewFlipper = true
        }
    }

    override fun onSpamResultPackageDetected(
        spamPackageScanResult: SpamPackageScanResult,
        alreadyKnown: Boolean
    ) {
        if (!activeConsumers.contains(ScanConsumers.SPAM_DETECTOR)) return
        val spamPackageTypeText = getString(spamPackageScanResult.spamPackageType.stringRes())
        updateNotification(
            getString(R.string.spam_detected_title),
            spamPackageTypeText + " | " + spamPackageScanResult.address,
            !notifyOnNewSpam,
            2
        )
        notifyOnNewSpam = false
    }

    override fun onSpamResultPackageListUpdated() {
        if (!activeConsumers.contains(ScanConsumers.SPAM_DETECTOR)) return
        val scanService = (applicationContext as BleSpamApplication).scanService
        if (scanService.getSpamPackageScanResultList().isEmpty()) {
            notifyOnNewSpam = true
        }
    }
}