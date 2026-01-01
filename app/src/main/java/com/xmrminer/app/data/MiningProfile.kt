package com.xmrminer.app.data

/**
 * Mining profiles with pre-configured settings for different use cases.
 * Profiles balance between performance and device safety.
 */

data class MiningProfile(
    val id: String,
    val name: String,
    val description: String,
    val threadCount: Int,
    val intensity: Int,
    val maxTemperature: Int,
    val minBatteryLevel: Int,
    val mineOnlyWhenCharging: Boolean,
    val isEditable: Boolean = false,
    val icon: String = "⚙️"
)

/**
 * Predefined mining profiles for various use cases.
 */
object MiningProfiles {
    
    /**
     * Safe profile - minimal device impact, best for primary phones.
     */
    val safe = MiningProfile(
        id = "safe",
        name = "Safe Mode",
        description = "Minimal CPU usage. Best for your main phone.",
        threadCount = 1,
        intensity = 30,
        maxTemperature = 40,
        minBatteryLevel = 30,
        mineOnlyWhenCharging = true,
        icon = "🛡️"
    )
    
    /**
     * Balanced profile - moderate performance with good safety margins.
     */
    val balanced = MiningProfile(
        id = "balanced",
        name = "Balanced",
        description = "Moderate mining with reasonable protections.",
        threadCount = 2,
        intensity = 50,
        maxTemperature = 45,
        minBatteryLevel = 20,
        mineOnlyWhenCharging = true,
        icon = "⚖️"
    )
    
    /**
     * Performance profile - higher hashrate, more device stress.
     * Recommended only for dedicated mining devices.
     */
    val performance = MiningProfile(
        id = "performance",
        name = "Performance",
        description = "Maximum hashrate. Only for dedicated devices!",
        threadCount = Runtime.getRuntime().availableProcessors() - 1,
        intensity = 80,
        maxTemperature = 50,
        minBatteryLevel = 15,
        mineOnlyWhenCharging = false,
        icon = "🚀"
    )
    
    /**
     * Night mode - mines only when charging, good for overnight mining.
     */
    val nightMode = MiningProfile(
        id = "night",
        name = "Night Mode",
        description = "Moderate mining while charging overnight.",
        threadCount = 3,
        intensity = 60,
        maxTemperature = 42,
        minBatteryLevel = 50,
        mineOnlyWhenCharging = true,
        icon = "🌙"
    )
    
    /**
     * Custom profile - user-configurable settings.
     */
    fun createCustom(
        threadCount: Int,
        intensity: Int,
        maxTemperature: Int,
        minBatteryLevel: Int,
        mineOnlyWhenCharging: Boolean
    ) = MiningProfile(
        id = "custom",
        name = "Custom",
        description = "Your personalized mining settings.",
        threadCount = threadCount,
        intensity = intensity,
        maxTemperature = maxTemperature,
        minBatteryLevel = minBatteryLevel,
        mineOnlyWhenCharging = mineOnlyWhenCharging,
        isEditable = true,
        icon = "🔧"
    )
    
    /**
     * All preset profiles.
     */
    val allProfiles: List<MiningProfile> = listOf(
        safe,
        balanced,
        performance,
        nightMode
    )
    
    /**
     * Get profile by ID.
     */
    fun getProfileById(id: String): MiningProfile? = allProfiles.find { it.id == id }
    
    /**
     * Get default profile for new users.
     */
    fun getDefault(): MiningProfile = balanced
}

/**
 * Extension function to convert a MiningProfile to MiningConfig.
 */
fun MiningProfile.toMiningConfig(
    poolUrl: String,
    poolPort: Int,
    walletAddress: String,
    workerId: String = "android",
    hasAcceptedDisclaimer: Boolean = true
): MiningConfig = MiningConfig(
    poolUrl = poolUrl,
    poolPort = poolPort,
    walletAddress = walletAddress,
    workerId = workerId,
    threadCount = this.threadCount,
    intensity = this.intensity,
    mineOnlyWhenCharging = this.mineOnlyWhenCharging,
    maxTemperature = this.maxTemperature,
    minBatteryLevel = this.minBatteryLevel,
    hasAcceptedDisclaimer = hasAcceptedDisclaimer
)
