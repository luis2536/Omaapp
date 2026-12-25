package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.DeviceRole
import com.example.data.model.PatientProfile
import com.example.data.model.RecipeDocumentEntity
import com.example.ui.CuidoOmaUiState
import com.example.ui.components.CaregiverSelectorRow
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MedicalBlue
import com.example.ui.theme.MedicalBlueLight
import com.example.ui.theme.WarningAmber

@Composable
fun AjustesScreen(
    uiState: CuidoOmaUiState,
    onSelectCaregiver: (String) -> Unit,
    onSelectRole: (DeviceRole) -> Unit,
    onSaveServerUrl: (String) -> Unit,
    onSaveGeminiKey: (String) -> Unit,
    onToggleAlarmSound: (Boolean) -> Unit,
    onToggleVoiceAlerts: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onSaveRecipe: (String, String, String, String, String?) -> Unit,
    onDeleteRecipe: (String) -> Unit,
    onSimulateAlarm: () -> Unit,
    onSimulateDoubleDose: () -> Unit,
    onSimulateVoiceAlert: () -> Unit,
    modifier: Modifier = Modifier
) {
    var serverUrlDraft by remember(uiState.preferences.serverUrl) { mutableStateOf(uiState.preferences.serverUrl) }
    var apiKeyDraft by remember(uiState.preferences.geminiApiKey) { mutableStateOf(uiState.preferences.geminiApiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var showAddRecipeDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Ajustes y Récipes", style = MaterialTheme.typography.headlineMedium)
        }

        // Active caregiver identity
        item {
            SettingsCard(title = "Cuidador activo en este teléfono", icon = Icons.Filled.Devices) {
                CaregiverSelectorRow(
                    selected = uiState.preferences.activeCaregiver,
                    onSelect = onSelectCaregiver
                )
            }
        }

        // Integrated Test Simulator
        item {
            SettingsCard(title = "Simulador de pruebas integrado", icon = Icons.Filled.BugReport) {
                Text(
                    "Prueba las alarmas sonoras, el bloqueo anti-doble dosis y la alerta de voz de Oma desde aquí.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = onSimulateAlarm,
                    colors = ButtonDefaults.buttonColors(containerColor = WarningAmber),
                    modifier = Modifier.fillMaxWidth().testTag("sim_alarm_button")
                ) {
                    Icon(Icons.Filled.Alarm, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Probar alarma sonora (T-0)")
                }
                Button(
                    onClick = onSimulateDoubleDose,
                    colors = ButtonDefaults.buttonColors(containerColor = CriticalRed),
                    modifier = Modifier.fillMaxWidth().testTag("sim_double_dose_button")
                ) {
                    Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Simular bloqueo de doble dosis")
                }
                OutlinedButton(
                    onClick = onSimulateVoiceAlert,
                    modifier = Modifier.fillMaxWidth().testTag("sim_voice_alert_button")
                ) {
                    Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Simular alerta de voz de Oma")
                }
            }
        }

        // Device role + Local-First Sync (Portal Sky / Tailscale)
        item {
            SettingsCard(title = "Red Local-First (Portal Sky / Tailscale)", icon = Icons.Filled.CloudSync) {
                Text("Rol de este dispositivo:", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DeviceRole.entries.forEach { role ->
                        FilterChip(
                            selected = uiState.preferences.deviceRole == role,
                            onClick = { onSelectRole(role) },
                            label = {
                                Text(
                                    when (role) {
                                        DeviceRole.HOST -> "Host"
                                        DeviceRole.CAREGIVER -> "Cuidador"
                                        DeviceRole.PATIENT -> "Oma"
                                    }
                                )
                            },
                            modifier = Modifier.testTag("role_chip_${role.id.lowercase()}")
                        )
                    }
                }
                Text(
                    uiState.preferences.deviceRole.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = serverUrlDraft,
                    onValueChange = { serverUrlDraft = it },
                    label = { Text("URL / IP del Host") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onSaveServerUrl(serverUrlDraft) }, modifier = Modifier.weight(1f)) {
                        Text("Guardar IP")
                    }
                    Button(
                        onClick = onSyncNow,
                        enabled = !uiState.isSyncing,
                        modifier = Modifier.weight(1f).testTag("sync_now_button")
                    ) {
                        Text(if (uiState.isSyncing) "Sinc..." else "Sincronizar (${uiState.pendingSyncCount})")
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Sonido de alarmas escalonadas", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Switch(checked = uiState.preferences.alarmSoundEnabled, onCheckedChange = onToggleAlarmSound)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Alertas sonoras de voz de Oma", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Switch(checked = uiState.preferences.voiceAlertsEnabled, onCheckedChange = onToggleVoiceAlerts)
                }
            }
        }

        // Gemini API Key
        item {
            SettingsCard(title = "Gemini API Key (Médico IA)", icon = Icons.Filled.Key) {
                Text(
                    "Se guarda únicamente en este dispositivo. Necesaria para el chat clínico y la lectura de fotos de récipes/cajas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = apiKeyDraft,
                    onValueChange = { apiKeyDraft = it },
                    label = { Text("API Key de Gemini") },
                    singleLine = true,
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(
                                if (showApiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = "Mostrar u ocultar clave"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("gemini_api_key_input")
                )
                Button(
                    onClick = { onSaveGeminiKey(apiKeyDraft) },
                    modifier = Modifier.fillMaxWidth().testTag("save_gemini_key_button")
                ) {
                    Text("Guardar API Key")
                }
            }
        }

        // Patient Discharge Report
        item {
            SettingsCard(title = "Resumen de Egreso precargado", icon = Icons.Filled.LocalHospital) {
                Text(PatientProfile.FULL_NAME, style = MaterialTheme.typography.titleSmall)
                Text(
                    "C.I. ${PatientProfile.ID_NUMBER} · F.N. ${PatientProfile.BIRTH_DATE} (${PatientProfile.AGE} años)\n" +
                        "${PatientProfile.ADDRESS}\n" +
                        "${PatientProfile.DISCHARGE_SOURCE} (${PatientProfile.DISCHARGE_DATE})\n" +
                        "Emergencia: ${PatientProfile.EMERGENCY_CONTACT}",
                    fontFamily = JetBrainsMono,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                PatientProfile.DIAGNOSES.forEach { dx ->
                    Text("• $dx", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // Recipes Database Header
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Description, contentDescription = null, tint = MedicalBlue, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Base de récipes (${uiState.recipes.size})", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { showAddRecipeDialog = true }, modifier = Modifier.testTag("add_recipe_button")) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Adjuntar")
                }
            }
        }

        items(items = uiState.recipes, key = { it.id }) { doc ->
            RecipeCard(doc = doc, onDelete = { onDeleteRecipe(doc.id) })
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showAddRecipeDialog) {
        AddRecipeDialog(
            onDismiss = { showAddRecipeDialog = false },
            onSave = { title, source, date, notes, photo ->
                onSaveRecipe(title, source, date, notes, photo)
                showAddRecipeDialog = false
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MedicalBlue, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

@Composable
private fun RecipeCard(doc: RecipeDocumentEntity, onDelete: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(doc.title, style = MaterialTheme.typography.titleSmall)
                    Text("${doc.source} · ${doc.issuedDate}", style = MaterialTheme.typography.labelSmall, color = MedicalBlue)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Eliminar récipe", tint = CriticalRed)
                }
            }
            if (!doc.photoUri.isNullOrBlank()) {
                AsyncImage(
                    model = doc.photoUri,
                    contentDescription = doc.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            }
            if (doc.notes.isNotBlank()) {
                Text(doc.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AddRecipeDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var source by remember { mutableStateOf("Consulta Médica") }
    var date by remember { mutableStateOf("07/12/2026") }
    var notes by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf<Uri?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) photoUri = uri }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Agregar récipe / informe") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Título *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = source, onValueChange = { source = it }, label = { Text("Médico u hospital") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Fecha") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notas / indicaciones") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (photoUri != null) "Foto adjunta" else "Adjuntar foto del récipe")
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
        confirmButton = {
            Button(
                onClick = { onSave(title, source, date, notes, photoUri?.toString()) },
                enabled = title.isNotBlank()
            ) {
                Text("Guardar")
            }
        }
    )
}
