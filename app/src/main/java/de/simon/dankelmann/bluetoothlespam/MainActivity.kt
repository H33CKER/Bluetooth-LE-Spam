package de.simon.dankelmann.bluetoothlespam

import android.content.Intent
import android.content.SharedPreferences.OnSharedPreferenceChangeListener
import android.os.Bundle
import android.util.Log
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.preference.PreferenceManager
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.DynamicColorsOptions
import de.simon.dankelmann.bluetoothlespam.AppContext.AppContext
import de.simon.dankelmann.bluetoothlespam.Datastore.SettingsKeys
import de.simon.dankelmann.bluetoothlespam.Datastore.SettingsRepository
import de.simon.dankelmann.bluetoothlespam.Helpers.LogFileManager
import de.simon.dankelmann.bluetoothlespam.Helpers.QueueHandlerHelpers
import de.simon.dankelmann.bluetoothlespam.Helpers.ThemeManager
import de.simon.dankelmann.bluetoothlespam.Helpers.UpdateHelper
import de.simon.dankelmann.bluetoothlespam.Helpers.UpdateInfo
import de.simon.dankelmann.bluetoothlespam.Navigation.SpecterDestinations
import de.simon.dankelmann.bluetoothlespam.Services.BluetoothLeScanForegroundService
import de.simon.dankelmann.bluetoothlespam.ui.advertisement.AdvertisementRoute
import de.simon.dankelmann.bluetoothlespam.ui.advertisementcollection.AdvertisementCollectionRoute
import de.simon.dankelmann.bluetoothlespam.ui.deviceselector.GroupEditorRoute
import de.simon.dankelmann.bluetoothlespam.ui.preferences.PreferencesRoute
import de.simon.dankelmann.bluetoothlespam.ui.quickstart.ManageQuickStartRoute
import de.simon.dankelmann.bluetoothlespam.ui.spamDetector.SpamDetectorRoute
import de.simon.dankelmann.bluetoothlespam.ui.start.StartRoute
import de.simon.dankelmann.bluetoothlespam.ui.theme.SpecterTheme
import de.simon.dankelmann.bluetoothlespam.ui.theme.TxPowerSlider
import de.simon.dankelmann.bluetoothlespam.ui.theme.floatingNavDestinations
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonLayout
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBar
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import io.github.neoruaa.glasmio.ui.GlasmioTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.widget.Toast



class MainActivity : AppCompatActivity() {

    private val _logTag = "MainActivity"
    private lateinit var sharedPreferenceChangedListener: OnSharedPreferenceChangeListener
    private var seedColorArgb by mutableIntStateOf(ThemeManager.THEME_SEED_COLOR_DEVICE)
    private var pendingDeepLinkDestination by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Must run before super.onCreate() — DynamicColors applies its theme overlay at
        // Activity-creation time. Sourced from the theme-picker's custom seed color when one is
        // set, falling back to the real device wallpaper (the default) otherwise. This is what
        // makes the classic-View screens (cards, icons) follow the picked color, not just the
        // Compose FloatingNavBar.
        val seedColorPref = ThemeManager.getInstance().getSeedColor(this)
        val dynamicColorsOptionsBuilder = DynamicColorsOptions.Builder()
        if (seedColorPref != ThemeManager.THEME_SEED_COLOR_DEVICE) {
            dynamicColorsOptionsBuilder.setContentBasedSource(seedColorPref)
        }
        DynamicColors.applyToActivityIfAvailable(this, dynamicColorsOptionsBuilder.build())

        // Forces classic-View surfaces to pure black to match SpecterTheme's Compose-side amoled
        // override — DynamicColorsOptions has no native "force pure black" mode, so this layers
        // on top of it as a plain theme overlay.
        if (ThemeManager.getInstance().isOledActive(this)) {
            theme.applyStyle(R.style.ThemeOverlay_Specter_Amoled, true)
        }

        super.onCreate(savedInstanceState)

        // needs to be before setContent
        enableEdgeToEdge()

        // Initialize AppContext, Activity, Advertisement Service and QueHandler
        AppContext.setContext(applicationContext)

        seedColorArgb = ThemeManager.getInstance().getSeedColor(this)
        pendingDeepLinkDestination = intent?.getStringExtra(EXTRA_DESTINATION)

        // Defer non-critical startup work to avoid blocking the first frame.
        lifecycleScope.launch(Dispatchers.IO) {
            LogFileManager.getInstance(applicationContext).initializeLogFile(this@MainActivity)

            sharedPreferenceChangedListener =
                OnSharedPreferenceChangeListener { sharedPreferences, key ->
                    run {
                        val app = (applicationContext as BleSpamApplication)
                        var legacyAdvertisingKey =
                            resources.getString(R.string.preference_key_use_legacy_advertising)
                        if (key == legacyAdvertisingKey) {
                            app.setupAdvertisementService()
                        }

                        var intervalKey =
                            resources.getString(R.string.preference_key_interval_advertising_queue_handler)
                        if (key == intervalKey) {
                            val newInterval = QueueHandlerHelpers.getInterval(this@MainActivity)
                            Log.d(_logTag, "Setting new Interval: $newInterval")
                            app.queueHandler.setInterval(newInterval)
                        }
                    }
                }

            PreferenceManager.getDefaultSharedPreferences(this@MainActivity)
                .registerOnSharedPreferenceChangeListener(sharedPreferenceChangedListener)
        }

        // Seed color lives in DataStore, not SharedPreferences — recreate() re-runs
        // onCreate top to bottom, which re-reads the seed color for both the classic-View
        // DynamicColorsOptions (cards/icons — those only apply their theme overlay at
        // Activity-creation time) and Compose's seedColorArgb (FloatingNavBar). `drop(1)` skips
        // the value already reflected in this Activity instance at launch.
        lifecycleScope.launch {
            SettingsRepository.getInstance(this@MainActivity).preferencesFlow
                .map { it[SettingsKeys.THEME_SEED_COLOR] ?: ThemeManager.THEME_SEED_COLOR_DEVICE }
                .distinctUntilChanged()
                .drop(1)
                .collect { recreate() }
        }

        // oledActive below is a plain val, read once here, not reactive -- normally that's fine
        // because AppCompatDelegate.setDefaultNightMode() auto-recreates the Activity whenever
        // the night-mode VALUE actually changes. But Dark and OLED both map to the same
        // MODE_NIGHT_YES (applyThemeMode()), so switching directly between them changes no night
        // mode value and nothing recreates -- oledActive silently goes stale until some other
        // mode switch (e.g. to Light, a real night-mode change) happens to recreate anyway. This
        // listener recreates on any THEME_MODE change so Dark<->OLED works on its own.
        lifecycleScope.launch {
            SettingsRepository.getInstance(this@MainActivity).preferencesFlow
                .map { it[SettingsKeys.THEME_MODE] ?: ThemeManager.THEME_MODE_DEFAULT }
                .distinctUntilChanged()
                .drop(1)
                .collect { recreate() }
        }

        val oledActive = ThemeManager.getInstance().isOledActive(this)

        setContent {
            val settingsRepository = remember { SettingsRepository.getInstance(this) }
            val settings by settingsRepository.preferencesFlow.collectAsState()
            val dynamicColorEnabled = settings[SettingsKeys.DYNAMIC_COLOR_ENABLED] ?: true
            val blurEnabled = settings[SettingsKeys.BLUR_ENABLED] ?: true

            SpecterTheme(seedColorArgb = seedColorArgb, amoled = oledActive, dynamicColor = dynamicColorEnabled) {
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route
                // The 4 top-level tabs are pages of one HorizontalPager hosted at START (free
                // finger-tracking swipes); everything else is a detail screen pushed on top.
                val isTopLevel = currentRoute == null || currentRoute == SpecterDestinations.START
                val pagerState = rememberPagerState(pageCount = { floatingNavDestinations.size })
                val coroutineScope = rememberCoroutineScope()
                var showTxPowerDialog by remember { mutableStateOf(false) }
                var showUpdateDialog by remember { mutableStateOf(false) }
                var updateInfoState by remember { mutableStateOf<UpdateInfo?>(null) }
                var showNoUpdateDialog by remember { mutableStateOf(false) }
                var isDownloadingUpdate by remember { mutableStateOf(false) }

                LaunchedEffect(pendingDeepLinkDestination) {
                    pendingDeepLinkDestination?.let { destination ->
                        val tabIndex = floatingNavDestinations.indexOfFirst { it.route == destination }
                        if (tabIndex != -1) {
                            navController.popBackStack(SpecterDestinations.START, inclusive = false)
                            pagerState.scrollToPage(tabIndex)
                        } else {
                            navController.navigate(destination)
                        }
                        pendingDeepLinkDestination = null
                    }
                }

                // Check for updates on startup
                LaunchedEffect(Unit) {
                    kotlinx.coroutines.delay(1500) // small delay so UI loads first
                    coroutineScope.launch(Dispatchers.IO) {
                        val info = UpdateHelper.fetchLatestRelease()
                        if (info != null) {
                            val current = UpdateHelper.getCurrentVersionName(this@MainActivity)
                            if (UpdateHelper.isNewerVersion(info.latestVersion, current)) {
                                withContext(Dispatchers.Main) {
                                    updateInfoState = info
                                    showUpdateDialog = true
                                }
                            }
                        }
                    }
                }

                // Plain Box, not Scaffold: Scaffold reserves background-painted strips for
                // topBar/bottomBar and pads content away from them. Both bars FLOAT/blur on top
                // of content instead, so content extends the full screen behind both and each
                // screen adds its own top/bottom clearance padding (SpecterTopAppBarClearance,
                // FloatingNavBarClearance) so nothing actually renders underneath either one.
                GlasmioBackdropHost(
                    modifier = Modifier.fillMaxSize(),
                    sampledColor = MaterialTheme.colorScheme.background,
                ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = SpecterDestinations.START,
                            enterTransition = { slideInHorizontally(initialOffsetX = { it }) },
                            exitTransition = { slideOutHorizontally(targetOffsetX = { -it }) },
                            popEnterTransition = { slideInHorizontally(initialOffsetX = { -it }) },
                            popExitTransition = { slideOutHorizontally(targetOffsetX = { it }) },
                        ) {
                            composable(SpecterDestinations.START) {
                                // All pages stay composed so each tab keeps its state/scroll
                                // position when swiped away and back.
                                HorizontalPager(
                                    state = pagerState,
                                    modifier = Modifier.fillMaxSize(),
                                    beyondViewportPageCount = floatingNavDestinations.lastIndex,
                                ) { page ->
                                    when (floatingNavDestinations[page].route) {
                                        SpecterDestinations.START -> StartRoute(
                                            onNavigateToAdvertisement = { navController.navigate(SpecterDestinations.ADVERTISEMENT) },
                                            onNavigateToManageQuickStart = { navController.navigate(SpecterDestinations.MANAGE_QUICK_START) },
                                        )
                                        SpecterDestinations.ADVERTISEMENT_COLLECTION -> AdvertisementCollectionRoute(
                                            onNavigateToAdvertisement = { navController.navigate(SpecterDestinations.ADVERTISEMENT) },
                                            onCreateCustomGroup = { navController.navigate(SpecterDestinations.GROUP_EDITOR) },
                                        )
                                        SpecterDestinations.SPAM_DETECTOR -> SpamDetectorRoute()
                                        SpecterDestinations.PHONE_STATS -> de.simon.dankelmann.bluetoothlespam.ui.phoneStats.PhoneStatsRoute()
                                        SpecterDestinations.PREFERENCES -> PreferencesRoute(
                                            onTxPowerClicked = { showTxPowerDialog = true },
                                            onCheckForUpdates = {
                                                coroutineScope.launch(Dispatchers.IO) {
                                                    val info = UpdateHelper.fetchLatestRelease()
                                                    withContext(Dispatchers.Main) {
                                                        if (info == null) {
                                                            showNoUpdateDialog = true
                                                        } else {
                                                            val current = UpdateHelper.getCurrentVersionName(this@MainActivity)
                                                            if (UpdateHelper.isNewerVersion(info.latestVersion, current)) {
                                                                updateInfoState = info
                                                                showUpdateDialog = true
                                                            } else {
                                                                showNoUpdateDialog = true
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                            composable(SpecterDestinations.ADVERTISEMENT) { AdvertisementRoute() }
                            composable(SpecterDestinations.GROUP_EDITOR) {
                                GroupEditorRoute(onSaved = { navController.popBackStack() })
                            }
                            composable(SpecterDestinations.MANAGE_QUICK_START) {
                                ManageQuickStartRoute()
                            }
                        }
                    }

                    if (!isTopLevel) {
                        GlasmioTopBar(
                            title = detailRouteTitles[currentRoute] ?: "",
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .statusBarsPadding(),
                            navigation = {
                                GlasmioIconButton(onClick = { navController.navigateUp() }) {
                                    SfIcon(SfSymbol.ChevronBack, contentDescription = "Back", mirrored = true)
                                }
                            },
                        )
                    }

                    if (isTopLevel) {
                        val navSymbols = remember {
                            floatingNavDestinations.map { dest ->
                                when (dest.route) {
                                    SpecterDestinations.START -> SfSymbol.House
                                    SpecterDestinations.ADVERTISEMENT_COLLECTION -> SfSymbol.RadioWaves
                                    SpecterDestinations.SPAM_DETECTOR -> SfSymbol.Search
                                    SpecterDestinations.PHONE_STATS -> SfSymbol.Safari
                                    SpecterDestinations.PREFERENCES -> SfSymbol.Gearshape
                                    else -> SfSymbol.House
                                }
                            }
                        }
                        var navIconsReady by remember { mutableStateOf(false) }
                        LaunchedEffect(Unit) {
                            kotlinx.coroutines.delay(150)
                            navIconsReady = true
                        }
                        // Warm SF symbol glyphs offscreen so the visible nav bar doesn't flash fallback icons.
                        Box(modifier = Modifier.size(0.dp)) {
                            navSymbols.forEach { symbol ->
                                SfIcon(symbol, contentDescription = null)
                            }
                        }
                        val navItems = remember(navSymbols) {
                            floatingNavDestinations.mapIndexed { index, dest ->
                                GlasmioTabItem(
                                    key = dest.route,
                                    label = getString(dest.labelRes),
                                    symbol = navSymbols[index],
                                    contentDescription = getString(dest.labelRes),
                                )
                            }
                        }
                        val selectedRoute = floatingNavDestinations[pagerState.currentPage].route
                        val compactProgress = remember { mutableFloatStateOf(0f) }
                        GlasmioNavigationBar(
                            items = navItems,
                            selectedKey = selectedRoute,
                            onSelected = { route ->
                                val index = floatingNavDestinations.indexOfFirst { it.route == route }
                                if (index >= 0) coroutineScope.launch { pagerState.animateScrollToPage(index) }
                            },
                            onExpand = {},
                            compactProgress = compactProgress,
                            compactSize = 56.dp,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 20.dp)
                                .padding(bottom = 8.dp)
                                .navigationBarsPadding()
                                .graphicsLayer { alpha = if (navIconsReady) 1f else 0f },
                            backdrop = LocalGlassBackdrop.current,
                        )
                    }

                    if (showTxPowerDialog) {
                        val app = applicationContext as BleSpamApplication
                        val currentTxPowerLevel = remember(showTxPowerDialog) { app.advertisementService.getTxPowerLevel() }
                        var selectedTxPower by remember(showTxPowerDialog) { mutableStateOf(currentTxPowerLevel) }
                        GlasmioAlertDialog(
                            onDismissRequest = { showTxPowerDialog = false },
                            title = getString(R.string.power_dialog_title),
                            visible = showTxPowerDialog,
                            buttonLayout = GlasmioAlertButtonLayout.SideBySide,
                            buttons = listOf(
                                GlasmioAlertButtonSpec(
                                    label = getString(android.R.string.cancel),
                                    role = GlasmioAlertButtonRole.Cancel,
                                    onClick = { showTxPowerDialog = false },
                                ),
                                GlasmioAlertButtonSpec(
                                    label = getString(android.R.string.ok),
                                    onClick = {
                                        app.advertisementService.setTxPowerLevel(selectedTxPower)
                                        showTxPowerDialog = false
                                    },
                                ),
                            ),
                        ) {
                            TxPowerSlider(
                                initialLevel = currentTxPowerLevel,
                                onLevelChanged = { selectedTxPower = it },
                            )
                        }
                    }

                    // Update available dialog
                    val updateInfoForDialog = updateInfoState
                    if (showUpdateDialog && updateInfoForDialog != null) {
                        val info = updateInfoForDialog
                        val currentVer = UpdateHelper.getCurrentVersionName(this@MainActivity)
                        GlasmioAlertDialog(
                            onDismissRequest = { if (!isDownloadingUpdate) showUpdateDialog = false },
                            title = "Update available",
                            message = "A new version (${info.latestVersion}) is available. You are on $currentVer.\n\n${info.releaseName ?: ""}",
                            visible = showUpdateDialog,
                            buttonLayout = GlasmioAlertButtonLayout.SideBySide,
                            buttons = listOf(
                                GlasmioAlertButtonSpec(
                                    label = if (isDownloadingUpdate) "Downloading..." else "Dismiss",
                                    role = GlasmioAlertButtonRole.Cancel,
                                    onClick = { if (!isDownloadingUpdate) showUpdateDialog = false },
                                ),
                                GlasmioAlertButtonSpec(
                                    label = if (isDownloadingUpdate) "Please wait" else "Update",
                                    onClick = {
                                        if (!isDownloadingUpdate) {
                                            isDownloadingUpdate = true
                                            coroutineScope.launch(Dispatchers.IO) {
                                                val apkFile = UpdateHelper.downloadApk(this@MainActivity, info.apkDownloadUrl)
                                                withContext(Dispatchers.Main) {
                                                    isDownloadingUpdate = false
                                                    if (apkFile != null) {
                                                        showUpdateDialog = false
                                                        UpdateHelper.installApk(this@MainActivity, apkFile)
                                                    } else {
                                                        Toast.makeText(this@MainActivity, "Download failed. Try again later.", Toast.LENGTH_LONG).show()
                                                    }
                                                }
                                            }
                                        }
                                    },
                                ),
                            ),
                        )
                    }

                    // No update dialog
                    if (showNoUpdateDialog) {
                        GlasmioAlertDialog(
                            onDismissRequest = { showNoUpdateDialog = false },
                            title = "No updates",
                            message = "You are using the latest version (${UpdateHelper.getCurrentVersionName(this@MainActivity)}).",
                            visible = showNoUpdateDialog,
                            buttons = listOf(
                                GlasmioAlertButtonSpec(
                                    label = "OK",
                                    onClick = { showNoUpdateDialog = false },
                                ),
                            ),
                        )
                    }
                }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeepLinkDestination = intent.getStringExtra(EXTRA_DESTINATION)
    }

    // Single-Activity app, so onStop() is a reliable "app left the foreground" signal. The
    // "Detect Spam in Background" preference (default off) gates whether scanning is allowed to
    // keep running past this point -- off means stop it here, matching the setting's summary
    // text ("Keep spam detection running once the app leaves the foreground").
    override fun onStop() {
        super.onStop()
        val scanService = (applicationContext as BleSpamApplication).scanService
        if (scanService.isScanning()) {
            val backgroundDetectionEnabled =
                SettingsRepository.getInstance(this).current[SettingsKeys.SPAM_DETECTION_BACKGROUND_ENABLED] ?: false
            if (!backgroundDetectionEnabled) {
                BluetoothLeScanForegroundService.stopService(this)
            }
        }
    }



    companion object {
        /** Set on the launch [Intent] by the foreground-service notifications to deep-link into
         * a specific [SpecterDestinations] route once the app (re)opens — see
         * `AdvertisementForegroundService`/`BluetoothLeScanForegroundService`. */
        const val EXTRA_DESTINATION = "destination"
    }
}

private val detailRouteTitles = mapOf(
    SpecterDestinations.ADVERTISEMENT to "Advertisement",
    SpecterDestinations.GROUP_EDITOR to "Create custom group",
    SpecterDestinations.MANAGE_QUICK_START to "Manage Quick Start",
)


