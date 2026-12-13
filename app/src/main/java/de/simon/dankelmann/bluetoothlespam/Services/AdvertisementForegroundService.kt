package de.simon.dankelmann.bluetoothlespam.Services

import android.app.Notification
import android.app.Notification.FOREGROUND_SERVICE_IMMEDIATE
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import de.simon.dankelmann.bluetoothlespam.BleSpamApplication
import de.simon.dankelmann.bluetoothlespam.Enums.AdvertisementError
import de.simon.dankelmann.bluetoothlespam.Enums.AdvertisementState
import de.simon.dankelmann.bluetoothlespam.Enums.stringResId
import de.simon.dankelmann.bluetoothlespam.Interfaces.Callbacks.IAdvertisementServiceCallback
import de.simon.dankelmann.bluetoothlespam.Interfaces.Callbacks.IAdvertisementSetQueueHandlerCallback
import de.simon.dankelmann.bluetoothlespam.MainActivity
import de.simon.dankelmann.bluetoothlespam.Models.AdvertisementSet
import de.simon.dankelmann.bluetoothlespam.Navigation.SpecterDestinations
import de.simon.dankelmann.bluetoothlespam.R

class AdvertisementForegroundService: IAdvertisementServiceCallback, IAdvertisementSetQueueHandlerCallback, Service() {

    private val _logTag = "AdvertisementForegroundService"
    private val _channelId = "BluetoothLeSpam"
    private val _channelName = "Bluetooth Le Spam"
    private val _channelDescription = "Bluetooth Le Spam Notifications"
    private var _currentAdvertisementSet:AdvertisementSet? = null
    private val _binder: IBinder = LocalBinder()

    companion object {
        private const val NOTIFICATION_ID = 1
        private const val REQUEST_CODE_OPEN_APP = 1001

        fun startService(context: Context) {
            val startIntent = Intent(context, AdvertisementForegroundService::class.java)
            ContextCompat.startForegroundService(context, startIntent)
        }

        fun stopService(context: Context) {
            val stopIntent = Intent(context, AdvertisementForegroundService::class.java)
            context.stopService(stopIntent)

            val notificationManager = context.getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.cancel(NOTIFICATION_ID)
        }
    }

    override fun onCreate() {
        super.onCreate()

        createNotificationChannel()

        startForeground(NOTIFICATION_ID, createNotification(null))

        // Setup Callbacks
        val app = applicationContext as BleSpamApplication
        app.advertisementService.addAdvertisementServiceCallback(this)
        app.queueHandler.addAdvertisementQueueHandlerCallback(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onBind(intent: Intent): IBinder? {
        return _binder
    }

    inner class LocalBinder : Binder() {
        val service: AdvertisementForegroundService
            get() = this@AdvertisementForegroundService
    }

    override fun onDestroy() {
        val app = applicationContext as BleSpamApplication
        app.advertisementService.removeAdvertisementServiceCallback(this)
        app.queueHandler.removeAdvertisementQueueHandlerCallback(this)

        super.onDestroy()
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

    private fun createNotification(advertisementSet: AdvertisementSet?): Notification {
        val targetIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_DESTINATION, SpecterDestinations.ADVERTISEMENT)
        }
        val pendingIntentTargeted = PendingIntent.getActivity(
            this,
            REQUEST_CODE_OPEN_APP,
            targetIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val app = applicationContext as BleSpamApplication
        val isActive = app.queueHandler.isActive()
        val toggleLabel = if (isActive) "Pause" else "Resume"
        val toggleIcon = if (isActive) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val typeText = advertisementSet?.type?.let { getString(it.stringResId()) } ?: ""

        val toggleIntent = Intent(this, ToggleButtonListener::class.java)
        val pendingToggleIntent = PendingIntent.getBroadcast(this, 1001, toggleIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stopIntent = Intent(this, StopButtonListener::class.java)
        val pendingStopIntent = PendingIntent.getBroadcast(this, 1002, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val contentTitle = advertisementSet?.title?.takeIf { it.isNotBlank() } ?: getString(R.string.app_name)
        val contentText = if (typeText.isNotBlank()) typeText else getString(R.string.app_name)

        val builder = NotificationCompat.Builder(this, _channelId)
            .setContentTitle(contentTitle)
            .setContentText(contentText)
            .setSmallIcon(R.drawable.bluetooth)
            .setContentIntent(pendingIntentTargeted)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(toggleIcon, toggleLabel, pendingToggleIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", pendingStopIntent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
        } else {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
        }
        return builder.build()
    }

    private fun updateNotification(advertisementSet: AdvertisementSet?) {
        val notification = createNotification(advertisementSet)
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    // Button Handlers
    class ToggleButtonListener : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            (context.applicationContext as BleSpamApplication).queueHandler.toggle(context)
        }
    }

    class StopButtonListener : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            (context.applicationContext as BleSpamApplication)
                .queueHandler.deactivate(context, true)
            stopService(context)
        }
    }

    // Advertisement Service Callbacks
    override fun onAdvertisementSetStart(advertisementSet: AdvertisementSet?) {
        _currentAdvertisementSet = advertisementSet
        updateNotification(advertisementSet)
    }

    override fun onAdvertisementSetStop(advertisementSet: AdvertisementSet?) {
        _currentAdvertisementSet = advertisementSet
        updateNotification(advertisementSet)
    }

    override fun onAdvertisementSetSucceeded(advertisementSet: AdvertisementSet?) {
        _currentAdvertisementSet = advertisementSet
        updateNotification(advertisementSet)
    }

    override fun onAdvertisementSetFailed(advertisementSet: AdvertisementSet?, advertisementError: AdvertisementError) {
        _currentAdvertisementSet = advertisementSet
        updateNotification(advertisementSet)
    }

    override fun onQueueHandlerActivated() {
        updateNotification(_currentAdvertisementSet)
    }

    override fun onQueueHandlerDeactivated() {
        updateNotification(_currentAdvertisementSet)
    }
}