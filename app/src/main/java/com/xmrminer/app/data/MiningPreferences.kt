package com.xmrminer.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mining_settings")

data class MiningConfig(
    val selectedCoin: Coin = Coin.MONERO,
    val poolUrl: String = "pool.supportxmr.com",
    val poolPort: Int = 3333,
    val walletAddress: String = "",
    val workerId: String = "android",
    val threadCount: Int = 2,
    val intensity: Int = 50,
    val mineOnlyWhenCharging: Boolean = true,
    val maxTemperature: Int = 45,
    val minBatteryLevel: Int = 15,
    val hasAcceptedDisclaimer: Boolean = false
)

data class LifetimeStats(
    val totalHashes: Long = 0,
    val totalAcceptedShares: Long = 0,
    val totalDevShares: Long = 0,
    val totalRejectedShares: Long = 0,
    val totalSessions: Int = 0
)

data class MiningSession(
    val date: Long,
    val durationSeconds: Long,
    val avgHashRate: Double,
    val acceptedShares: Long,
    val devShares: Long = 0,
    val poolName: String
)

class MiningPreferences(private val context: Context) {
    
    companion object {
        private val SELECTED_COIN = stringPreferencesKey("selected_coin")
        private val POOL_URL = stringPreferencesKey("pool_url")
        private val POOL_PORT = intPreferencesKey("pool_port")
        private val WALLET_ADDRESS = stringPreferencesKey("wallet_address")
        private val WORKER_ID = stringPreferencesKey("worker_id")
        private val THREAD_COUNT = intPreferencesKey("thread_count")
        private val INTENSITY = intPreferencesKey("intensity")
        private val MINE_ONLY_CHARGING = booleanPreferencesKey("mine_only_charging")
        private val MAX_TEMPERATURE = intPreferencesKey("max_temperature")
        private val MIN_BATTERY = intPreferencesKey("min_battery")
        private val ACCEPTED_DISCLAIMER = booleanPreferencesKey("accepted_disclaimer")
        
        // Stats
        private val TOTAL_HASHES = longPreferencesKey("total_hashes")
        private val TOTAL_ACCEPTED = longPreferencesKey("total_accepted")
        private val TOTAL_DEV_SHARES = longPreferencesKey("total_dev_shares")
        private val TOTAL_REJECTED = longPreferencesKey("total_rejected")
        private val TOTAL_SESSIONS = intPreferencesKey("total_sessions")
        
        // Session History
        private val SESSION_HISTORY = stringPreferencesKey("session_history")
    }
    
    val config: Flow<MiningConfig> = context.dataStore.data.map { prefs ->
        MiningConfig(
            selectedCoin = Coin.valueOf(prefs[SELECTED_COIN] ?: Coin.MONERO.name),
            poolUrl = prefs[POOL_URL] ?: "pool.supportxmr.com",
            poolPort = prefs[POOL_PORT] ?: 3333,
            walletAddress = prefs[WALLET_ADDRESS] ?: "",
            workerId = prefs[WORKER_ID] ?: "android",
            threadCount = prefs[THREAD_COUNT] ?: 2,
            intensity = prefs[INTENSITY] ?: 50,
            mineOnlyWhenCharging = prefs[MINE_ONLY_CHARGING] ?: true,
            maxTemperature = prefs[MAX_TEMPERATURE] ?: 45,
            minBatteryLevel = prefs[MIN_BATTERY] ?: 15,
            hasAcceptedDisclaimer = prefs[ACCEPTED_DISCLAIMER] ?: false
        )
    }
    
    val lifetimeStats: Flow<LifetimeStats> = context.dataStore.data.map { prefs ->
        LifetimeStats(
            totalHashes = prefs[TOTAL_HASHES] ?: 0L,
            totalAcceptedShares = prefs[TOTAL_ACCEPTED] ?: 0L,
            totalDevShares = prefs[TOTAL_DEV_SHARES] ?: 0L,
            totalRejectedShares = prefs[TOTAL_REJECTED] ?: 0L,
            totalSessions = prefs[TOTAL_SESSIONS] ?: 0
        )
    }
    
    val sessionHistory: Flow<List<MiningSession>> = context.dataStore.data.map { prefs ->
        val json = prefs[SESSION_HISTORY] ?: "[]"
        try {
            val array = JSONArray(json)
            val list = mutableListOf<MiningSession>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    MiningSession(
                        date = obj.getLong("date"),
                        durationSeconds = obj.getLong("duration"),
                        avgHashRate = obj.getDouble("hashrate"),
                        acceptedShares = obj.getLong("shares"),
                        devShares = obj.optLong("dev_shares", 0),
                        poolName = obj.optString("pool", "Unknown")
                    )
                )
            }
            list.sortedByDescending { it.date }
        } catch (e: Exception) {
            emptyList()
        }
    }
    
    suspend fun updateConfig(update: (MiningConfig) -> MiningConfig) {
        context.dataStore.edit { prefs ->
            val current = MiningConfig(
                selectedCoin = Coin.valueOf(prefs[SELECTED_COIN] ?: Coin.MONERO.name),
                poolUrl = prefs[POOL_URL] ?: "pool.supportxmr.com",
                poolPort = prefs[POOL_PORT] ?: 3333,
                walletAddress = prefs[WALLET_ADDRESS] ?: "",
                workerId = prefs[WORKER_ID] ?: "android",
                threadCount = prefs[THREAD_COUNT] ?: 2,
                intensity = prefs[INTENSITY] ?: 50,
                mineOnlyWhenCharging = prefs[MINE_ONLY_CHARGING] ?: true,
                maxTemperature = prefs[MAX_TEMPERATURE] ?: 45,
                minBatteryLevel = prefs[MIN_BATTERY] ?: 15,
                hasAcceptedDisclaimer = prefs[ACCEPTED_DISCLAIMER] ?: false
            )
            val updated = update(current)
            prefs[SELECTED_COIN] = updated.selectedCoin.name
            prefs[POOL_URL] = updated.poolUrl
            prefs[POOL_PORT] = updated.poolPort
            prefs[WALLET_ADDRESS] = updated.walletAddress
            prefs[WORKER_ID] = updated.workerId
            prefs[THREAD_COUNT] = updated.threadCount
            prefs[INTENSITY] = updated.intensity
            prefs[MINE_ONLY_CHARGING] = updated.mineOnlyWhenCharging
            prefs[MAX_TEMPERATURE] = updated.maxTemperature
            prefs[MIN_BATTERY] = updated.minBatteryLevel
            prefs[ACCEPTED_DISCLAIMER] = updated.hasAcceptedDisclaimer
        }
    }
    
    suspend fun saveSessionStats(hashes: Long, accepted: Long, dev: Long, rejected: Long, duration: Long, pool: String) {
        context.dataStore.edit { prefs ->
            prefs[TOTAL_HASHES] = (prefs[TOTAL_HASHES] ?: 0L) + hashes
            prefs[TOTAL_ACCEPTED] = (prefs[TOTAL_ACCEPTED] ?: 0L) + accepted
            prefs[TOTAL_DEV_SHARES] = (prefs[TOTAL_DEV_SHARES] ?: 0L) + dev
            prefs[TOTAL_REJECTED] = (prefs[TOTAL_REJECTED] ?: 0L) + rejected
            prefs[TOTAL_SESSIONS] = (prefs[TOTAL_SESSIONS] ?: 0) + 1
            
            val currentHistoryJson = prefs[SESSION_HISTORY] ?: "[]"
            val array = JSONArray(currentHistoryJson)
            val newSession = JSONObject().apply {
                put("date", System.currentTimeMillis())
                put("duration", duration)
                put("hashrate", if (duration > 0) hashes.toDouble() / duration else 0.0)
                put("shares", accepted)
                put("dev_shares", dev)
                put("pool", pool)
            }
            
            val newList = mutableListOf<JSONObject>()
            newList.add(newSession)
            for (i in 0 until minOf(array.length(), 9)) {
                newList.add(array.getJSONObject(i))
            }
            
            val newArray = JSONArray()
            newList.forEach { newArray.put(it) }
            prefs[SESSION_HISTORY] = newArray.toString()
        }
    }
    
    suspend fun setAcceptedDisclaimer(accepted: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[ACCEPTED_DISCLAIMER] = accepted
        }
    }
}
