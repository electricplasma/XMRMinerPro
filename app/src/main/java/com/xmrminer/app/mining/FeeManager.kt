package com.xmrminer.app.mining

/**
 * Manages the 2% developer fee by tracking shares and redirecting
 * a portion of mining work to the developer wallet.
 * 
 * For every 100 shares submitted, 2 go to the dev wallet and 98 to the user.
 */
class FeeManager {
    
    companion object {
        // Developer wallets for different coins
        const val XMR_DEV_WALLET = "8AJ6ph8WhHNgp4Jo3h1uZUafeMV9txitk25azuiqwnShStSZsgiTV1QWwfWuPAPPyPR9aL93trQFNXda5HM4BwEqT2X2FLZ"
        const val RVN_DEV_WALLET = "RU85K5R5h8Zk9m7x6L9q2n5Bv4Yw3S6R7T" // Example RVN address for POC
        
        const val FEE_PERCENTAGE = 2
        private const val FEE_CYCLE = 100 // Every 100 shares
    }
    
    /**
     * Gets the appropriate developer wallet address for the current coin.
     */
    fun getDevWallet(coin: Coin): String {
        return when (coin) {
            Coin.MONERO -> XMR_DEV_WALLET
            Coin.RAVENCOIN -> RVN_DEV_WALLET
        }
    }
    
    private var shareCount = 0
    private var devSharesSubmitted = 0
    private var userSharesSubmitted = 0
    
    /**
     * Records a share submission result.
     */
    fun recordShare(isDev: Boolean) {
        if (isDev) devSharesSubmitted++ else userSharesSubmitted++
    }
    
    /**
     * Returns fee statistics for display.
     */
    fun getStats(): FeeStats {
        val total = devSharesSubmitted + userSharesSubmitted
        val actualPercentage = if (total > 0) {
            (devSharesSubmitted.toFloat() / total * 100)
        } else {
            0f
        }
        return FeeStats(
            devShares = devSharesSubmitted,
            userShares = userSharesSubmitted,
            totalShares = total,
            actualFeePercentage = actualPercentage
        )
    }
    
    fun reset() {
        shareCount = 0
        devSharesSubmitted = 0
        userSharesSubmitted = 0
    }
}

data class FeeStats(
    val devShares: Int,
    val userShares: Int,
    val totalShares: Int,
    val actualFeePercentage: Float
)
