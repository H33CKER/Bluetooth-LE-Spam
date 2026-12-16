package de.simon.dankelmann.bluetoothlespam.ui.preferences

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import de.simon.dankelmann.bluetoothlespam.R
import de.simon.dankelmann.bluetoothlespam.ui.theme.FloatingNavBarClearance
import de.simon.dankelmann.bluetoothlespam.ui.theme.ThemeModeOption
import de.simon.dankelmann.bluetoothlespam.ui.theme.ThemeModePicker
import io.github.neoruaa.glasmio.scaffold.GlasmioPinnedListPage
import io.github.neoruaa.glasmio.preference.GlasmioEditTextPreference
import io.github.neoruaa.glasmio.preference.GlasmioPreferenceEntry
import io.github.neoruaa.glasmio.preference.GlasmioPreferenceGroupTitle
import io.github.neoruaa.glasmio.preference.GlasmioSwitchPreference
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList

@Composable
fun PreferencesScreen(
    themeMode: ThemeModeOption,
    onThemeModeSelected: (ThemeModeOption) -> Unit,
    allowCustomSwiftPairNames: Boolean,
    onAllowCustomSwiftPairNamesChanged: (Boolean) -> Unit,
    useLegacyAdvertising: Boolean,
    onUseLegacyAdvertisingChanged: (Boolean) -> Unit,
    advertisingIntervalMs: String,
    onAdvertisingIntervalChanged: (String) -> Unit,
    onTxPowerClicked: () -> Unit,
    spamDetectionBackgroundEnabled: Boolean,
    onSpamDetectionBackgroundEnabledChanged: (Boolean) -> Unit,
    loggingEnabled: Boolean,
    onLoggingEnabledChanged: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit = {},
) {
    val listState = rememberLazyListState()
    GlasmioPinnedListPage(
        title = "Settings",
        listState = listState,
        showScrollBar = false,
        bottomPaddingValues = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = FloatingNavBarClearance + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlasmioPreferenceGroupTitle("Appearance")
                GlasmioGroupedList {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        ThemeModePicker(selected = themeMode, onSelected = onThemeModeSelected)
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlasmioPreferenceGroupTitle("Advertising Settings")
                GlasmioGroupedList {
                    GlasmioSwitchPreference(
                        title = { Text("Use Legacy Advertising") },
                        description = "Recommended for maximum device compatibility",
                        icon = { Icon(painterResource(R.drawable.ic_settings_bluetooth), contentDescription = null, modifier = Modifier.size(24.dp)) },
                        checked = useLegacyAdvertising,
                        onCheckedChange = onUseLegacyAdvertisingChanged,
                        showTopSeparator = false,
                    )
                    GlasmioEditTextPreference(
                        title = { Text("Advertisement Duration (ms)") },
                        icon = { Icon(painterResource(R.drawable.ic_settings_duration), contentDescription = null, modifier = Modifier.size(24.dp)) },
                        value = advertisingIntervalMs,
                        onValueChange = { input -> onAdvertisingIntervalChanged(input.filter(Char::isDigit)) },
                        singleLine = true,
                        showTopSeparator = true,
                    )
                    GlasmioPreferenceEntry(
                        title = { Text("Set TX Power") },
                        icon = { Icon(painterResource(R.drawable.ic_tx_power), contentDescription = null, modifier = Modifier.size(24.dp)) },
                        onClick = onTxPowerClicked,
                        showTopSeparator = true,
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlasmioPreferenceGroupTitle("Swift Pair")
                GlasmioGroupedList {
                    GlasmioSwitchPreference(
                        title = { Text("Allow Custom Swift Pair Names") },
                        description = "Shows an edit button on each Swift Pair entry to set the advertised device name",
                        checked = allowCustomSwiftPairNames,
                        onCheckedChange = onAllowCustomSwiftPairNamesChanged,
                        showTopSeparator = false,
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlasmioPreferenceGroupTitle("Spam Detector Settings")
                GlasmioGroupedList {
                    GlasmioSwitchPreference(
                        title = { Text("Detect Spam in Background") },
                        description = "Keep spam detection running once the app leaves the foreground — requires background location access",
                        icon = { Icon(painterResource(R.drawable.ic_location_searching), contentDescription = null, modifier = Modifier.size(24.dp)) },
                        checked = spamDetectionBackgroundEnabled,
                        onCheckedChange = onSpamDetectionBackgroundEnabledChanged,
                        showTopSeparator = false,
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlasmioPreferenceGroupTitle("Debug Settings")
                GlasmioGroupedList {
                    GlasmioSwitchPreference(
                        title = { Text("Enable Logging") },
                        description = "Write advertisement/scan activity to a log file",
                        icon = { Icon(painterResource(R.drawable.ic_settings_logging), contentDescription = null, modifier = Modifier.size(24.dp)) },
                        checked = loggingEnabled,
                        onCheckedChange = onLoggingEnabledChanged,
                        showTopSeparator = false,
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlasmioPreferenceGroupTitle("About")
                GlasmioGroupedList {
                    GlasmioPreferenceEntry(
                        title = { Text("Check for updates") },
                        description = "Look for a newer version on GitHub",
                        onClick = onCheckForUpdates,
                        showTopSeparator = false,
                    )
                }
            }
        }
    }
}
