package com.xmrminer.app.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xmrminer.app.mining.StratumClient
import com.xmrminer.app.service.ServiceState
import com.xmrminer.app.ui.MiningViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: MiningViewModel,
    onNavigateToSettings: () -> Unit
) {
    val miningStats by viewModel.miningStats.collectAsState()
    val connectionState by viewModel.connectionState.collectAsState()
    val deviceState by viewModel.deviceState.collectAsState()
    val serviceState by viewModel.serviceState.collectAsState()
    val isMining by viewModel.isMining.collectAsState()
    val feeStats by viewModel.feeStats.collectAsState()
    val config by viewModel.config.collectAsState()
    val earningsEstimate by viewModel.earningsEstimate.collectAsState()
    val lifetimeStats by viewModel.lifetimeStats.collectAsState()
    val sessionHistory by viewModel.sessionHistory.collectAsState()
    val referralCount by viewModel.referralCount.collectAsState()
    val selectedProfile by viewModel.selectedProfile.collectAsState()
    val availableProfiles = viewModel.availableProfiles
    
    // Request notification permission
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Would request notification permission here
        }
    }
    
    // Bind to service when screen is visible
    LaunchedEffect(Unit) {
        viewModel.bindService()
    }
    
    DisposableEffect(Unit) {
        onDispose {
            viewModel.unbindService()
        }
    }
    
    val scrollState = rememberScrollState()
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.1f)
                    )
                )
            )
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = { 
                        Text(
                            "${config.selectedCoin.symbol} Miner Pro",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-1).sp
                        )
                    },
                    actions = {
                        IconButton(onClick = onNavigateToSettings) {
                            Icon(
                                Icons.Default.Settings, 
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent
                    )
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(scrollState)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            // Mining Status Card
            MiningStatusCard(
                coin = config.selectedCoin,
                isMining = isMining,
                serviceState = serviceState,
                hashRate = miningStats.hashRate,
                onToggleMining = {
                    if (isMining) {
                        viewModel.stopMining()
                    } else {
                        viewModel.startMining()
                    }
                },
                canStart = config.walletAddress.isNotBlank()
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Connection Status
            ConnectionCard(connectionState = connectionState)
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Earnings Estimate Card
            EarningsCard(
                coin = config.selectedCoin,
                estimate = earningsEstimate
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Profile Switcher
            ProfileSwitcher(
                profiles = availableProfiles,
                selectedProfile = selectedProfile,
                onProfileSelected = { viewModel.selectProfile(it) },
                isMining = isMining
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Lifetime Stats
            LifetimeStatsCard(
                coin = config.selectedCoin,
                lifetimeStats = lifetimeStats
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Referral Bonus (New)
            ReferralCard(
                coin = config.selectedCoin,
                referralCount = referralCount
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Session History (New)
            if (sessionHistory.isNotEmpty()) {
                SessionHistoryCard(sessions = sessionHistory)
                Spacer(modifier = Modifier.height(16.dp))
            }
            
            // Stats Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Check,
                    label = "Accepted",
                    value = "${miningStats.acceptedShares}",
                    color = Color(0xFF4CAF50)
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Close,
                    label = "Rejected",
                    value = "${miningStats.rejectedShares}",
                    color = Color(0xFFF44336)
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Timer,
                    label = "Uptime",
                    value = formatUptime(miningStats.uptime),
                    color = MaterialTheme.colorScheme.tertiary
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Memory,
                    label = "Threads",
                    value = "${miningStats.activeThreads}",
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Device Status
            DeviceStatusCard(
                batteryLevel = deviceState.batteryLevel,
                temperature = deviceState.temperature,
                isCharging = deviceState.isCharging
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Fee Info
            FeeInfoCard(
                devShares = feeStats.devShares,
                userShares = feeStats.userShares,
                feePercentage = feeStats.actualFeePercentage
            )
        }
    }
}

@Composable
private fun MiningStatusCard(
    coin: com.xmrminer.app.data.Coin,
    isMining: Boolean,
    serviceState: ServiceState,
    hashRate: Double,
    onToggleMining: () -> Unit,
    canStart: Boolean
) {
    val glowScale by animateFloatAsState(
        targetValue = if (isMining) 1.02f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_scale"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = glowScale
                scaleY = glowScale
            },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (isMining) 
                MaterialTheme.colorScheme.primary.copy(alpha = 0.9f) 
            else 
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isMining) Color.White.copy(alpha = 0.3f) else Color.Gray.copy(alpha = 0.2f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Hash Rate Display
            Text(
                text = "%.2f".format(hashRate),
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Bold,
                color = if (isMining) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "H/s",
                style = MaterialTheme.typography.titleLarge,
                color = if (isMining) Color.White.copy(alpha = 0.8f) 
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Status text
            Text(
                text = when (serviceState) {
                    is ServiceState.Mining -> "MINING ACTIVE"
                    is ServiceState.Connecting -> "CONNECTING..."
                    is ServiceState.Paused -> "PAUSED: ${serviceState.reason}"
                    is ServiceState.Error -> "ERROR: ${serviceState.message}"
                    is ServiceState.Idle -> "READY TO MINE"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
                color = if (isMining) Color.White.copy(alpha = 0.9f) 
                    else MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Start/Stop Button
            Button(
                onClick = onToggleMining,
                enabled = canStart || isMining,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isMining) Color.White else MaterialTheme.colorScheme.primary,
                    contentColor = if (isMining) MaterialTheme.colorScheme.primary else Color.White
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp)
            ) {
                Icon(
                    imageVector = if (isMining) Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = if (isMining) "STOP MINING" else 
                        if (canStart) "START MINING" else "CONFIGURE WALLET",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@Composable
private fun ConnectionCard(connectionState: StratumClient.ConnectionState) {
    val (icon, text, color) = when (connectionState) {
        is StratumClient.ConnectionState.Connected -> 
            Triple(Icons.Default.Wifi, "Connected to ${connectionState.poolInfo}", Color(0xFF4CAF50))
        is StratumClient.ConnectionState.Connecting -> 
            Triple(Icons.Default.Sync, "Connecting...", Color(0xFFFF9800))
        is StratumClient.ConnectionState.Error -> 
            Triple(Icons.Default.WifiOff, connectionState.message, Color(0xFFF44336))
        is StratumClient.ConnectionState.Disconnected -> 
            Triple(Icons.Default.WifiOff, "Disconnected", MaterialTheme.colorScheme.onSurfaceVariant)
    }
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ),
        border = BorderStroke(1.dp, Color.Gray.copy(alpha = 0.1f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    value: String,
    color: Color
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ),
        border = BorderStroke(1.dp, Color.Gray.copy(alpha = 0.1f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun DeviceStatusCard(
    batteryLevel: Int,
    temperature: Float,
    isCharging: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ),
        border = BorderStroke(1.dp, Color.Gray.copy(alpha = 0.1f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "DEVICE STATUS",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            
            Spacer(modifier = Modifier.height(20.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatusItem(
                    icon = if (isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                    label = "$batteryLevel%",
                    subLabel = "Battery",
                    color = when {
                        batteryLevel > 50 -> Color(0xFF4CAF50)
                        batteryLevel > 20 -> Color(0xFFFF9800)
                        else -> Color(0xFFF44336)
                    }
                )
                
                StatusItem(
                    icon = Icons.Default.Thermostat,
                    label = "%.1f°C".format(temperature),
                    subLabel = "Temp",
                    color = when {
                        temperature < 40 -> Color(0xFF4CAF50)
                        temperature < 50 -> Color(0xFFFF9800)
                        else -> Color(0xFFF44336)
                    }
                )
                
                StatusItem(
                    icon = if (isCharging) Icons.Default.ElectricBolt else Icons.Default.PowerOff,
                    label = if (isCharging) "Charging" else "Battery",
                    subLabel = "Power",
                    color = if (isCharging) Color(0xFF4CAF50) else Color.Gray
                )
            }
        }
    }
}

@Composable
private fun StatusItem(
    icon: ImageVector,
    label: String,
    subLabel: String,
    color: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(28.dp))
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = label, fontWeight = FontWeight.Black, style = MaterialTheme.typography.bodyMedium)
        Text(text = subLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FeeInfoCard(
    devShares: Int,
    userShares: Int,
    feePercentage: Float
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "TRANSPARENCY & FEES",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Fixed 2% Developer Fee | Shared Mining Logic",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EarningsCard(
    coin: com.xmrminer.app.data.Coin,
    estimate: com.xmrminer.app.mining.EarningsCalculator.EarningsEstimate
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "ESTIMATED EARNINGS",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = Icons.Default.Insights,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            
            Spacer(modifier = Modifier.height(20.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "%.6f %s".format(estimate.daily, coin.symbol),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "DAILY REWARD",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "$%.2f".format(estimate.dailyUsd),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "USD VALUE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            Divider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "WEEKLY: %.4f %s (~$%.2f)".format(estimate.weekly, coin.symbol, estimate.weeklyUsd),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "PRICE: $%.0f".format(estimate.xmrPriceUsd),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun ReferralCard(
    coin: com.xmrminer.app.data.Coin,
    referralCount: Int
) {
    var showDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { showDialog = true },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF673AB7).copy(alpha = 0.1f)
        ),
        border = BorderStroke(1.dp, Color(0xFF673AB7).copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier
                .padding(20.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "REFERRAL PROGRAM",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF9575CD)
                )
                Text(
                    text = "Share & Boost Hashrate by +5%",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Icon(Icons.Default.Share, contentDescription = null, tint = Color(0xFF9575CD))
        }
    }
    
    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Global Expansion", fontWeight = FontWeight.Black) },
            text = { 
                Column {
                    Text("Help us grow the network! Share your link to gain a permanent boost.")
                    Spacer(modifier = Modifier.height(20.dp))
                    OutlinedTextField(
                        value = "https://xmrminer.app/ref/user_77X",
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        label = { Text("Referral Link") },
                        trailingIcon = {
                            IconButton(onClick = {
                                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                val clip = android.content.ClipData.newPlainText("Referral", "https://xmrminer.app/ref/user_77X")
                                clipboard.setPrimaryClip(clip)
                            }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy")
                            }
                        }
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val sendIntent: Intent = Intent().apply {
                        action = Intent.ACTION_SEND
                        putExtra(Intent.EXTRA_TEXT, "Mining ${coin.fullName} on mobile! Join me: https://xmrminer.app/ref/user_77X")
                        type = "text/plain"
                    }
                    context.startActivity(Intent.createChooser(sendIntent, null))
                    showDialog = false
                }) {
                    Text("SHARE NOW")
                }
            }
        )
    }
}

@Composable
private fun SessionHistoryCard(sessions: List<com.xmrminer.app.data.MiningSession>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
        ),
        border = BorderStroke(1.dp, Color.Gray.copy(alpha = 0.05f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "RECENT SESSIONS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            
            sessions.take(5).forEachIndexed { index, session ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        val dateText = try {
                            java.text.DateFormat.getDateTimeInstance(
                                java.text.DateFormat.SHORT, 
                                java.text.DateFormat.SHORT
                            ).format(java.util.Date(session.date))
                        } catch (e: Exception) {
                            session.date
                        }
                        
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = session.poolName.substringBefore("."),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "%.2f H/s".format(session.avgHashRate),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${session.acceptedShares} SHARES",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    }
                }
                if (index < sessions.take(5).size - 1) {
                    Divider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)
                    )
                }
            }
        }
    }
}

@Composable
private fun LifetimeStatsCard(
    coin: com.xmrminer.app.data.Coin,
    lifetimeStats: com.xmrminer.app.data.LifetimeStats
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ),
        border = BorderStroke(1.dp, Color.Gray.copy(alpha = 0.1f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "LIFETIME CONTRIBUTIONS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(text = formatHashCount(lifetimeStats.totalHashes), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                    Text(text = "TOTAL HASHES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "${lifetimeStats.totalAcceptedShares}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                    Text(text = "ACCEPTED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(text = "${lifetimeStats.totalSessions}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                    Text(text = "SESSIONS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private fun formatHashCount(hashes: Long): String {
    return when {
        hashes >= 1_000_000_000 -> "%.2f GH".format(hashes / 1_000_000_000f)
        hashes >= 1_000_000 -> "%.2f MH".format(hashes / 1_000_000f)
        hashes >= 1_000 -> "%.2f KH".format(hashes / 1_000f)
        else -> "$hashes H"
    }
}

@Composable
private fun ProfileSwitcher(
    profiles: List<com.xmrminer.app.data.MiningProfile>,
    selectedProfile: com.xmrminer.app.data.MiningProfile,
    onProfileSelected: (com.xmrminer.app.data.MiningProfile) -> Unit,
    isMining: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ),
        border = BorderStroke(1.dp, Color.Gray.copy(alpha = 0.1f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "PERFORMANCE PROFILE",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                profiles.forEach { profile ->
                    val isSelected = selectedProfile.id == profile.id
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.small)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary 
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            )
                            .clickable(enabled = !isMining) { onProfileSelected(profile) }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = profile.icon, fontSize = 20.sp)
                            Text(
                                text = profile.name,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatUptime(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return "%02d:%02d:%02d".format(hours, minutes, secs)
}

