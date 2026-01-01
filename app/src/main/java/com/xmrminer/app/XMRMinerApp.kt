package com.xmrminer.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class XMRMinerApp : Application() {
    
    companion object {
        const val MINING_CHANNEL_ID = "mining_channel"
    }
    
    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }
    
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                MINING_CHANNEL_ID,
                getString(R.string.mining_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows mining status and statistics"
                setShowBadge(false)
            }
            
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }
}
