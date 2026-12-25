package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.CameraFeedEntity
import com.example.data.model.CareAlertEntity
import com.example.data.model.DeviceRole
import com.example.data.repository.CuidoOmaRepository
import com.example.ui.CuidoOmaUiState
import com.example.ui.components.StatusPill
import com.example.ui.theme.ConfirmGreen
import com.example.ui.theme.ConfirmGreenDark
import com.example.ui.theme.ConfirmGreenLight
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.CriticalRedDark
import com.example.ui.theme.CriticalRedLight
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MedicalBlue
import com.example.ui.theme.MedicalBlueLight
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberDark
import com.example.ui.theme.WarningAmberLight
import java.util.UUID

@Composable
fun VigilanciaScreen(
    uiState: CuidoOmaUiState,
    onManualSos: () -> Unit,
    onVoiceTranscript: (String) -> Unit,
    onAcknowledgeAlert: (String) -> Unit,
    onSaveCamera: (CameraFeedEntity) -> Unit,
    onDeleteCamera: (String) -> Unit,
    onToggleCameraStatus: (CameraFeedEntity) -> Unit,
    onToggleCameraAudio: (CameraFeedEntity) -> Unit,
    onCaptureCamera: (CameraFeedEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var patientMode by remember(uiState.preferences.deviceRole) {
        mutableStateOf(uiState.preferences.deviceRole == DeviceRole.PATIENT)
    }
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var isListening by remember { mutableStateOf(false) }
    var lastTranscript by remember { mutableStateOf("") }
    var showAddCameraDialog by remember { mutableStateOf(false) }
    var fullscreenCamera by remember { mutableStateOf<CameraFeedEntity?>(null) }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPerm = granted }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasAudioPerm = granted }

    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(Unit) {
        onDispose { speechRecognizer?.destroy() }
    }

    fun startVoiceListening() {
        if (!hasAudioPerm) {
            audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if (speechRecognizer == null) {
            lastTranscript = "Reconocimiento de voz no disponible en este emulador; usa las frases rápidas abajo."
            return
        }
        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { isListening = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false }
            override fun onError(error: Int) {
                isListening = false
                lastTranscript = "No se detectó audio claro. Intenta nuevamente."
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!spoken.isNullOrBlank()) {
                    lastTranscript = spoken
                    onVoiceTranscript(spoken)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) lastTranscript = partial
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-VE")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        runCatching { speechRecognizer.startListening(intent) }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Vigilancia Oma", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                FilterChip(
                    selected = !patientMode,
                    onClick = { patientMode = false },
                    label = { Text("Cuidador") },
                    modifier = Modifier.testTag("mode_caregiver_chip")
                )
                FilterChip(
                    selected = patientMode,
                    onClick = { patientMode = true },
                    label = { Text("Modo Oma") },
                    modifier = Modifier.testTag("mode_patient_chip")
                )
            }
        }

        if (patientMode) {
            item {
                PatientEmergencyPanel(
                    hasCameraPerm = hasCameraPerm,
                    isListening = isListening,
                    lastTranscript = lastTranscript,
                    onRequestCamera = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
                    onManualSos = onManualSos,
                    onToggleListen = {
                        if (isListening) {
                            speechRecognizer?.stopListening()
                            isListening = false
                        } else {
                            startVoiceListening()
                        }
                    },
                    onQuickPhrase = { phrase ->
                        lastTranscript = phrase
                        onVoiceTranscript(phrase)
                    }
                )
            }
        } else {
            // Caregiver Multi-Camera View
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Cámaras en vivo (${uiState.cameras.size})",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { showAddCameraDialog = true },
                        modifier = Modifier.testTag("add_camera_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("IP/Tailscale")
                    }
                }
            }

            items(items = uiState.cameras, key = { it.id }) { cam ->
                CameraFeedCard(
                    camera = cam,
                    hasCameraPerm = hasCameraPerm,
                    onRequestCamera = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
                    onFullscreen = { fullscreenCamera = cam },
                    onToggleAudio = { onToggleCameraAudio(cam) },
                    onToggleStatus = { onToggleCameraStatus(cam) },
                    onCapture = { onCaptureCamera(cam) },
                    onDelete = { onDeleteCamera(cam.id) }
                )
            }

            // Alerts inbox
            item {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = CriticalRed, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Alertas y eventos (${uiState.allAlerts.size})",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            }

            if (uiState.allAlerts.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = ConfirmGreen, modifier = Modifier.size(36.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("Sin alertas activas", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Oma está tranquila. Las alertas de voz o botón SOS aparecerán aquí al instante.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(items = uiState.allAlerts.take(15), key = { it.eventId }) { alert ->
                    AlertCard(
                        alert = alert,
                        activeCaregiver = uiState.preferences.activeCaregiver,
                        onAcknowledge = { onAcknowledgeAlert(alert.eventId) }
                    )
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showAddCameraDialog) {
        AddCameraDialog(
            onDismiss = { showAddCameraDialog = false },
            onSave = { cam ->
                onSaveCamera(cam)
                showAddCameraDialog = false
            }
        )
    }

    fullscreenCamera?.let { cam ->
        AlertDialog(
            onDismissRequest = { fullscreenCamera = null },
            title = { Text(cam.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CameraPreviewSurface(
                        camera = cam,
                        hasCameraPerm = hasCameraPerm,
                        onRequestCamera = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f)
                    )
                    Text(
                        text = "URL: ${cam.streamUrl}\nTipo: ${cam.streamType}",
                        fontFamily = JetBrainsMono,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(onClick = { fullscreenCamera = null }) { Text("Cerrar") }
            }
        )
    }
}

@Composable
private fun PatientEmergencyPanel(
    hasCameraPerm: Boolean,
    isListening: Boolean,
    lastTranscript: String,
    onRequestCamera: () -> Unit,
    onManualSos: () -> Unit,
    onToggleListen: () -> Unit,
    onQuickPhrase: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = CriticalRed,
            shadowElevation = 6.dp,
            onClick = onManualSos
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp, horizontal = 20.dp)
                    .testTag("patient_sos_button"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Filled.Sos,
                    contentDescription = "Botón gigante de emergencia",
                    tint = Color.White,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "NECESITO AYUDA",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Toca aquí para avisar a toda la familia ahora mismo",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.92f),
                    textAlign = TextAlign.Center
                )
            }
        }

        // Voice listener card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            border = BorderStroke(1.dp, if (isListening) MedicalBlue else MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Escucha de voz inteligente", style = MaterialTheme.typography.titleMedium)
                Button(
                    onClick = onToggleListen,
                    colors = ButtonDefaults.buttonColors(containerColor = if (isListening) CriticalRed else MedicalBlue),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(72.dp)
                        .testTag("voice_listen_button")
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Filled.MicOff else Icons.Filled.Mic,
                        contentDescription = if (isListening) "Detener micrófono" else "Hablar",
                        modifier = Modifier.size(32.dp)
                    )
                }
                Text(
                    text = if (isListening) "Escuchando a Oma..." else "Toca el micrófono para transcribir y alertar",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (lastTranscript.isNotBlank()) {
                    Surface(
                        color = MedicalBlueLight,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Transcripción: \"$lastTranscript\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MedicalBlue,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                Text("Botones rápidos de solicitud:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = { onQuickPhrase("Tengo sed, necesito agua") }, modifier = Modifier.weight(1f)) {
                        Text("Agua", maxLines = 1)
                    }
                    OutlinedButton(onClick = { onQuickPhrase("Necesito ir al baño") }, modifier = Modifier.weight(1f)) {
                        Text("Baño", maxLines = 1)
                    }
                    OutlinedButton(onClick = { onQuickPhrase("Siento dolor y mareo") }, modifier = Modifier.weight(1f)) {
                        Text("Dolor", maxLines = 1, color = CriticalRed)
                    }
                }
            }
        }

        // Patient Camera feed
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("Cámara de habitación (WebRTC local)", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                CameraPreviewSurface(
                    camera = CameraFeedEntity("local", "Teléfono de Oma", "Habitación", "local://webrtc", "WEBRTC_PATIENT", "ONLINE"),
                    hasCameraPerm = hasCameraPerm,
                    onRequestCamera = onRequestCamera,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                )
            }
        }
    }
}

@Composable
private fun CameraFeedCard(
    camera: CameraFeedEntity,
    hasCameraPerm: Boolean,
    onRequestCamera: () -> Unit,
    onFullscreen: () -> Unit,
    onToggleAudio: () -> Unit,
    onToggleStatus: () -> Unit,
    onCapture: () -> Unit,
    onDelete: () -> Unit
) {
    val (pillBg, pillFg) = when (camera.status) {
        "ONLINE" -> ConfirmGreenLight to ConfirmGreenDark
        "RECONECTANDO" -> WarningAmberLight to WarningAmberDark
        else -> CriticalRedLight to CriticalRedDark
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Videocam, contentDescription = null, tint = MedicalBlue, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(camera.name, style = MaterialTheme.typography.titleMedium)
                    Text("${camera.location} · ${camera.streamType}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusPill(
                    text = camera.status,
                    containerColor = pillBg,
                    contentColor = pillFg
                )
            }
            Spacer(Modifier.height(10.dp))
            CameraPreviewSurface(
                camera = camera,
                hasCameraPerm = hasCameraPerm,
                onRequestCamera = onRequestCamera,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row {
                    IconButton(onClick = onToggleAudio) {
                        Icon(
                            if (camera.audioEnabled) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                            contentDescription = "Audio en vivo",
                            tint = if (camera.audioEnabled) MedicalBlue else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onCapture) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = "Capturar foto", tint = MedicalBlue)
                    }
                    IconButton(onClick = onFullscreen) {
                        Icon(Icons.Filled.Fullscreen, contentDescription = "Pantalla completa", tint = MedicalBlue)
                    }
                }
                Row {
                    TextButton(onClick = onToggleStatus) { Text("Estado") }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = "Eliminar cámara", tint = CriticalRed)
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraPreviewSurface(
    camera: CameraFeedEntity,
    hasCameraPerm: Boolean,
    onRequestCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0F172A)),
        contentAlignment = Alignment.Center
    ) {
        if (camera.streamType == "WEBRTC_PATIENT" && hasCameraPerm && camera.status == "ONLINE") {
            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx)
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        runCatching {
                            val provider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview)
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Icon(Icons.Filled.Videocam, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(32.dp))
                Text(
                    text = when {
                        camera.streamType == "WEBRTC_PATIENT" && !hasCameraPerm -> "Permiso de cámara requerido para vista local"
                        camera.status == "OFFLINE" -> "Sin conexión a ${camera.streamUrl}"
                        camera.status == "RECONECTANDO" -> "Reconectando por Tailscale / red local..."
                        else -> "Enlace activo: ${camera.streamUrl}"
                    },
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
                if (camera.streamType == "WEBRTC_PATIENT" && !hasCameraPerm) {
                    Button(onClick = onRequestCamera) { Text("Activar cámara") }
                }
            }
        }
    }
}

@Composable
private fun AlertCard(
    alert: CareAlertEntity,
    activeCaregiver: String,
    onAcknowledge: () -> Unit
) {
    val isCrit = alert.urgency == "CRITICA"
    val isHigh = alert.urgency == "ALTA"
    val (bg, fg) = when {
        isCrit -> CriticalRedLight to CriticalRedDark
        isHigh -> WarningAmberLight to WarningAmberDark
        else -> MedicalBlueLight to MedicalBlue
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, if (alert.acknowledgedBy == null && isCrit) CriticalRed else MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill(alert.urgency, bg, fg)
                Spacer(Modifier.width(8.dp))
                Text(alert.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(
                    CuidoOmaRepository.formatDateTime(alert.createdAtMillis),
                    fontFamily = JetBrainsMono,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(alert.message, style = MaterialTheme.typography.bodyMedium)
            if (alert.acknowledgedBy != null) {
                Text(
                    text = "Visto por ${alert.acknowledgedBy} a las ${CuidoOmaRepository.formatTime(alert.acknowledgedAtMillis ?: alert.createdAtMillis)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = ConfirmGreenDark,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                OutlinedButton(
                    onClick = onAcknowledge,
                    modifier = Modifier.testTag("ack_alert_${alert.eventId}")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Visto por ${activeCaregiver.substringBefore(" /")}")
                }
            }
        }
    }
}

@Composable
private fun AddCameraDialog(
    onDismiss: () -> Unit,
    onSave: (CameraFeedEntity) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("Habitación") }
    var url by remember { mutableStateOf("http://100.64.0.20:8080/video") }
    var type by remember { mutableStateOf("MJPEG_HTTP") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Agregar cámara IP / Tailscale") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Ubicación") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("URL / IP RTSP o MJPEG *") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = type == "MJPEG_HTTP", onClick = { type = "MJPEG_HTTP" }, label = { Text("MJPEG") })
                    FilterChip(selected = type == "RTSP_TAILSCALE", onClick = { type = "RTSP_TAILSCALE" }, label = { Text("RTSP") })
                    FilterChip(selected = type == "WEBRTC_PATIENT", onClick = { type = "WEBRTC_PATIENT" }, label = { Text("WebRTC") })
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        CameraFeedEntity(
                            id = "cam_${UUID.randomUUID().toString().take(6)}",
                            name = name.trim(),
                            location = location.trim(),
                            streamUrl = url.trim(),
                            streamType = type,
                            status = "RECONECTANDO"
                        )
                    )
                },
                enabled = name.isNotBlank() && url.isNotBlank()
            ) {
                Text("Guardar")
            }
        }
    )
}
