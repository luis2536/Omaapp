package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.PatientProfile
import com.example.ui.AppTab
import com.example.ui.CuidoOmaViewModel
import com.example.ui.components.ActiveAlarmOverlayBanner
import com.example.ui.screens.AjustesScreen
import com.example.ui.screens.EstadisticasScreen
import com.example.ui.screens.HoyScreen
import com.example.ui.screens.MedicoIaScreen
import com.example.ui.screens.VigilanciaScreen
import com.example.ui.theme.CuidoOmaTheme
import com.example.ui.theme.MedicalBlue
import com.example.ui.theme.MedicalBlueLight

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CuidoOmaTheme {
                CuidoOmaApp()
            }
        }
    }
}

@Composable
private fun CuidoOmaApp(viewModel: CuidoOmaViewModel = viewModel()) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by rememberSaveable { mutableStateOf(AppTab.HOY) }
    val snackbarHostState = remember { SnackbarHostState() }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    fun dialEmergency() {
        val intent = Intent(Intent.ACTION_DIAL).apply {
            data = Uri.parse("tel:${PatientProfile.EMERGENCY_PHONE}")
        }
        runCatching { context.startActivity(intent) }
    }

    val activeAlertsCount = uiState.activeAlerts.size

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar(containerColor = Color.White) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIcon(tab, selected, activeAlertsCount)
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MedicalBlue,
                                    selectedTextColor = MedicalBlue,
                                    indicatorColor = MedicalBlueLight
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = Color.White,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = { TabIcon(tab, selected, activeAlertsCount) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    ActiveAlarmOverlayBanner(
                        banner = uiState.activeBanner,
                        onDismiss = viewModel::dismissBanner,
                        onSnooze = viewModel::snoozeAlarm
                    )

                    Box(modifier = Modifier.weight(1f)) {
                        when (currentTab) {
                            AppTab.HOY -> HoyScreen(
                                uiState = uiState,
                                onCallEmergency = ::dialEmergency,
                                onSyncTap = viewModel::syncNow,
                                onRegisterDose = viewModel::registerDose,
                                onAttemptLockedDose = { slot ->
                                    viewModel.registerDose(
                                        medication = slot.medication,
                                        scheduledTime = slot.scheduledTime,
                                        caregiverName = uiState.preferences.activeCaregiver
                                    )
                                },
                                onSaveMedication = viewModel::saveMedication
                            )
                            AppTab.VIGILANCIA -> VigilanciaScreen(
                                uiState = uiState,
                                onManualSos = viewModel::triggerManualSos,
                                onVoiceTranscript = viewModel::processVoiceTranscript,
                                onAcknowledgeAlert = viewModel::acknowledgeAlert,
                                onSaveCamera = viewModel::saveCamera,
                                onDeleteCamera = viewModel::deleteCamera,
                                onToggleCameraStatus = viewModel::toggleCameraStatus,
                                onToggleCameraAudio = viewModel::toggleCameraAudio,
                                onCaptureCamera = { viewModel.recordCameraCapture(it) }
                            )
                            AppTab.ESTADISTICAS -> EstadisticasScreen(uiState = uiState)
                            AppTab.MEDICO_IA -> MedicoIaScreen(
                                uiState = uiState,
                                onSendMessage = viewModel::sendAiMessage,
                                onClearChat = viewModel::clearChat,
                                onGoToSettings = { currentTab = AppTab.AJUSTES }
                            )
                            AppTab.AJUSTES -> AjustesScreen(
                                uiState = uiState,
                                onSelectCaregiver = viewModel::setActiveCaregiver,
                                onSelectRole = viewModel::setDeviceRole,
                                onSaveServerUrl = viewModel::setServerUrl,
                                onSaveGeminiKey = viewModel::setGeminiApiKey,
                                onToggleAlarmSound = viewModel::setAlarmSoundEnabled,
                                onToggleVoiceAlerts = viewModel::setVoiceAlertsEnabled,
                                onSyncNow = viewModel::syncNow,
                                onSaveRecipe = viewModel::saveRecipe,
                                onDeleteRecipe = viewModel::deleteRecipe,
                                onSimulateAlarm = viewModel::simulateAlarmT0,
                                onSimulateDoubleDose = viewModel::simulateDoubleDoseBlock,
                                onSimulateVoiceAlert = viewModel::simulateVoiceAlert
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIcon(tab: AppTab, selected: Boolean, activeAlertsCount: Int) {
    val icon = when (tab) {
        AppTab.HOY -> if (selected) Icons.Filled.Today else Icons.Outlined.Today
        AppTab.VIGILANCIA -> if (selected) Icons.Filled.Videocam else Icons.Outlined.Videocam
        AppTab.ESTADISTICAS -> if (selected) Icons.Filled.BarChart else Icons.Outlined.BarChart
        AppTab.MEDICO_IA -> if (selected) Icons.Filled.MedicalServices else Icons.Outlined.MedicalServices
        AppTab.AJUSTES -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
    }
    if (tab == AppTab.VIGILANCIA && activeAlertsCount > 0) {
        BadgedBox(badge = { Badge { Text(activeAlertsCount.coerceAtMost(9).toString()) } }) {
            Icon(icon, contentDescription = tab.label)
        }
    } else {
        Icon(icon, contentDescription = tab.label)
    }
}
