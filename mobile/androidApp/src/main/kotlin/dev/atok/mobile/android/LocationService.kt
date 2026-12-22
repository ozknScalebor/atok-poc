package dev.atok.mobile.android

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.IBinder
import android.os.Looper
import androidx.core.content.ContextCompat

/**
 * Foreground service that keeps GNSS tracking alive in the background and with the screen locked.
 * Uses the platform LocationManager (no Google Play services), so it also runs on devices without GMS.
 */
class LocationService : Service(), LocationListener {

    private lateinit var locationManager: LocationManager
    private var intervalSeconds = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        locationManager = getSystemService(LOCATION_SERVICE) as LocationManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        requestUpdates()
        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun requestUpdates() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            stopSelf()
            return
        }
        val wanted = atok.trackingIntervalSeconds
        if (wanted == intervalSeconds) return
        intervalSeconds = wanted
        locationManager.removeUpdates(this)
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter { locationManager.isProviderEnabled(it) }
        providers.forEach { provider ->
            locationManager.requestLocationUpdates(provider, wanted * 1000L, 0f, this, Looper.getMainLooper())
        }
    }

    override fun onLocationChanged(location: Location) {
        val controller = atok
        controller.onFix(
            location.latitude,
            location.longitude,
            if (location.hasAccuracy()) location.accuracy.toDouble() else null,
            if (location.hasAltitude()) location.altitude else null,
            if (location.hasSpeed()) location.speed.toDouble() else null,
            if (location.hasBearing()) location.bearing.toDouble() else null,
        )
        // AYM may change the interval at runtime; re-register when it does.
        if (controller.trackingIntervalSeconds != intervalSeconds) requestUpdates()
    }

    override fun onDestroy() {
        locationManager.removeUpdates(this)
        super.onDestroy()
    }

    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.tracking_channel), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.tracking_notification))
            .setSmallIcon(R.drawable.ic_tracking)
            .setOngoing(true)
            .setContentIntent(open)
            .build()
    }

    companion object {
        private const val CHANNEL = "tracking"
        private const val NOTIFICATION_ID = 42

        fun start(context: Context) = ContextCompat.startForegroundService(context, Intent(context, LocationService::class.java))

        fun stop(context: Context) {
            context.stopService(Intent(context, LocationService::class.java))
        }
    }
}
