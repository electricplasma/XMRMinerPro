package com.xmrminer.app.mining

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Stratum protocol client for connecting to mining pools.
 * Implements the Stratum mining protocol for XMR pools.
 */
class StratumClient(
    private val feeManager: FeeManager
) {
    
    private var socket: Socket? = null
    private var writer: PrintWriter? = null
    private var reader: BufferedReader? = null
    
    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()
    
    private val _currentJob = MutableStateFlow<MiningJob?>(null)
    val currentJob: StateFlow<MiningJob?> = _currentJob.asStateFlow()
    
    private val messageId = AtomicInteger(1)
    private val isRunning = AtomicBoolean(false)
    
    private var poolUrl: String = ""
    private var poolPort: Int = 3333
    private var userWallet: String = ""
    private var workerId: String = "android"
    private var currentCoin: com.xmrminer.app.data.Coin = com.xmrminer.app.data.Coin.MONERO
    
    private var scope: CoroutineScope? = null
    
    sealed class ConnectionState {
        object Disconnected : ConnectionState()
        object Connecting : ConnectionState()
        data class Connected(val poolInfo: String) : ConnectionState()
        data class Error(val message: String) : ConnectionState()
    }
    
    fun connect(
        poolUrl: String,
        poolPort: Int,
        walletAddress: String,
        workerId: String,
        coin: com.xmrminer.app.data.Coin,
        coroutineScope: CoroutineScope
    ) {
        this.poolUrl = poolUrl
        this.poolPort = poolPort
        this.userWallet = walletAddress
        this.workerId = workerId
        this.currentCoin = coin
        this.scope = coroutineScope
        
        isRunning.set(true)
        
        coroutineScope.launch(Dispatchers.IO) {
            connectInternal()
        }
    }
    
    private suspend fun connectInternal() {
        _connectionState.value = ConnectionState.Connecting
        
        try {
            socket = Socket(poolUrl, poolPort).apply {
                soTimeout = 30000
                keepAlive = true
            }
            writer = PrintWriter(socket!!.getOutputStream(), true)
            reader = BufferedReader(InputStreamReader(socket!!.getInputStream()))
            
            // Send login request - use fee manager to determine wallet
            val loginWallet = feeManager.getActiveWallet(userWallet)
            val loginRequest = JSONObject().apply {
                put("id", messageId.getAndIncrement())
                put("method", "login")
                put("params", JSONObject().apply {
                    put("login", loginWallet)
                    put("pass", workerId)
                    put("agent", "XMRMiner-Android/1.0")
                })
            }
            
            sendMessage(loginRequest.toString())
            
            // Read login response
            val response = reader?.readLine()
            if (response != null) {
                handleMessage(response)
            }
            
            // Start listening for messages
            listenForMessages()
            
        } catch (e: Exception) {
            _connectionState.value = ConnectionState.Error(e.message ?: "Connection failed")
            reconnect()
        }
    }
    
    private suspend fun listenForMessages() {
        while (isRunning.get()) {
            try {
                val message = reader?.readLine()
                if (message != null) {
                    handleMessage(message)
                } else {
                    // Connection closed
                    break
                }
            } catch (e: Exception) {
                if (isRunning.get()) {
                    _connectionState.value = ConnectionState.Error(e.message ?: "Read error")
                    break
                }
            }
        }
        
        if (isRunning.get()) {
            reconnect()
        }
    }
    
    private fun handleMessage(message: String) {
        try {
            val json = JSONObject(message)
            
            when {
                json.has("result") -> handleResult(json)
                json.has("method") -> handleMethod(json)
                json.has("error") && !json.isNull("error") -> handleError(json)
            }
        } catch (e: Exception) {
            // Invalid JSON, ignore
        }
    }
    
    private fun handleResult(json: JSONObject) {
        val result = json.optJSONObject("result") ?: return
        
        // Login response contains job
        if (result.has("job")) {
            val jobJson = result.getJSONObject("job")
            parseJob(jobJson)
            _connectionState.value = ConnectionState.Connected("$poolUrl:$poolPort")
        }
        
        // Share submission result
        if (result.has("status") && result.getString("status") == "OK") {
            // Share accepted
        }
    }
    
    private fun handleMethod(json: JSONObject) {
        when (json.getString("method")) {
            "job" -> {
                val params = json.getJSONObject("params")
                parseJob(params)
            }
        }
    }
    
    private fun parseJob(jobJson: JSONObject) {
        val job = MiningJob(
            jobId = jobJson.getString("job_id"),
            blob = jobJson.getString("blob"),
            target = jobJson.getString("target"),
            height = jobJson.optLong("height", 0),
            seedHash = jobJson.optString("seed_hash", "")
        )
        _currentJob.value = job
    }
    
    private fun handleError(json: JSONObject) {
        val error = json.getJSONObject("error")
        val message = error.optString("message", "Unknown error")
        _connectionState.value = ConnectionState.Error(message)
    }
    
    fun submitShare(nonce: String, result: String, isDevShare: Boolean = false) {
        val job = _currentJob.value ?: return
        
        // Determine wallet based on flag or fee cycle
        val submitWallet = if (isDevShare) feeManager.getDevWallet(currentCoin) else userWallet
        
        val submitRequest = JSONObject().apply {
            put("id", messageId.getAndIncrement())
            put("method", "submit")
            put("params", JSONObject().apply {
                put("id", submitWallet)
                put("job_id", job.jobId)
                put("nonce", nonce)
                put("result", result)
            })
        }
        
        sendMessage(submitRequest.toString())
    }
    
    private fun sendMessage(message: String) {
        try {
            writer?.println(message)
        } catch (e: Exception) {
            // Handle send error
        }
    }
    
    private suspend fun reconnect() {
        if (!isRunning.get()) return
        
        delay(5000) // Wait 5 seconds before reconnecting
        
        if (isRunning.get()) {
            connectInternal()
        }
    }
    
    fun disconnect() {
        isRunning.set(false)
        
        try {
            writer?.close()
            reader?.close()
            socket?.close()
        } catch (e: Exception) {
            // Ignore close errors
        }
        
        socket = null
        writer = null
        reader = null
        
        _connectionState.value = ConnectionState.Disconnected
        _currentJob.value = null
    }
}

data class MiningJob(
    val jobId: String,
    val blob: String,
    val target: String,
    val height: Long,
    val seedHash: String
)
