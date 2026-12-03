package de.simon.dankelmann.bluetoothlespam.ui.theme

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.simon.dankelmann.bluetoothlespam.Navigation.SpecterDestinations
import de.simon.dankelmann.bluetoothlespam.R

// Approximate on-screen footprint of the bottom Glasmio navigation pill; screens with FABs or
// bottom actions need this clearance so content doesn't render underneath the floating nav.
val FloatingNavBarClearance = 100.dp

// Exact height of the floating top bar (status bar inset + 64dp bar row), which floats over
// content, so screens start right under it.
val SpecterTopAppBarClearance: Dp
    @Composable get() = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 64.dp

data class FloatingNavDestination(
    val route: String,
    val labelRes: Int,
)

val floatingNavDestinations = listOf(
    FloatingNavDestination(SpecterDestinations.START, R.string.bottom_nav_start),
    FloatingNavDestination(SpecterDestinations.ADVERTISEMENT_COLLECTION, R.string.bottom_nav_advertise),
    FloatingNavDestination(SpecterDestinations.SPAM_DETECTOR, R.string.bottom_nav_detect),
    FloatingNavDestination(SpecterDestinations.PHONE_STATS, R.string.bottom_nav_phone_stats),
    FloatingNavDestination(SpecterDestinations.PREFERENCES, R.string.menu_preferences),
)
