package com.xmrminer.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xmrminer.app.ui.MiningViewModel
import com.xmrminer.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: MiningViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val config by viewModel.config.collectAsState()
    val isMining by viewModel.isMining.collectAsState()
    val scrollState = rememberScrollState()
    
    // Local state for editing
    var poolUrl by remember(config.poolUrl) { mutableStateOf(config.poolUrl) }
    var poolPort by remember(config.poolPort) { mutableStateOf(config.poolPort.toString()) }
    var walletAddress by remember(config.walletAddress) { mutableStateOf(config.walletAddress) }
    var workerId by remember(config.workerId) { mutableStateOf(config.workerId) }
    var threadCount by remember(config.threadCount) { mutableStateOf(config.threadCount.toFloat()) }
    var intensity by remember(config.intensity) { mutableStateOf(config.intensity.toFloat()) }
    var mineOnlyCharging by remember(config.mineOnlyWhenCharging) { mutableStateOf(config.mineOnlyWhenCharging) }
    var maxTemp by remember(config.maxTemperature) { mutableStateOf(config.maxTemperature.toFloat()) }
    var minBattery by remember(config.minBatteryLevel) { mutableStateOf(config.minBatteryLevel.toFloat()) }
    var msrEnabled by remember { mutableStateOf(false) }
    var remoteAlertsEnabled by remember { mutableStateOf(false) }
    var showQrScanner by remember { mutableStateOf(false) }
    
    val selectedPool by viewModel.selectedPool.collectAsState()
    val availablePools = viewModel.availablePools
    val availableProfiles = viewModel.availableProfiles
    val selectedProfile by viewModel.selectedProfile.collectAsState()
    
    // Max threads based on CPU
    val maxThreads = Runtime.getRuntime().availableProcessors()
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.02f)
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
                            "Settings", 
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black
                        ) 
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
                    .padding(20.dp)
            ) {
                // Section: Currency
                SettingsSection(title = "Mining Currency", icon = Icons.Default.CurrencyExchange) {
                    val availableCoins = viewModel.availableCoins
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        availableCoins.forEach { coin ->
                            FilterChip(
                                selected = config.selectedCoin == coin,
                                onClick = { viewModel.setCoin(coin) },
                                label = { Text(coin.fullName, fontWeight = FontWeight.Bold) },
                                leadingIcon = if (config.selectedCoin == coin) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(24.dp))

                // Section: Pool
                SettingsSection(title = "Pool Network", icon = Icons.Default.Cloud) {
                    Text(
                        text = "Suggested Presets",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    val coinPools = com.xmrminer.app.data.PoolPresets.getPoolsForCoin(config.selectedCoin)
                    PoolPresetSelector(
                        pools = coinPools,
                        selectedPool = selectedPool,
                        onPoolSelected = { 
                            viewModel.selectPool(it)
                            poolUrl = it.url
                            poolPort = it.port.toString()
                        },
                        enabled = !isMining
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    OutlinedTextField(
                        value = poolUrl,
                        onValueChange = { poolUrl = it },
                        label = { Text("Pool URL") },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isMining,
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        leadingIcon = { Icon(Icons.Default.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    OutlinedTextField(
                        value = poolPort,
                        onValueChange = { poolPort = it.filter { c -> c.isDigit() } },
                        label = { Text("Port") },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isMining,
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        leadingIcon = { Icon(Icons.Default.Router, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                    )
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // Section: Wallet
                SettingsSection(title = "Wallet Address", icon = Icons.Default.Wallet) {
                    OutlinedTextField(
                        value = walletAddress,
                        onValueChange = { walletAddress = it },
                        label = { Text("${config.selectedCoin.symbol} Address") },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isMining,
                        shape = MaterialTheme.shapes.medium,
                        leadingIcon = { Icon(Icons.Default.VpnKey, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        trailingIcon = {
                            IconButton(onClick = { showQrScanner = true }) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan QR", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    OutlinedTextField(
                        value = workerId,
                        onValueChange = { workerId = it },
                        label = { Text("Worker ID") },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isMining,
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        leadingIcon = { Icon(Icons.Default.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                    )
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // Section: Performance
                SettingsSection(title = "Mining Profile", icon = Icons.Default.Speed) {
                    ProfileSelector(
                        profiles = availableProfiles,
                        selectedProfile = selectedProfile,
                        onProfileSelected = { profile ->
                            viewModel.selectProfile(profile)
                            threadCount = profile.threadCount.toFloat()
                            intensity = profile.intensity.toFloat()
                            mineOnlyCharging = profile.mineOnlyWhenCharging
                            maxTemp = profile.maxTemperature.toFloat()
                            minBattery = profile.minBatteryLevel.toFloat()
                        },
                        enabled = !isMining
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Memory, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "CPU Threads: ${threadCount.toInt()}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = threadCount,
                        onValueChange = { threadCount = it },
                        valueRange = 1f..maxThreads.toFloat(),
                        steps = if (maxThreads > 1) maxThreads - 2 else 0,
                        enabled = !isMining,
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.FlashOn, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Intensity: ${intensity.toInt()}%",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = intensity,
                        onValueChange = { intensity = it },
                        valueRange = 10f..100f,
                        enabled = !isMining,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // Section: Hardware Safety
                SettingsSection(title = "Hardware Safety", icon = Icons.Default.Security) {
                    SafetyToggle(
                        label = "Mine only while charging",
                        description = "Recommended for battery health",
                        checked = mineOnlyCharging,
                        onCheckedChange = { mineOnlyCharging = it },
                        enabled = !isMining
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Thermostat, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Temp Limit: ${maxTemp.toInt()}°C",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = maxTemp,
                        onValueChange = { maxTemp = it },
                        valueRange = 30f..60f,
                        enabled = !isMining,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                
                Spacer(modifier = Modifier.height(32.dp))
                
                // Save Button
                Button(
                    onClick = {
                        viewModel.updateConfig { _ ->
                            com.xmrminer.app.data.MiningConfig(
                                poolUrl = poolUrl,
                                poolPort = poolPort.toIntOrNull() ?: 3333,
                                walletAddress = walletAddress,
                                workerId = workerId,
                                threadCount = threadCount.toInt(),
                                intensity = intensity.toInt(),
                                mineOnlyWhenCharging = mineOnlyCharging,
                                maxTemperature = maxTemp.toInt(),
                                minBatteryLevel = minBattery.toInt(),
                                hasAcceptedDisclaimer = true,
                                selectedCoin = config.selectedCoin
                            )
                        }
                        onNavigateBack()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp),
                    shape = MaterialTheme.shapes.medium,
                    enabled = !isMining && walletAddress.isNotBlank(),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("APPLY CHANGES", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                }
                
                Spacer(modifier = Modifier.height(48.dp))
            }
        }
    }

    // QR Scanner Dialog (Moved local for scope)
    if (showQrScanner) {
        AlertDialog(
            onDismissRequest = { showQrScanner = false },
            title = { Text("Scan Wallet QR") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Point your camera at a wallet QR code")
                    Spacer(modifier = Modifier.height(24.dp))
                    Box(
                        modifier = Modifier
                            .size(200.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    walletAddress = if (config.selectedCoin == com.xmrminer.app.data.Coin.MONERO) 
                        "44AFFq5kSiGBo3SBYvfbuLMc2sh... (Simulated XMR)" 
                    else 
                        "RMinerAddressSimulation... (Simulated RVN)"
                    showQrScanner = false
                }) {
                    Text("SIMULATE SCAN")
                }
            },
            dismissButton = {
                TextButton(onClick = { showQrScanner = false }) {
                    Text("CANCEL")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PoolPresetSelector(
    pools: List<com.xmrminer.app.data.Pool>,
    selectedPool: com.xmrminer.app.data.Pool,
    onPoolSelected: (com.xmrminer.app.data.Pool) -> Unit,
    enabled: Boolean
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        pools.forEach { pool ->
            val isSelected = selectedPool.id == pool.id
            FilterChip(
                selected = isSelected,
                onClick = { onPoolSelected(pool) },
                label = { Text(pool.name) },
                enabled = enabled,
                shape = MaterialTheme.shapes.small,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                    selectedLabelColor = MaterialTheme.colorScheme.primary
                )
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileSelector(
    profiles: List<com.xmrminer.app.data.MiningProfile>,
    selectedProfile: com.xmrminer.app.data.MiningProfile,
    onProfileSelected: (com.xmrminer.app.data.MiningProfile) -> Unit,
    enabled: Boolean
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        profiles.forEach { profile ->
            val isSelected = selectedProfile.id == profile.id
            FilterChip(
                selected = isSelected,
                onClick = { onProfileSelected(profile) },
                label = { Text("${profile.icon} ${profile.name}", fontWeight = FontWeight.Bold) },
                enabled = enabled,
                shape = MaterialTheme.shapes.medium,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = Color.White
                )
            )
        }
    }
}

@Composable
private fun SafetyToggle(
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            Text(text = description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
            ),
            border = BorderStroke(1.dp, Color.Gray.copy(alpha = 0.1f))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                content = content
            )
        }
    }
}

