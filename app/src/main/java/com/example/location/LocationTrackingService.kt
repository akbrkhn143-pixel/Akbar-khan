package com.example.location

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.FleetRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class LocationTrackingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var trackingJob: Job? = null

    companion object {
        const val ACTION_START_TRACKING = "com.example.action.START_GPS_TRACKING"
        const val ACTION_STOP_TRACKING = "com.example.action.STOP_GPS_TRACKING"

        const val EXTRA_DRIVER_DOC_ID = "extra_driver_doc_id"
        const val EXTRA_DRIVER_UID = "extra_driver_uid"
        const val EXTRA_DRIVER_NAME = "extra_driver_name"
        const val EXTRA_VEHICLE_NUMBER = "extra_vehicle_number"
        const val EXTRA_SESSION_ID = "extra_session_id"

        private const val CHANNEL_ID = "akbar_driver_gps_channel"
        private const val NOTIFICATION_ID = 1430

        fun start(
            context: Context,
            driverDocId: String,
            driverUid: String,
            driverName: String,
            vehicleNumber: String,
            sessionId: String
        ) {
            val intent = Intent(context, LocationTrackingService::class.java).apply {
                action = ACTION_START_TRACKING
                putExtra(EXTRA_DRIVER_DOC_ID, driverDocId)
                putExtra(EXTRA_DRIVER_UID, driverUid)
                putExtra(EXTRA_DRIVER_NAME, driverName)
                putExtra(EXTRA_VEHICLE_NUMBER, vehicleNumber)
                putExtra(EXTRA_SESSION_ID, sessionId)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, LocationTrackingService::class.java).apply {
                action = ACTION_STOP_TRACKING
            }
            context.startService(intent)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_TRACKING -> {
                stopTrackingAndSelf()
                return START_NOT_STICKY
            }
            ACTION_START_TRACKING -> {
                val driverDocId = intent.getStringExtra(EXTRA_DRIVER_DOC_ID) ?: ""
                val driverUid = intent.getStringExtra(EXTRA_DRIVER_UID) ?: ""
                val driverName = intent.getStringExtra(EXTRA_DRIVER_NAME) ?: "Driver"
                val vehicleNumber = intent.getStringExtra(EXTRA_VEHICLE_NUMBER) ?: ""
                val sessionId = intent.getStringExtra(EXTRA_SESSION_ID) ?: ""

                if (driverUid.isBlank() || sessionId.isBlank()) {
                    stopSelf()
                    return START_NOT_STICKY
                }

                createNotificationChannel()
                val notification = buildNotification(driverName, vehicleNumber)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }

                startGpsStreaming(driverDocId, driverUid, driverName, vehicleNumber, sessionId)
            }
        }
        return START_STICKY
    }

    private fun startGpsStreaming(
        driverDocId: String,
        driverUid: String,
        driverName: String,
        vehicleNumber: String,
        sessionId: String
    ) {
        trackingJob?.cancel()
        val tracker = LocationTracker(applicationContext)
        val repository = FleetRepository(applicationContext)

        trackingJob = serviceScope.launch {
            tracker.locationUpdates(intervalMs = 15_000L)
                .catch { error ->
                    Log.w("LocationService", "GPS stream ended: ${error.message}")
                    stopTrackingAndSelf()
                }
                .collect { fix ->
                    repository.recordGpsFix(
                        driverDocId = driverDocId,
                        driverUid = driverUid,
                        driverName = driverName,
                        vehicleNumber = vehicleNumber,
                        sessionId = sessionId,
                        latitude = fix.latitude,
                        longitude = fix.longitude,
                        speedKmh = fix.speedKmh,
                        bearing = fix.bearing,
                        accuracyMeters = fix.accuracyMeters,
                        moving = fix.speedKmh >= 2.0
                    )
                }
        }
    }

    private fun stopTrackingAndSelf() {
        trackingJob?.cancel()
        trackingJob = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Active Duty GPS Tracking",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Tracks live vehicle location while driver is on duty."
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(driverName: String, vehicleNumber: String): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Akbar Driver Pro • On Duty")
            .setContentText("Live GPS active for $driverName ($vehicleNumber)")
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .build()
    }

    override fun onDestroy() {
        trackingJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
