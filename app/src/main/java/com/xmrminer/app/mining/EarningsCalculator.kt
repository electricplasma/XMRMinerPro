package com.xmrminer.app.mining

import com.xmrminer.app.data.Coin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Calculates estimated mining earnings based on hashrate and network conditions.
 * Supports Monero (XMR) and Ravencoin (RVN).
 */
class EarningsCalculator {
    
    companion object {
        // Monero (XMR) network constants
        const val XMR_BLOCK_REWARD = 0.6
        const val XMR_BLOCKS_PER_DAY = 720
        const val XMR_NETWORK_HASHRATE_GH = 2.5
        
        // Ravencoin (RVN) network constants
        const val RVN_BLOCK_REWARD = 2500.0
        const val RVN_BLOCKS_PER_DAY = 1440
        const val RVN_NETWORK_HASHRATE_TH = 3.0 // ~3 TH/s
        
        // Fee constants
        const val DEV_FEE_PERCENT = 2.0f
        const val DEFAULT_POOL_FEE_PERCENT = 1.0f
        
        // Price caching
        private val priceCache = mutableMapOf<Coin, Double>()
        private val lastFetchMap = mutableMapOf<Coin, Long>()
        private const val PRICE_CACHE_DURATION_MS = 5 * 60 * 1000
    }
    
    /**
     * Estimates coin earnings per day based on hashrate.
     */
    fun estimateDailyEarnings(
        coin: Coin,
        hashRateHps: Double,
        poolFeePercent: Float = DEFAULT_POOL_FEE_PERCENT
    ): Double {
        if (hashRateHps <= 0) return 0.0
        
        val (networkHashrateHps, dailyEmission) = when (coin) {
            Coin.MONERO -> {
                (XMR_NETWORK_HASHRATE_GH * 1_000_000_000.0) to (XMR_BLOCK_REWARD * XMR_BLOCKS_PER_DAY)
            }
            Coin.RAVENCOIN -> {
                (RVN_NETWORK_HASHRATE_TH * 1_000_000_000_000.0) to (RVN_BLOCK_REWARD * RVN_BLOCKS_PER_DAY)
            }
        }
        
        val hashShare = hashRateHps / networkHashrateHps
        val grossEarnings = hashShare * dailyEmission
        
        // Apply fees
        val afterPoolFee = grossEarnings * (1 - poolFeePercent / 100.0)
        val afterDevFee = afterPoolFee * (1 - DEV_FEE_PERCENT / 100.0)
        
        return afterDevFee
    }
    
    data class EarningsEstimate(
        val daily: Double,
        val weekly: Double,
        val monthly: Double,
        val dailyUsd: Double,
        val weeklyUsd: Double,
        val monthlyUsd: Double,
        val xmrPriceUsd: Double,
        val hashRateHps: Double,
        val effectiveFeePercent: Float
    )
    
    fun calculateEstimates(
        coin: Coin,
        hashRateHps: Double,
        poolFeePercent: Float = DEFAULT_POOL_FEE_PERCENT,
        priceUsd: Double? = null
    ): EarningsEstimate {
        val currentPrice = priceUsd ?: priceCache[coin] ?: (if (coin == Coin.MONERO) 150.0 else 0.02)
        val daily = estimateDailyEarnings(coin, hashRateHps, poolFeePercent)
        val weekly = daily * 7
        val monthly = daily * 30
        
        return EarningsEstimate(
            daily = daily,
            weekly = weekly,
            monthly = monthly,
            dailyUsd = daily * currentPrice,
            weeklyUsd = weekly * currentPrice,
            monthlyUsd = monthly * currentPrice,
            xmrPriceUsd = currentPrice,
            hashRateHps = hashRateHps,
            effectiveFeePercent = poolFeePercent + DEV_FEE_PERCENT
        )
    }
    
    /**
     * Fetches current price from CoinGecko API.
     */
    suspend fun fetchPrice(coin: Coin): Double = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val lastFetch = lastFetchMap[coin] ?: 0L
        
        if (now - lastFetch < PRICE_CACHE_DURATION_MS) {
            return@withContext priceCache[coin] ?: (if (coin == Coin.MONERO) 150.0 else 0.02)
        }
        
        val coinId = when (coin) {
            Coin.MONERO -> "monero"
            Coin.RAVENCOIN -> "ravencoin"
        }
        
        try {
            val url = URL("https://api.coingecko.com/api/v3/simple/price?ids=$coinId&vs_currencies=usd")
            val connection = url.openConnection() as HttpURLConnection
            connection.apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 10000
                setRequestProperty("Accept", "application/json")
            }
            
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val response = connection.inputStream.bufferedReader().readText()
                val json = JSONObject(response)
                val price = json.getJSONObject(coinId).getDouble("usd")
                
                priceCache[coin] = price
                lastFetchMap[coin] = now
                
                return@withContext price
            }
        } catch (e: Exception) {
            // Log error or ignore
        }
        
        priceCache[coin] ?: (if (coin == Coin.MONERO) 150.0 else 0.02)
    }
    
    fun getEarningsDisclaimer(): String {
        return """
            ⚠️ Important:
            • Phone mining earnings are extremely low
            • Electricity costs likely exceed earnings
            • Device wear may cost more than profits
            • Estimates assume ideal conditions
            • Actual earnings may be much lower
        """.trimIndent()
    }
}
