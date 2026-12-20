package com.chiller3.bcp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log

/**
 * Foreground service that keeps the [MediaProjection] alive so that the phone's internal audio
 * can be captured and sent into phone calls.
 */
class CaptureService : Service() {
    private val tag = CaptureService::class.java.simpleName

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopCapture()
            return START_NOT_STICKY
        }

        startInForeground()

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        @Suppress("DEPRECATION")
        val data = intent?.getParcelableExtra<Intent>(EXTRA_DATA)

        if (data == null) {
            Log.e(tag, "No projection permission data provided")
            stopCapture()
            return START_NOT_STICKY
        }

        try {
            val manager = getSystemService(MediaProjectionManager::class.java)
            val projection = manager.getMediaProjection(resultCode, data)

            projection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    Log.i(tag, "Projection stopped")
                    CaptureState.projection = null
                    stopSelf()
                }
            }, Handler(Looper.getMainLooper()))

            CaptureState.projection = projection
            Log.i(tag, "Live audio capture is ON")
        } catch (e: Exception) {
            Log.e(tag, "Failed to start projection", e)
            stopCapture()
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        CaptureState.projection?.stop()
        CaptureState.projection = null
    }

    private fun stopCapture() {
        CaptureState.projection?.stop()
        CaptureState.projection = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startInForeground() {
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Live call audio", NotificationManager.IMPORTANCE_LOW)
        )

        val stopIntent = PendingIntent.getService(
            this,
            0,
            Intent(this, CaptureService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )

        @Suppress("DEPRECATION")
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_quick_settings)
            .setContentTitle("BCP Live audio is ON")
            .setContentText("Phone audio will be sent into calls. Tap Stop to turn off.")
            .setOngoing(true)
            .addAction(0, "Stop", stopIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val ACTION_STOP = "com.chiller3.bcp.action.STOP_CAPTURE"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "data"

        private const val CHANNEL_ID = "live_capture"
        private const val NOTIFICATION_ID = 7001
    }
}
