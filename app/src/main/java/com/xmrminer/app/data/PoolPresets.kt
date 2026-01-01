package com.xmrminer.app.data

/**
 * Pre-configured mining pool definitions for easy setup.
 * Supports multiple ASIC-resistant coins: Monero (XMR) and Ravencoin (RVN).
 */

enum class Coin(val symbol: String, val fullName: String) {
    MONERO("XMR", "Monero"),
    RAVENCOIN("RVN", "Ravencoin")
}

enum class PoolType {
    POOL,       // Traditional mining pool
    P2POOL,     // Decentralized P2Pool sidechain
    SOLO        // Solo mining (direct to daemon)
}

enum class MiningAlgorithm {
    RANDOM_X,   // Monero's current algorithm (CPU)
    KAWPOW,     // Ravencoin's algorithm (GPU-friendly)
    CN_LITE,    // CryptoNight-Lite
    CN_HEAVY    // CryptoNight-Heavy
}

data class Pool(
    val id: String,
    val name: String,
    val description: String,
    val url: String,
    val port: Int,
    val coin: Coin = Coin.MONERO,
    val sslPort: Int? = null,
    val type: PoolType = PoolType.POOL,
    val algorithm: MiningAlgorithm = MiningAlgorithm.RANDOM_X,
    val poolFee: Float = 1.0f,
    val minPayout: Float = 0.01f,
    val region: String = "Global",
    val isRecommended: Boolean = false
)

object PoolPresets {
    
    // --- Monero Pools ---
    val supportXmr = Pool(
        id = "supportxmr",
        name = "SupportXMR",
        description = "One of the largest and most reliable Monero pools",
        url = "pool.supportxmr.com",
        port = 3333,
        sslPort = 443,
        coin = Coin.MONERO,
        algorithm = MiningAlgorithm.RANDOM_X,
        poolFee = 0.6f,
        minPayout = 0.01f,
        region = "Global",
        isRecommended = true
      Step Id: 303
    )
    
    val moneroOcean = Pool(
        id = "moneroocean",
        name = "MoneroOcean",
        description = "Auto-switching pool for maximum profitability",
        url = "gulf.moneroocean.stream",
        port = 10001,
        sslPort = 20001,
        coin = Coin.MONERO,
        algorithm = MiningAlgorithm.RANDOM_X,
        poolFee = 0.0f,
        minPayout = 0.003f,
        region = "Global",
        isRecommended = true
    )

    val p2poolMini = Pool(
        id = "p2pool_mini",
        name = "P2Pool Mini",
        description = "Decentralized mining - no pool fees, low hashrate friendly",
        url = "p2pmd.xmrvsbeast.com",
        port = 4444,
        coin = Coin.MONERO,
        algorithm = MiningAlgorithm.RANDOM_X,
        type = PoolType.P2POOL,
        poolFee = 0.0f,
        minPayout = 0.0003f,
        region = "Global",
        isRecommended = true
    )

    // --- Ravencoin Pools ---
    val ravenminer = Pool(
        id = "ravenminer_rvn",
        name = "RavenMiner",
        description = "Popular and stable Ravencoin pool",
        url = "stratum.ravenminer.com",
        port = 3838,
        coin = Coin.RAVENCOIN,
        algorithm = MiningAlgorithm.KAWPOW,
        poolFee = 0.5f,
        minPayout = 5.0f,
        region = "Global",
        isRecommended = true
    )

    val flypoolRvn = Pool(
        id = "flypool_rvn",
        name = "Flypool RVN",
        description = "Professional pool from the Bitfly team",
        url = "stratum-ravencoin.flypool.org",
        port = 3333,
        coin = Coin.RAVENCOIN,
        algorithm = MiningAlgorithm.KAWPOW,
        poolFee = 1.0f,
        minPayout = 1.0f,
        region = "Global"
    )

    val twoMinersRvn = Pool(
        id = "2miners_rvn",
        name = "2Miners RVN",
        description = "Large pool with excellent stats and PPLNS payouts",
        url = "rvn.2miners.com",
        port = 6060,
        coin = Coin.RAVENCOIN,
        algorithm = MiningAlgorithm.KAWPOW,
        poolFee = 1.0f,
        minPayout = 10.0f,
        region = "Europe"
    )
    
    val allPools: List<Pool> = listOf(
        supportXmr, moneroOcean, p2poolMini,
        ravenminer, flypoolRvn, twoMinersRvn
    ).sortedByDescending { it.isRecommended }
    
    fun getPoolsForCoin(coin: Coin): List<Pool> = allPools.filter { it.coin == coin }
    
    fun getPoolById(id: String): Pool? = allPools.find { it.id == id }
    
    fun getRecommendedPools(): List<Pool> = allPools.filter { it.isRecommended }
    
    fun createCustomPool(
        name: String,
        url: String,
        port: Int,
        coin: Coin = Coin.MONERO,
        algo: MiningAlgorithm = MiningAlgorithm.RANDOM_X,
        poolFee: Float = 1.0f
    ): Pool = Pool(
        id = "custom_${System.currentTimeMillis()}",
        name = name,
        description = "Custom pool configuration",
        url = url,
        port = port,
        coin = coin,
        algorithm = algo,
        poolFee = poolFee,
        region = "Custom"
    )
}
