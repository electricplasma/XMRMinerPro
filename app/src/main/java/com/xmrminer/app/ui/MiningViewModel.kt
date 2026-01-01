package com.xmrminer.app.ui

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xmrminer.app.data.MiningConfig
import com.xmrminer.app.data.MiningPreferences
import com.xmrminer.app.data.MiningProfile
import com.xmrminer.app.data.MiningProfiles
import com.xmrminer.app.data.Pool
import com.xmrminer.app.data.PoolPresets
import com.xmrminer.app.mining.EarningsCalculator
import com.xmrminer.app.mining.FeeStats
import com.xmrminer.app.mining.MiningStats
import com.xmrminer.app.mining.StratumClient
import com.xmrminer.app.safety.AlertManager
import com.xmrminer.app.safety.DeviceState
import com.xmrminer.app.service.MiningService
import com.xmrminer.app.service.ServiceState
import com.xmrminer.app.data.toMiningConfig
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MiningViewModel(application: Application) : AndroidViewModel(application) {
    
    private val preferences = MiningPreferences(application)
    private val earningsCalculator = EarningsCalculator()
    
    val config: StateFlow<MiningConfig> = preferences.config
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MiningConfig())
    
    private val _miningStats = MutableStateFlow(MiningStats())
    val miningStats: StateFlow<MiningStats> = _miningStats.asStateFlow()
    
    private val _connectionState = MutableStateFlow<StratumClient.ConnectionState>(
        StratumClient.ConnectionState.Disconnected
    )
    val connectionState: StateFlow<StratumClient.ConnectionState> = _connectionState.asStateFlow()
    
    private val _deviceState = MutableStateFlow(DeviceState())
    val deviceState: StateFlow<DeviceState> = _deviceState.asStateFlow()
    
    private val _serviceState = MutableStateFlow<ServiceState>(ServiceState.Idle)
    val serviceState: StateFlow<ServiceState> = _serviceState.asStateFlow()
    
    private val _isMining = MutableStateFlow(false)
    val isMining: StateFlow<Boolean> = _isMining.asStateFlow()
    
    private val _feeStats = MutableStateFlow(FeeStats(0, 0, 0, 0f))
    val feeStats: StateFlow<FeeStats> = _feeStats.asStateFlow()
    
    // Pool presets
    val availablePools: List<Pool> = PoolPresets.allPools
    
    private val _selectedPool = MutableStateFlow(PoolPresets.supportXmr)
    val selectedPool: StateFlow<Pool> = _selectedPool.asStateFlow()
    
    // Mining profiles
    val availableProfiles: List<MiningProfile> = MiningProfiles.allProfiles
    
    private val _selectedProfile = MutableStateFlow(MiningProfiles.getDefault())
    val selectedProfile: StateFlow<MiningProfile> = _selectedProfile.asStateFlow()
    
    // Earnings estimates
    private val _earningsEstimate = MutableStateFlow(
        earningsCalculator.calculateEstimates(Coin.MONERO, 0.0)
    )
    val earningsEstimate: StateFlow<EarningsCalculator.EarningsEstimate> = _earningsEstimate.asStateFlow()
    
    // Lifetime stats
    val lifetimeStats: StateFlow<com.xmrminer.app.data.LifetimeStats> = preferences.lifetimeStats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.xmrminer.app.data.LifetimeStats())
    
    // Session History
    val sessionHistory: StateFlow<List<com.xmrminer.app.data.MiningSession>> = preferences.sessionHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    
    // Referral Stats (Mock for POC)
    private val _referralCount = MutableStateFlow(0)
    val referralCount: StateFlow<Int> = _referralCount.asStateFlow()
    
    private val _referralBonus = MutableStateFlow(0.0)
    val referralBonus: StateFlow<Double> = _referralBonus.asStateFlow()
    
    private val _xmrPrice = MutableStateFlow(150.0)
    val xmrPrice: StateFlow<Double> = _xmrPrice.asStateFlow()
    
    private val alertManager = AlertManager(application)
    
    private var miningService: MiningService? = null
    private var isBound = false
    
    init {
        // Fetch price and update earnings when hashrate OR coin changes
        viewModelScope.launch {
            config.collect { currentConfig ->
                val price = earningsCalculator.fetchPrice(currentConfig.selectedCoin)
                _xmrPrice.value = price
                
                _earningsEstimate.value = earningsCalculator.calculateEstimates(
                    coin = currentConfig.selectedCoin,
                    hashRateHps = miningStats.value.hashRate,
                    poolFeePercent = _selectedPool.value.poolFee,
                    priceUsd = price
                )
            }
        }
        
        // Update earnings estimate when hashrate changes
        viewModelScope.launch {
            miningStats.collect { stats ->
                _earningsEstimate.value = earningsCalculator.calculateEstimates(
                    coin = config.value.selectedCoin,
                    hashRateHps = stats.hashRate,
                    poolFeePercent = _selectedPool.value.poolFee,
                    priceUsd = _xmrPrice.value
                )
            }
        }
    }
    
    fun selectPool(pool: Pool) {
        _selectedPool.value = pool
        updateConfig { current ->
            current.copy(
                poolUrl = pool.url,
                poolPort = pool.port
            )
        }
    }
    
    fun selectProfile(profile: MiningProfile) {
        _selectedProfile.value = profile
        updateConfig { current ->
            profile.toMiningConfig(
                poolUrl = current.poolUrl,
                poolPort = current.poolPort,
                walletAddress = current.walletAddress,
                workerId = current.workerId,
                hasAcceptedDisclaimer = current.hasAcceptedDisclaimer
            )
        }
    }
    
    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as MiningService.MiningBinder
            miningService = binder.getService()
            isBound = true
            
            // Collect service flows
            viewModelScope.launch {
                miningService?.getMiningStats()?.collect { stats ->
                    _miningStats.value = stats
                }
            }
            viewModelScope.launch {
                miningService?.getConnectionState()?.collect { state ->
                    _connectionState.value = state
                }
            }
            viewModelScope.launch {
                miningService?.getDeviceState()?.collect { state ->
                    _deviceState.value = state
                }
            }
            viewModelScope.launch {
                miningService?.serviceState?.collect { state ->
                    _serviceState.value = state
                }
            }
            viewModelScope.launch {
                miningService?.isMining()?.collect { mining ->
                    _isMining.value = mining
                }
            }
            viewModelScope.launch {
                while (isBound) {
                    miningService?.getFeeStats()?.let { stats ->
                        _feeStats.value = stats
                    }
                    kotlinx.coroutines.delay(1000)
                }
            }
        }
        
        override fun onServiceDisconnected(name: ComponentName?) {
            miningService = null
            isBound = false
        }
    }
    
    fun bindService() {
        val context = getApplication<Application>()
        val intent = Intent(context, MiningService::class.java)
        context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }
    
    fun unbindService() {
        if (isBound) {
            getApplication<Application>().unbindService(serviceConnection)
            isBound = false
        }
    }
    
    fun startMining() {
        val context = getApplication<Application>()
        val currentConfig = config.value
        
        val intent = Intent(context, MiningService::class.java).apply {
            action = MiningService.ACTION_START
            putExtra(MiningService.EXTRA_POOL_URL, currentConfig.poolUrl)
            putExtra(MiningService.EXTRA_POOL_PORT, currentConfig.poolPort)
            putExtra(MiningService.EXTRA_WALLET, currentConfig.walletAddress)
            putExtra(MiningService.EXTRA_WORKER, currentConfig.workerId)
            putExtra(MiningService.EXTRA_THREADS, currentConfig.threadCount)
            putExtra(MiningService.EXTRA_INTENSITY, currentConfig.intensity)
            putExtra(MiningService.EXTRA_REQUIRE_CHARGING, currentConfig.mineOnlyWhenCharging)
            putExtra(MiningService.EXTRA_MAX_TEMP, currentConfig.maxTemperature)
            putExtra(MiningService.EXTRA_MIN_BATTERY, currentConfig.minBatteryLevel)
            putExtra(MiningService.EXTRA_COIN, currentConfig.selectedCoin.name)
        }
        
        context.startForegroundService(intent)
        bindService()
    }
    
    fun stopMining() {
        val context = getApplication<Application>()
        val intent = Intent(context, MiningService::class.java).apply {
            action = MiningService.ACTION_STOP
        }
        context.startService(intent)
    }
    
    fun updateConfig(update: (MiningConfig) -> MiningConfig) {
        viewModelScope.launch {
            preferences.updateConfig(update)
        }
    }
    
    fun acceptDisclaimer() {
        viewModelScope.launch {
            preferences.setAcceptedDisclaimer(true)
        }
    }
    
    // Coin selection
    val availableCoins = Coin.values().toList()
    
    fun setCoin(coin: Coin) {
        viewModelScope.launch {
            preferences.updateConfig { it.copy(selectedCoin = coin) }
            // Automatically select recommended pool for this coin
            PoolPresets.getPoolsForCoin(coin).find { it.isRecommended }?.let { 
                selectPool(it)
            }
        }
    }
    
    fun selectPool(pool: com.xmrminer.app.data.Pool) {
        viewModelScope.launch {
            preferences.updateConfig { current ->
                current.copy(
                    poolUrl = pool.url,
                    poolPort = pool.port
                )
            }
        }
    }
    
    override fun onCleared() {
        super.onCleared()
        unbindService()
    }
}
