package com.xmrminer.app.safety

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.BatteryManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Monitors device health for safe mining operation.
 * Tracks battery level, charging state, CPU temperature, and network status.
 */
class DeviceMonitor(private val context: Context) {
    
    private val _deviceState = MutableStateFlow(DeviceState())
    val deviceState: StateFlow<DeviceState> = _deviceState.asStateFlow()
    
    private var batteryReceiver: BroadcastReceiver? = null
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            updateNetworkStatus(true)
        }
        
        override fun onLost(network: Network) {
            updateNetworkStatus(false)
        }
    }
    
    fun startMonitoring() {
        // Battery Monitoring
        batteryReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                intent?.let { updateBatteryState(it) }
            }
        }
        
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val intent = context.registerReceiver(batteryReceiver, filter)
        intent?.let { updateBatteryState(it) }
        
        // Network Monitoring
        val networkRequest = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        connectivityManager.registerNetworkCallback(networkRequest, networkCallback)
        
        // Initial network check
        val activeNetwork = connectivityManager.activeNetwork
        val caps = connectivityManager.getNetworkCapabilities(activeNetwork)
        updateNetworkStatus(caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true)
    }
    
    private fun updateBatteryState(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val batteryPct = if (level >= 0 && scale > 0) (level * 100 / scale) else 0
        
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
        
        // Battery Temperature
        val batteryTemp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
        
        // Try to get CPU Temperature (better for mining safety)
        val cpuTemp = getCpuTemperature() ?: batteryTemp
        
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)
        val powerSource = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> PowerSource.AC
            BatteryManager.BATTERY_PLUGGED_USB -> PowerSource.USB
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> PowerSource.WIRELESS
            else -> PowerSource.BATTERY
        }
        
        val health = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
        val batteryHealth = when (health) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Unknown"
        }
        
        _deviceState.value = _deviceState.value.copy(
            batteryLevel = batteryPct,
            isCharging = isCharging,
            temperature = cpuTemp,
            batteryTemperature = batteryTemp,
            powerSource = powerSource,
            batteryHealth = batteryHealth,
            peakTemperature = maxOf(_deviceState.value.peakTemperature, cpuTemp)
        )
    }
    
    private fun updateNetworkStatus(isConnected: Boolean) {
        val activeNetwork = connectivityManager.activeNetwork
        val caps = connectivityManager.getNetworkCapabilities(activeNetwork)
        val type = when {
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "WiFi"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "Cellular"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "Ethernet"
            else -> "None"
        }
        
        _deviceState.value = _deviceState.value.copy(
            isNetworkConnected = isConnected,
            networkType = type
        )
    }
    
    /**
     * Attempts to read CPU temperature from system thermal zones.
     * Returns null if not accessible.
     */
    private fun getCpuTemperature(): Float? {
        val thermalPaths = arrayOf(
            "/sys/class/thermal/thermal_zone0/temp",
            "/sys/class/thermal/thermal_zone1/temp",
            "/sys/devices/virtual/thermal/thermal_zone0/temp",
            "/sys/kernel/debug/tegra_thermal/temp_tj"
        )
        
        for (path in thermalPaths) {
            try {
                val file = File(path)
                if (file.exists()) {
                    val tempStr = file.readText().trim()
                    val temp = tempStr.toFloatOrNull() ?: continue
                    // Some kernels return in milli-Celsius
                    return if (temp > 1000) temp / 1000f else temp
                }
            } catch (e: Exception) {
                // Ignore and try next path
            }
        }
        return null
    }
    
    fun canMine(
        requireCharging: Boolean,
        minBattery: Int,
        maxTemperature: Int
    ): MiningAllowedResult {
        val state = _deviceState.value
        
        return when {
            !state.isNetworkConnected ->
                MiningAllowedResult.NotAllowed("No internet connection")
            requireCharging && !state.isCharging -> 
                MiningAllowedResult.NotAllowed("Not charging")
            state.batteryLevel < minBattery -> 
                MiningAllowedResult.NotAllowed("Battery too low (${state.batteryLevel}%)")
            state.temperature > maxTemperature -> 
                MiningAllowedResult.NotAllowed("CPU temp too high (${state.temperature.toInt()}°C)")
            else -> MiningAllowedResult.Allowed
        }
    }
    
    fun stopMonitoring() {
        batteryReceiver?.let {
            try {
                context.unregisterReceiver(it)
            } catch (e: Exception) {
                // Already unregistered
            }
        }
        batteryReceiver = null
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        } catch (e: Exception) {
            // Already unregistered
        }
    }
}

data class DeviceState(
    val batteryLevel: Int = 100,
    val isCharging: Boolean = false,
    val temperature: Float = 25f,
    val batteryTemperature: Float = 25f,
    val peakTemperature: Float = 25f,
    val powerSource: PowerSource = PowerSource.BATTERY,
    val batteryHealth: String = "Good",
    val isNetworkConnected: Boolean = true,
    val networkType: String = "WiFi"
)

enum class PowerSource {
    BATTERY, AC, USB, WIRELESS
}

sealed class MiningAllowedResult {
    object Allowed : MiningAllowedResult()
    data class NotAllowed(val reason: String) : MiningAllowedResult()
}
