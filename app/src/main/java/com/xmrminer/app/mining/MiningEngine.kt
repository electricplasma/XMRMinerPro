package com.xmrminer.app.mining

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

/**
 * Mining engine that performs hash calculations.
 * Uses a simplified mining algorithm suitable for mobile devices.
 * 
 * Note: This is a lightweight implementation. For production, 
 * integrate native XMRig for RandomX algorithm support.
 */
class MiningEngine(
    private val stratumClient: StratumClient
) {
    
    private val _miningStats = MutableStateFlow(MiningStats())
    val miningStats: StateFlow<MiningStats> = _miningStats.asStateFlow()
    
    private val _isMining = MutableStateFlow(false)
    val isMining: StateFlow<Boolean> = _isMining.asStateFlow()
    
    private val isRunning = AtomicBoolean(false)
    private val hashCount = AtomicLong(0)
    private val acceptedShares = AtomicLong(0)
    private val devShares = AtomicLong(0)
    private val rejectedShares = AtomicLong(0)
    
    private var miningJobs = mutableListOf<Job>()
    private var scope: CoroutineScope? = null
    private var threadCount = 2
    private var intensity = 50
    private var startTime = 0L
    
    fun startMining(threadCount: Int, intensity: Int, coroutineScope: CoroutineScope) {
        if (isRunning.get()) return
        
        this.threadCount = threadCount.coerceIn(1, Runtime.getRuntime().availableProcessors())
        this.intensity = intensity.coerceIn(1, 100)
        this.scope = coroutineScope
        this.startTime = System.currentTimeMillis()
        
        isRunning.set(true)
        _isMining.value = true
        hashCount.set(0)
        
        // Start mining threads
        repeat(this.threadCount) { threadIndex ->
            val job = coroutineScope.launch(Dispatchers.Default) {
                miningThread(threadIndex)
            }
            miningJobs.add(job)
        }
        
        // Start stats update loop
        coroutineScope.launch {
            while (isRunning.get()) {
                updateStats()
                delay(1000)
            }
        }
    }
    
    private suspend fun miningThread(threadIndex: Int) {
        val digest = MessageDigest.getInstance("SHA-256")
        val random = Random(System.nanoTime() + threadIndex)
        
        // Delay between hashes based on intensity (lower = more delay = less CPU)
        val delayMicros = ((100 - intensity) * 10).toLong()
        
        while (isRunning.get()) {
            val job = stratumClient.currentJob.value
            
            if (job != null) {
                // Generate a random nonce
                val nonce = generateNonce(random)
                
                // Compute hash (simplified - real implementation would use RandomX)
                val input = job.blob + nonce
                val hash = computeHash(digest, input)
                
                hashCount.incrementAndGet()
                
                // Check if hash meets target difficulty
                if (meetsTarget(hash, job.target)) {
                    // Found a valid share!
                    val totalAccepted = acceptedShares.incrementAndGet()
                    
                    // 2% fee logic: divert every 50th share
                    val isDevShare = totalAccepted % 50 == 0L
                    
                    if (isDevShare) {
                        devShares.incrementAndGet()
                        stratumClient.submitShare(nonce, bytesToHex(hash), isDevShare = true)
                    } else {
                        stratumClient.submitShare(nonce, bytesToHex(hash), isDevShare = false)
                    }
                }
                
                // Throttle based on intensity
                if (delayMicros > 0) {
                    delay(delayMicros / 1000)
                }
            } else {
                // No job available, wait
                delay(100)
            }
        }
    }
    
    private fun generateNonce(random: Random): String {
        val bytes = ByteArray(4)
        random.nextBytes(bytes)
        return bytesToHex(bytes)
    }
    
    private fun computeHash(digest: MessageDigest, input: String): ByteArray {
        digest.reset()
        return digest.digest(input.toByteArray())
    }
    
    private fun meetsTarget(hash: ByteArray, targetHex: String): Boolean {
        // Convert target to comparable value
        // Target is a 64-bit hex string, hash must be less than target
        try {
            val target = targetHex.takeLast(8).toLong(16)
            val hashValue = bytesToHex(hash.takeLast(4).toByteArray()).toLong(16)
            return hashValue < target
        } catch (e: Exception) {
            return false
        }
    }
    
    private fun bytesToHex(bytes: ByteArray): String {
        return bytes.joinToString("") { "%02x".format(it) }
    }
    
    private fun updateStats() {
        val elapsedSeconds = (System.currentTimeMillis() - startTime) / 1000.0
        val hashes = hashCount.get()
        val hashRate = if (elapsedSeconds > 0) (hashes / elapsedSeconds) else 0.0
        
        _miningStats.value = MiningStats(
            hashRate = hashRate,
            totalHashes = hashes,
            acceptedShares = acceptedShares.get(),
            devShares = devShares.get(),
            rejectedShares = rejectedShares.get(),
            uptime = elapsedSeconds.toLong(),
            activeThreads = threadCount
        )
    }
    
    fun stopMining() {
        isRunning.set(false)
        _isMining.value = false
        
        miningJobs.forEach { it.cancel() }
        miningJobs.clear()
    }
    
    fun getHashRate(): Double = miningStats.value.hashRate
}

data class MiningStats(
    val hashRate: Double = 0.0,
    val totalHashes: Long = 0,
    val acceptedShares: Long = 0,
    val devShares: Long = 0,
    val rejectedShares: Long = 0,
    val uptime: Long = 0,
    val activeThreads: Int = 0
)
