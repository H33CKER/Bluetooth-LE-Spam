package de.simon.dankelmann.bluetoothlespam.ui.spamDetector

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import de.simon.dankelmann.bluetoothlespam.Enums.FlipperDeviceType
import de.simon.dankelmann.bluetoothlespam.Enums.SpamPackageType
import de.simon.dankelmann.bluetoothlespam.Models.FlipperDeviceScanResult
import de.simon.dankelmann.bluetoothlespam.Models.SpamPackageScanResult
import de.simon.dankelmann.bluetoothlespam.R
import de.simon.dankelmann.bluetoothlespam.ui.theme.AppEmptyState
import de.simon.dankelmann.bluetoothlespam.ui.theme.AppGlassCard
import de.simon.dankelmann.bluetoothlespam.ui.theme.FloatingNavBarClearance
import de.simon.dankelmann.bluetoothlespam.ui.theme.SpecterTopAppBarClearance
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDateTime

@Composable
fun SpamDetectorScreen(
    isDetecting: Boolean,
    flipperDevices: List<FlipperDeviceScanResult>,
    spamPackages: List<SpamPackageScanResult>,
    onToggleClicked: () -> Unit,
) {
    var nowEpochSecond by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
    LaunchedEffect(isDetecting, flipperDevices.isNotEmpty(), spamPackages.isNotEmpty()) {
        if (isDetecting || flipperDevices.isNotEmpty() || spamPackages.isNotEmpty()) {
            while (true) {
                nowEpochSecond = System.currentTimeMillis() / 1000
                delay(1_000)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp,
            bottom = FloatingNavBarClearance + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Detect",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            )
        }
        item {
            HeaderCard(isDetecting = isDetecting, onToggleClicked = onToggleClicked)
        }

        item { SectionHeader("Detected Devices", flipperDevices.size) }
        if (flipperDevices.isEmpty()) {
            item {
                AppGlassCard(contentPadding = PaddingValues(16.dp)) {
                    AppEmptyState(
                        title = if (isDetecting) "No devices found yet" else "Scanning paused",
                        message = if (isDetecting) "Nearby spam devices will appear here." else "Start scanning to detect devices.",
                    )
                }
            }
        } else {
            items(flipperDevices, key = { it.address }) { device -> FlipperDeviceRow(device) }
        }

        item { SectionHeader("Spam Packages", spamPackages.size) }
        if (spamPackages.isEmpty()) {
            item {
                AppGlassCard(contentPadding = PaddingValues(16.dp)) {
                    AppEmptyState(
                        title = if (isDetecting) "No spam packages yet" else "No packages detected",
                        message = if (isDetecting) "Detected advertisement packages will appear here." else "Start scanning to monitor BLE spam.",
                    )
                }
            }
        } else {
            items(spamPackages, key = { it.address }) { spamPackage -> SpamPackageRow(spamPackage) }
        }
    }
}

@Composable
private fun HeaderCard(isDetecting: Boolean, onToggleClicked: () -> Unit) {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.detect))
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = LottieConstants.IterateForever,
        isPlaying = isDetecting,
    )

    AppGlassCard(contentPadding = PaddingValues(20.dp)) {
        LottieAnimation(
            composition = composition,
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(text = "Spam Detector", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "Detect Flippers and other BLE spamming devices nearby.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            GlasmioIconButton(onClick = onToggleClicked) {
                Icon(
                    imageVector = if (isDetecting) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isDetecting) "Stop scanning" else "Start scanning",
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun FlipperDeviceRow(device: FlipperDeviceScanResult) {
    val deviceTypeLabel = when (device.flipperDeviceType) {
        FlipperDeviceType.FLIPPER_ZERO_WHITE -> "Flipper Zero White"
        FlipperDeviceType.FLIPPER_ZERO_BLACK -> "Flipper Zero Black"
        FlipperDeviceType.FLIPPER_ZERO_TRANSPARENT -> "Flipper Zero Transparent"
        FlipperDeviceType.UNKNOWN -> "Unknown Flipper Zero"
    }
    val isStale = Duration.between(device.lastSeen, LocalDateTime.now()).seconds >= 3

    AppGlassCard(contentPadding = PaddingValues(16.dp)) {
        Text(text = device.deviceName.ifEmpty { deviceTypeLabel }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(text = device.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = if (isStale) "Signal lost · last ${device.rssi} dBm · $deviceTypeLabel" else "${device.rssi} dBm · $deviceTypeLabel",
            style = MaterialTheme.typography.bodySmall,
            color = if (isStale) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SpamPackageRow(spamPackage: SpamPackageScanResult) {
    val label = when (spamPackage.spamPackageType) {
        SpamPackageType.UNKNOWN -> "Unknown Spam"
        SpamPackageType.FAST_PAIRING -> "Fast Pairing"
        SpamPackageType.CONTINUITY_NEW_AIRTAG -> "Continuity Airtag"
        SpamPackageType.CONTINUITY_NEW_DEVICE -> "Continuity New Device"
        SpamPackageType.CONTINUITY_NOT_YOUR_DEVICE -> "Continuity Not Your Device"
        SpamPackageType.CONTINUITY_ACTION_MODAL -> "Continuity Action Modal"
        SpamPackageType.CONTINUITY_IOS_17_CRASH -> "Continuity iOS 17 Crash"
        SpamPackageType.SWIFT_PAIRING -> "Swift Pairing"
        SpamPackageType.EASY_SETUP_WATCH -> "Easy Setup Watch"
        SpamPackageType.EASY_SETUP_BUDS -> "Easy Setup Buds"
        SpamPackageType.LOVESPOUSE_PLAY -> "Lovespouse Play"
        SpamPackageType.LOVESPOUSE_STOP -> "Lovespouse Stop"
    }
    val isStale = Duration.between(spamPackage.lastSeen, LocalDateTime.now()).seconds >= 3

    AppGlassCard(contentPadding = PaddingValues(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(40.dp)) {
                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = androidx.compose.ui.res.painterResource(spamPackage.spamPackageType.iconRes()),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(modifier = Modifier.padding(start = 12.dp)) {
                Text(text = label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(text = spamPackage.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = if (isStale) "Signal lost · last ${spamPackage.rssi} dBm" else "${spamPackage.rssi} dBm",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isStale) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun SpamPackageType.iconRes(): Int = when (this) {
    SpamPackageType.UNKNOWN -> R.drawable.bluetooth
    SpamPackageType.FAST_PAIRING -> R.drawable.ic_android
    SpamPackageType.CONTINUITY_NEW_AIRTAG -> R.drawable.apple
    SpamPackageType.CONTINUITY_NEW_DEVICE -> R.drawable.apple
    SpamPackageType.CONTINUITY_NOT_YOUR_DEVICE -> R.drawable.apple
    SpamPackageType.CONTINUITY_ACTION_MODAL -> R.drawable.apple
    SpamPackageType.CONTINUITY_IOS_17_CRASH -> R.drawable.apple
    SpamPackageType.SWIFT_PAIRING -> R.drawable.microsoft
    SpamPackageType.EASY_SETUP_WATCH -> R.drawable.samsung
    SpamPackageType.EASY_SETUP_BUDS -> R.drawable.samsung
    SpamPackageType.LOVESPOUSE_PLAY -> R.drawable.heart
    SpamPackageType.LOVESPOUSE_STOP -> R.drawable.heart
}
