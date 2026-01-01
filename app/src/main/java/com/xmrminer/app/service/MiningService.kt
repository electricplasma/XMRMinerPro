package com.xmrminer.app.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.xmrminer.app.MainActivity
import com.xmrminer.app.R
import com.xmrminer.app.XMRMinerApp
import com.xmrminer.app.data.MiningConfig
import com.xmrminer.app.mining.FeeManager
import com.xmrminer.app.mining.MiningEngine
import com.xmrminer.app.mining.MiningStats
import com.xmrminer.app.mining.StratumClient
import com.xmrminer.app.safety.DeviceMonitor
import com.xmrminer.app.safety.MiningAllowedResult
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest

/**
 * Foreground service that manages the mining process.
 * Keeps mining alive even when the app is in the background.
 */
class MiningService : Service() {
    
    private val binder = MiningBinder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    
    private lateinit var feeManager: FeeManager
    private lateinit var stratumClient: StratumClient
    private lateinit var miningEngine: MiningEngine
    private lateinit var deviceMonitor: DeviceMonitor
    private lateinit var alertManager: com.xmrminer.app.safety.AlertManager
    private lateinit var preferences: com.xmrminer.app.data.MiningPreferences
    
    private var wakeLock: PowerManager.WakeLock? = null
    private var config: MiningConfig = MiningConfig()
    
    private val _serviceState = MutableStateFlow<ServiceState>(ServiceState.Idle)
    val serviceState: StateFlow<ServiceState> = _serviceState.asStateFlow()
    
    private var notificationUpdateJob: Job? = null
    
    inner class MiningBinder : Binder() {
        fun getService(): MiningService = this@MiningService
    }
    
    override fun onBind(intent: Intent?): IBinder = binder
    
    override fun onCreate() {
        super.onCreate()
        
        preferences = com.xmrminer.app.data.MiningPreferences(this)
        feeManager = FeeManager()
        stratumClient = StratumClient(feeManager)
        miningEngine = MiningEngine(stratumClient)
        deviceMonitor = DeviceMonitor(this)
        alertManager = com.xmrminer.app.safety.AlertManager(this)
        
        deviceMonitor.startMonitoring()
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val poolUrl = intent.getStringExtra(EXTRA_POOL_URL) ?: config.poolUrl
                val poolPort = intent.getIntExtra(EXTRA_POOL_PORT, config.poolPort)
                val wallet = intent.getStringExtra(EXTRA_WALLET) ?: config.walletAddress
                val worker = intent.getStringExtra(EXTRA_WORKER) ?: config.workerId
                val threads = intent.getIntExtra(EXTRA_THREADS, config.threadCount)
                val intensity = intent.getIntExtra(EXTRA_INTENSITY, config.intensity)
                val requireCharging = intent.getBooleanExtra(EXTRA_REQUIRE_CHARGING, config.mineOnlyWhenCharging)
                val maxTemp = intent.getIntExtra(EXTRA_MAX_TEMP, config.maxTemperature)
                val minBattery = intent.getIntExtra(EXTRA_MIN_BATTERY, config.minBatteryLevel)
                val coinName = intent.getStringExtra(EXTRA_COIN)
                val coin = coinName?.let { com.xmrminer.app.data.Coin.valueOf(it) } ?: config.selectedCoin
                
                config = MiningConfig(
                    selectedCoin = coin,
                    poolUrl = poolUrl,
                    poolPort = poolPort,
                    walletAddress = wallet,
                    workerId = worker,
                    threadCount = threads,
                    intensity = intensity,
                    mineOnlyWhenCharging = requireCharging,
                    maxTemperature = maxTemp,
                    minBatteryLevel = minBattery
                )
                
                startMining()
            }
            ACTION_STOP -> stopMining()
        }
        
        return START_STICKY
    }
    
    private fun startMining() {
        // Check if mining is allowed
        val canMine = deviceMonitor.canMine(
            config.mineOnlyWhenCharging,
            config.minBatteryLevel,
            config.maxTemperature
        )
        
        if (canMine is MiningAllowedResult.NotAllowed) {
            _serviceState.value = ServiceState.Error(canMine.reason)
            return
        }
        
        // Start foreground service
        startForeground(NOTIFICATION_ID, createNotification("Connecting..."))
        
        // Acquire wake lock
        acquireWakeLock()
        
        // Connect to pool
        stratumClient.connect(
            config.poolUrl,
            config.poolPort,
            config.walletAddress,
            config.workerId,
            config.selectedCoin,
            scope
        )
        
        // Start mining when connected
        scope.launch {
            stratumClient.connectionState.collectLatest { state ->
                when (state) {
                    is StratumClient.ConnectionState.Connected -> {
                        miningEngine.startMining(config.threadCount, config.intensity, scope)
                        _serviceState.value = ServiceState.Mining
                        if (_serviceState.value is ServiceState.Paused) {
                            alertManager.notifyMiningResumed()
                        }
                    }
                    is StratumClient.ConnectionState.Error -> {
                        _serviceState.value = ServiceState.Error(state.message)
                    }
                    else -> {}
                }
            }
        }
        
        // Listen for reconnects if connecting
        scope.launch {
            stratumClient.connectionState.collectLatest { state ->
                if (state is StratumClient.ConnectionState.Error) {
                    alertManager.notifyConnectionLost(config.poolUrl)
                }
            }
        }
        
        // Monitor device state
        scope.launch {
            deviceMonitor.deviceState.collectLatest { deviceState ->
                val canContinue = deviceMonitor.canMine(
                    config.mineOnlyWhenCharging,
                    config.minBatteryLevel,
                    config.maxTemperature
                )
                
                if (canContinue is MiningAllowedResult.NotAllowed && miningEngine.isMining.value) {
                    pauseMining(canContinue.reason)
                } else if (canContinue is MiningAllowedResult.Allowed && _serviceState.value is ServiceState.Paused) {
                    resumeMining()
                }
            }
        }
        
        // Update notification
        startNotificationUpdates()
        
        _serviceState.value = ServiceState.Connecting
    }
    
    private fun pauseMining(reason: String) {
        miningEngine.stopMining()
        _serviceState.value = ServiceState.Paused(reason)
        updateNotification("Paused: $reason")
        alertManager.notifyMiningPaused(reason)
    }
    
    private fun resumeMining() {
        startMining() // This will re-check and start if allowed
    }
    
    private fun stopMining() {
        if (!miningEngine.isMining.value) return
        
        // Save stats to persistence before stopping
        val currentStats = miningEngine.miningStats.value
        val poolName = config.poolUrl
        scope.launch {
            preferences.saveSessionStats(
                hashes = currentStats.hashRate.toLong() * currentStats.uptime,
                accepted = currentStats.acceptedShares,
                dev = currentStats.devShares,
                rejected = currentStats.rejectedShares,
                duration = currentStats.uptime,
                pool = poolName
            )
        }
        
        miningEngine.stopMining()
        stratumClient.disconnect()
        releaseWakeLock()
        notificationUpdateJob?.cancel()
        
        _serviceState.value = ServiceState.Idle
        
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
    
    private fun acquireWakeLock() {
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "XMRMiner::MiningWakeLock"
        ).apply {
            acquire(24 * 60 * 60 * 1000L) // 24 hours max
        }
    }
    
    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) {
                it.release()
            }
        }
        wakeLock = null
    }
    
    private fun startNotificationUpdates() {
        notificationUpdateJob = scope.launch {
            while (isActive) {
                val stats = miningEngine.miningStats.value
                updateNotification(formatNotificationText(stats))
                delay(2000)
            }
        }
    }
    
    private fun formatNotificationText(stats: MiningStats): String {
        return "%.2f H/s | Shares: %d | Threads: %d".format(
            stats.hashRate,
            stats.acceptedShares,
            stats.activeThreads
        )
    }
    
    private fun createNotification(text: String): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        return NotificationCompat.Builder(this, XMRMinerApp.MINING_CHANNEL_ID)
            .setContentTitle(getString(R.string.mining_notification_title))
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }
    
    private fun updateNotification(text: String) {
        val notification = createNotification(text)
        val manager = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        manager.notify(NOTIFICATION_ID, notification)
    }
    
    // Public accessors for UI
    fun getMiningStats(): StateFlow<MiningStats> = miningEngine.miningStats
    fun getConnectionState(): StateFlow<StratumClient.ConnectionState> = stratumClient.connectionState
    fun getDeviceState() = deviceMonitor.deviceState
    fun getFeeStats(): com.xmrminer.app.mining.FeeStats {
        val stats = miningEngine.miningStats.value
        val total = stats.acceptedShares
        val dev = stats.devShares
        val user = total - dev
        val percentage = if (total > 0) (dev.toFloat() / total * 100) else 0f
        
        return com.xmrminer.app.mining.FeeStats(
            devShares = dev.toInt(),
            userShares = user.toInt(),
            totalShares = total.toInt(),
            actualFeePercentage = percentage
        )
    }
    fun isMining(): StateFlow<Boolean> = miningEngine.isMining
    
    override fun onDestroy() {
        scope.cancel()
        deviceMonitor.stopMonitoring()
        releaseWakeLock()
        super.onDestroy()
    }
    
    companion object {
        const val ACTION_START = "com.xmrminer.app.START_MINING"
        const val ACTION_STOP = "com.xmrminer.app.STOP_MINING"
        
        const val EXTRA_POOL_URL = "pool_url"
        const val EXTRA_POOL_PORT = "pool_port"
        const val EXTRA_WALLET = "wallet"
        const val EXTRA_WORKER = "worker"
        const val EXTRA_THREADS = "threads"
        const val EXTRA_INTENSITY = "intensity"
        const val EXTRA_REQUIRE_CHARGING = "require_charging"
        const val EXTRA_MAX_TEMP = "max_temp"
        const val EXTRA_MIN_BATTERY = "min_battery"
        
        const val EXTRA_COIN = "selected_coin"
        private const val NOTIFICATION_ID = 1001
    }
}

sealed class ServiceState {
    object Idle : ServiceState()
    object Connecting : ServiceState()
    object Mining : ServiceState()
    data class Paused(val reason: String) : ServiceState()
    data class Error(val message: String) : ServiceState()
}
