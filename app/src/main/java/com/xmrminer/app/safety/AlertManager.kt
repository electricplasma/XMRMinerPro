package com.xmrminer.app.safety

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.xmrminer.app.MainActivity
import com.xmrminer.app.R

/**
 * Manages notifications for mining events and alerts.
 * Provides real-time alerts for important mining status changes.
 */
class AlertManager(private val context: Context) {
    
    companion object {
        const val ALERT_CHANNEL_ID = "mining_alerts"
        const val ALERT_CHANNEL_NAME = "Mining Alerts"
        
        private const val NOTIFICATION_PAUSED = 2001
        private const val NOTIFICATION_RESUMED = 2002
        private const val NOTIFICATION_STOPPED = 2003
        private const val NOTIFICATION_CONNECTION_LOST = 2004
        private const val NOTIFICATION_EARNINGS = 2005
        private const val NOTIFICATION_TEMPERATURE_WARNING = 2006
    }
    
    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    
    init {
        createAlertChannel()
    }
    
    private fun createAlertChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                ALERT_CHANNEL_ID,
                ALERT_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Important alerts about mining status"
                enableVibration(true)
                enableLights(true)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }
    
    private fun createPendingIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
    
    /**
     * Alert when mining is paused due to safety limits.
     */
    fun notifyMiningPaused(reason: String) {
        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("⏸️ Mining Paused")
            .setContentText(reason)
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                "Mining has been paused to protect your device.\n\nReason: $reason\n\nMining will resume automatically when conditions improve."
            ))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(createPendingIntent())
            .setAutoCancel(true)
            .build()
        
        notificationManager.notify(NOTIFICATION_PAUSED, notification)
    }
    
    /**
     * Alert when mining resumes after being paused.
     */
    fun notifyMiningResumed() {
        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("▶️ Mining Resumed")
            .setContentText("Mining has resumed automatically")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(createPendingIntent())
            .setAutoCancel(true)
            .build()
        
        notificationManager.notify(NOTIFICATION_RESUMED, notification)
    }
    
    /**
     * Alert when mining is stopped by user or error.
     */
    fun notifyMiningStopped(reason: String = "Mining session ended") {
        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_pause)
            .setContentTitle("⏹️ Mining Stopped")
            .setContentText(reason)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(createPendingIntent())
            .setAutoCancel(true)
            .build()
        
        notificationManager.notify(NOTIFICATION_STOPPED, notification)
    }
    
    /**
     * Alert when connection to pool is lost.
     */
    fun notifyConnectionLost(poolName: String) {
        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("🔌 Connection Lost")
            .setContentText("Lost connection to $poolName")
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                "Lost connection to mining pool: $poolName\n\nAttempting to reconnect automatically..."
            ))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(createPendingIntent())
            .setAutoCancel(true)
            .build()
        
        notificationManager.notify(NOTIFICATION_CONNECTION_LOST, notification)
    }
    
    /**
     * Temperature warning notification.
     */
    fun notifyTemperatureWarning(temperature: Float, maxTemp: Int) {
        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("🌡️ High Temperature Warning")
            .setContentText("Device temperature: ${temperature.toInt()}°C (limit: ${maxTemp}°C)")
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                "Your device is running hot!\n\nCurrent: ${temperature.toInt()}°C\nLimit: ${maxTemp}°C\n\nMining will pause if temperature exceeds the limit."
            ))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(createPendingIntent())
            .setAutoCancel(true)
            .build()
        
        notificationManager.notify(NOTIFICATION_TEMPERATURE_WARNING, notification)
    }
    
    /**
     * Daily earnings summary notification.
     */
    fun notifyDailyEarnings(
        xmrEarned: Double,
        usdValue: Double,
        acceptedShares: Long,
        runtime: String
    ) {
        val xmrFormatted = if (xmrEarned > 0.0001) "%.6f".format(xmrEarned) else "< 0.0001"
        val usdFormatted = if (usdValue > 0.01) "$%.4f".format(usdValue) else "< $0.01"
        
        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle("💰 Daily Mining Summary")
            .setContentText("Estimated: $xmrFormatted XMR (~$usdFormatted)")
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                "📊 Today's Mining Summary\n\n" +
                "💵 Estimated earnings: $xmrFormatted XMR\n" +
                "💲 USD value: ~$usdFormatted\n" +
                "✅ Shares accepted: $acceptedShares\n" +
                "⏱️ Total runtime: $runtime"
            ))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(createPendingIntent())
            .setAutoCancel(true)
            .build()
        
        notificationManager.notify(NOTIFICATION_EARNINGS, notification)
    }
    
    /**
     * Clear all mining alerts.
     */
    fun clearAllAlerts() {
        notificationManager.cancel(NOTIFICATION_PAUSED)
        notificationManager.cancel(NOTIFICATION_RESUMED)
        notificationManager.cancel(NOTIFICATION_STOPPED)
        notificationManager.cancel(NOTIFICATION_CONNECTION_LOST)
        notificationManager.cancel(NOTIFICATION_TEMPERATURE_WARNING)
        notificationManager.cancel(NOTIFICATION_EARNINGS)
    }
}
