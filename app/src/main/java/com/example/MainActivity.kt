package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.SaveMode
import com.example.service.FloatingOverlayService
import com.example.ui.CronoLogViewModel
import com.example.ui.components.ArchitecturalGridBackground
import com.example.ui.components.RecordingsSheet
import com.example.ui.components.SettingsSheet
import com.example.ui.components.StopwatchHeroCard
import com.example.ui.theme.CronoLogTheme
import com.example.ui.theme.LocalCronoColors
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.RecordRedBright
import com.example.ui.theme.TABULAR_NO_SLASH_ZERO
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: CronoLogViewModel by viewModels()
    private var pendingOverlayAfterPermission = false
    private var triggerMicFromOverlay = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        enableEdgeToEdge()

        setContent {
            val prefs by viewModel.prefs.collectAsStateWithLifecycle()
            val isDark = prefs.isDarkTheme

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
            }

            CronoLogTheme(darkTheme = isDark) {
                CronoLogMainScreen(
                    viewModel = viewModel,
                    requestMicSignal = triggerMicFromOverlay.value,
                    onConsumeMicSignal = { triggerMicFromOverlay.value = false },
                    onLaunchOverlayAndMinimize = {
                        viewModel.showOverlay(this@MainActivity)
                        moveTaskToBack(true)
                    },
                    onMarkWaitingForOverlayPerm = { pendingOverlayAfterPermission = true },
                    onOpenBatterySettings = { openBatteryOptimizationSettings() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(FloatingOverlayService.EXTRA_REQUEST_MIC, false) == true) {
            triggerMicFromOverlay.value = true
            intent.removeExtra(FloatingOverlayService.EXTRA_REQUEST_MIC)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
        if (pendingOverlayAfterPermission) {
            pendingOverlayAfterPermission = false
            if (Settings.canDrawOverlays(this)) {
                viewModel.showOverlay(this)
                moveTaskToBack(true)
            }
        }
    }

    private fun openBatteryOptimizationSettings() {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        if (intent.resolveActivity(packageManager) != null) {
            startActivity(intent)
        } else {
            val appDetails = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null)
            )
            startActivity(appDetails)
        }
    }
}

@Composable
private fun CronoLogMainScreen(
    viewModel: CronoLogViewModel,
    requestMicSignal: Boolean,
    onConsumeMicSignal: () -> Unit,
    onLaunchOverlayAndMinimize: () -> Unit,
    onMarkWaitingForOverlayPerm: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val recordings by viewModel.recordings.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()

    var showRecordingsSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showOverlayRationaleDialog by remember { mutableStateOf(false) }

    // Live permission status flags for Settings screen
    fun checkMicGranted(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun checkNotifGranted(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else true

    fun checkOverlayGranted(): Boolean = Settings.canDrawOverlays(context)

    val micDeniedMessage = stringResource(R.string.perm_mic_denied)

    val recordPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true || checkMicGranted()
        if (micGranted) {
            viewModel.toggleRecording(context)
        } else {
            scope.launch {
                snackbarHostState.showSnackbar(micDeniedMessage, duration = SnackbarDuration.Short)
            }
        }
    }

    val safFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }
            viewModel.setSaveFolderUri(uri.toString())
        }
    }

    fun requestRecordFlow() {
        if (timerState.isRecording) {
            viewModel.toggleRecording(context)
            return
        }
        val needed = buildList {
            if (!checkMicGranted()) add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !checkNotifGranted()) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (needed.isEmpty()) {
            viewModel.toggleRecording(context)
        } else {
            recordPermissionLauncher.launch(needed.toTypedArray())
        }
    }

    fun handleFloatAction() {
        if (timerState.isOverlayVisible) {
            viewModel.hideOverlay(context)
            return
        }
        if (checkOverlayGranted()) {
            onLaunchOverlayAndMinimize()
        } else {
            showOverlayRationaleDialog = true
        }
    }

    // Trigger mic permission request if user pressed Rec from floating overlay without permission
    LaunchedEffect(requestMicSignal) {
        if (requestMicSignal) {
            onConsumeMicSignal()
            requestRecordFlow()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
    }

    LaunchedEffect(playbackState.error) {
        playbackState.error?.let { err ->
            snackbarHostState.showSnackbar(err, duration = SnackbarDuration.Short)
        }
    }

    val colors = LocalCronoColors.current

    Scaffold(
        containerColor = colors.canvas,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // A. Minimal top bar: ONLY wordmark "CronoLog" in Outfit SemiBold
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 24.sp,
                        letterSpacing = (-0.4).sp
                    ),
                    color = colors.textPrimary
                )
            }

            // B. Central translucent architectural stage (protagonist)
            ArchitecturalGridBackground(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    StopwatchHeroCard(
                        state = timerState,
                        prefs = prefs,
                        onToggleTimer = { viewModel.toggleTimer() },
                        onToggleRecord = { requestRecordFlow() },
                        onToggleRecPause = { viewModel.toggleRecordingPause() },
                        onReset = { viewModel.reset() },
                        onAddLap = { viewModel.addLapMarker() },
                        onToggleCompact = { viewModel.toggleCompact() },
                        onFloatClick = { handleFloatAction() }
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    // C. Only two primary access buttons below the stopwatch
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BottomAccessButton(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Mic,
                                    contentDescription = null,
                                    tint = RecordRedBright,
                                    modifier = Modifier.size(19.dp)
                                )
                            },
                            label = if (recordings.isNotEmpty()) {
                                "${stringResource(R.string.action_recordings)} · ${recordings.size}"
                            } else {
                                stringResource(R.string.action_recordings)
                            },
                            onClick = { showRecordingsSheet = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_recordings_button")
                        )

                        BottomAccessButton(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            },
                            label = stringResource(R.string.action_settings),
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_settings_button")
                        )
                    }
                }
            }
        }
    }

    // Overlay permission rationale dialog (Play-compliant disclosure)
    if (showOverlayRationaleDialog) {
        AlertDialog(
            onDismissRequest = { showOverlayRationaleDialog = false },
            containerColor = colors.panelSurface,
            title = { Text(stringResource(R.string.perm_overlay_title)) },
            text = { Text(stringResource(R.string.perm_overlay_rationale)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showOverlayRationaleDialog = false
                        onMarkWaitingForOverlayPerm()
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    }
                ) {
                    Text(stringResource(R.string.action_open_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showOverlayRationaleDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showRecordingsSheet) {
        RecordingsSheet(
            recordings = recordings,
            playbackState = playbackState,
            onDismiss = { showRecordingsSheet = false },
            onTogglePlay = { viewModel.togglePlayRecording(it) },
            onSeek = { item, target -> viewModel.seekRecording(item, target) },
            onSeekAndPlay = { item, target -> viewModel.seekAndPlayRecording(item, target) },
            onRename = { id, newTitle -> viewModel.renameRecording(id, newTitle) },
            onDelete = { viewModel.deleteRecording(it) },
            onExport = { viewModel.exportRecording(it) },
            onShareSystem = { viewModel.shareSystem(context, it) },
            onShareWhatsApp = { viewModel.shareWhatsApp(context, it) },
            onShareTelegram = { viewModel.shareTelegram(context, it) },
            onShareEmail = { viewModel.shareEmail(context, it) },
            onCopySummary = { viewModel.copySummary(context, it) }
        )
    }

    if (showSettingsSheet) {
        SettingsSheet(
            prefs = prefs,
            isOverlayVisible = timerState.isOverlayVisible,
            hasMicPerm = checkMicGranted(),
            hasOverlayPerm = checkOverlayGranted(),
            hasNotifPerm = checkNotifGranted(),
            onDismiss = { showSettingsSheet = false },
            onOpacityChange = { viewModel.setOpacity(it) },
            onDigitFontChange = { viewModel.setDigitFont(it) },
            onDigitWeightChange = { viewModel.setDigitWeight(it) },
            onDigitColorChange = { viewModel.setDigitColor(it) },
            onSurfaceColorChange = { viewModel.setSurfaceColor(it) },
            onShowUnitsChange = { viewModel.setShowUnitLabels(it) },
            onResetStyle = { viewModel.resetStyleDefaults() },
            onBlurEnabledChange = { viewModel.setBlurEnabled(it) },
            onCompactChange = { viewModel.setCompact(it) },
            onSyncAudioChange = { viewModel.setSyncRecordWithTimer(it) },
            onThemeModeChange = { viewModel.setThemeMode(it) },
            onSaveModeChange = { viewModel.setSaveMode(it) },
            onPickSafFolder = { safFolderLauncher.launch(null) },
            onClearSafFolder = {
                viewModel.setSaveFolderUri(null)
                viewModel.setSaveMode(SaveMode.APP)
            },
            onToggleOverlay = {
                showSettingsSheet = false
                handleFloatAction()
            },
            onOpenBatterySettings = {
                showSettingsSheet = false
                onOpenBatterySettings()
            }
        )
    }
}

@Composable
private fun BottomAccessButton(
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCronoColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = colors.panelSurface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, colors.subtleBorder),
        modifier = modifier.height(52.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            icon()
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFeatureSettings = TABULAR_NO_SLASH_ZERO
                ),
                color = colors.textPrimary,
                maxLines = 1
            )
        }
    }
}
