package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.CaregiverDirectory
import com.example.data.model.MedicationEntity
import com.example.data.repository.CuidoOmaRepository
import com.example.ui.CuidoOmaUiState
import com.example.ui.ScheduledDoseSlot
import com.example.ui.SlotStatus
import com.example.ui.components.MonoTimeBadge
import com.example.ui.components.OmaHeaderBanner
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

private data class DoseDialogTarget(
    val medication: MedicationEntity,
    val scheduledTime: String
)

@Composable
fun HoyScreen(
    uiState: CuidoOmaUiState,
    onCallEmergency: () -> Unit,
    onSyncTap: () -> Unit,
    onRegisterDose: (MedicationEntity, String, String, String?, String?) -> Unit,
    onAttemptLockedDose: (ScheduledDoseSlot) -> Unit,
    onSaveMedication: (String?, String, String, String, Boolean, String, String, String?, Boolean, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var doseTarget by remember { mutableStateOf<DoseDialogTarget?>(null) }
    var showAddMedDialog by remember { mutableStateOf(false) }

    val nextPending = remember(uiState.todaySlots) {
        uiState.todaySlots.firstOrNull { it.status == SlotStatus.CRITICA_T15 }
            ?: uiState.todaySlots.firstOrNull { it.status == SlotStatus.AHORA_T0 }
            ?: uiState.todaySlots.firstOrNull { it.status == SlotStatus.PROXIMA_T10 }
            ?: uiState.todaySlots.firstOrNull { it.status == SlotStatus.PENDIENTE }
    }
    val criticalCount = uiState.todaySlots.count { it.status == SlotStatus.CRITICA_T15 }
    val pendingCount = uiState.todaySlots.count { it.status != SlotStatus.ENTREGADA }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OmaHeaderBanner(
                activeCaregiver = uiState.preferences.activeCaregiver,
                pendingSyncCount = uiState.pendingSyncCount,
                onCallEmergency = onCallEmergency,
                onSyncTap = onSyncTap
            )
        }

        // Traffic-light KPI summary
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TrafficLightCard(
                    count = uiState.stats.deliveredToday,
                    label = "Entregadas",
                    containerColor = ConfirmGreenLight,
                    accentColor = ConfirmGreenDark,
                    modifier = Modifier.weight(1f)
                )
                TrafficLightCard(
                    count = pendingCount - criticalCount,
                    label = "Pendientes",
                    containerColor = WarningAmberLight,
                    accentColor = WarningAmberDark,
                    modifier = Modifier.weight(1f)
                )
                TrafficLightCard(
                    count = criticalCount,
                    label = "T+15 Crít.",
                    containerColor = CriticalRedLight,
                    accentColor = CriticalRedDark,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Spotlight next dose
        if (nextPending != null) {
            item {
                val isCritical = nextPending.status == SlotStatus.CRITICA_T15
                val isNow = nextPending.status == SlotStatus.AHORA_T0
                val cardBorder = when {
                    isCritical -> CriticalRed
                    isNow -> WarningAmber
                    else -> MedicalBlue
                }
                val cardBg = when {
                    isCritical -> CriticalRedLight.copy(alpha = 0.55f)
                    isNow -> WarningAmberLight.copy(alpha = 0.55f)
                    else -> MedicalBlueLight.copy(alpha = 0.5f)
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("next_dose_card"),
                    shape = RoundedCornerShape(20.dp),
                    color = cardBg,
                    border = BorderStroke(1.5.dp, cardBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isCritical) Icons.Filled.Warning else Icons.Filled.Alarm,
                                contentDescription = null,
                                tint = cardBorder,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    isCritical -> "ALERTA T+15 · SIN REGISTRO"
                                    isNow -> "TURNO ACTUAL · T-0"
                                    nextPending.status == SlotStatus.PROXIMA_T10 -> "AVISO PREVENTIVO · T-10"
                                    else -> "PRÓXIMO TURNO"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = cardBorder
                            )
                            Spacer(Modifier.weight(1f))
                            MonoTimeBadge(
                                time = nextPending.scheduledTime,
                                containerColor = cardBorder,
                                contentColor = Color.White
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "${nextPending.medication.name} (${nextPending.medication.dosage})",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${nextPending.medication.route} · ${nextPending.medication.instructions}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                doseTarget = DoseDialogTarget(nextPending.medication, nextPending.scheduledTime)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("quick_register_next_dose_button")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Registrar entrega ahora")
                        }
                    }
                }
            }
        }

        // Fixed schedule header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Schedule, contentDescription = null, tint = MedicalBlue, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Horarios fijos de hoy",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = { showAddMedDialog = true },
                    modifier = Modifier.testTag("add_medication_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Nuevo")
                }
            }
        }

        items(
            items = uiState.todaySlots,
            key = { "${it.medication.id}_${it.scheduledTime}" }
        ) { slot ->
            ScheduledSlotCard(
                slot = slot,
                onClick = {
                    if (slot.status == SlotStatus.ENTREGADA) {
                        onAttemptLockedDose(slot)
                    } else {
                        doseTarget = DoseDialogTarget(slot.medication, slot.scheduledTime)
                    }
                }
            )
        }

        // SOS / Eventual medications section
        item {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Medication, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Eventuales / SOS (Exigen motivo)",
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }

        items(items = uiState.sosMedications, key = { it.id }) { med ->
            SosMedicationCard(
                med = med,
                onRegister = { doseTarget = DoseDialogTarget(med, "SOS") }
            )
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    doseTarget?.let { target ->
        RegisterDoseDialog(
            medication = target.medication,
            scheduledTime = target.scheduledTime,
            defaultCaregiver = uiState.preferences.activeCaregiver,
            onDismiss = { doseTarget = null },
            onConfirm = { caregiver, reason, photoUri ->
                onRegisterDose(target.medication, target.scheduledTime, caregiver, reason, photoUri)
                doseTarget = null
            }
        )
    }

    if (showAddMedDialog) {
        AddMedicationDialog(
            onDismiss = { showAddMedDialog = false },
            onSave = { name, dosage, route, isFixed, times, instructions, warning, highRisk, photo ->
                onSaveMedication(null, name, dosage, route, isFixed, times, instructions, warning, highRisk, photo)
                showAddMedDialog = false
            }
        )
    }
}

@Composable
private fun TrafficLightCard(
    count: Int,
    label: String,
    containerColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = containerColor
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineMedium,
                color = accentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ScheduledSlotCard(
    slot: ScheduledDoseSlot,
    onClick: () -> Unit
) {
    val isDelivered = slot.status == SlotStatus.ENTREGADA
    val (borderColor, badgeBg, badgeFg, statusLabel) = when (slot.status) {
        SlotStatus.ENTREGADA -> Quad(ConfirmGreen, ConfirmGreenLight, ConfirmGreenDark, "ENTREGADA")
        SlotStatus.CRITICA_T15 -> Quad(CriticalRed, CriticalRedLight, CriticalRedDark, "CRÍTICA T+15")
        SlotStatus.AHORA_T0 -> Quad(WarningAmber, WarningAmberLight, WarningAmberDark, "HORA T-0")
        SlotStatus.PROXIMA_T10 -> Quad(MedicalBlue, MedicalBlueLight, MedicalBlue, "EN 10 MIN")
        SlotStatus.PENDIENTE -> Quad(MaterialTheme.colorScheme.outline, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, "PROGRAMADA")
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("dose_slot_${slot.medication.id}_${slot.scheduledTime}"),
        shape = RoundedCornerShape(18.dp),
        color = if (isDelivered) ConfirmGreenLight.copy(alpha = 0.35f) else Color.White,
        border = BorderStroke(if (isDelivered || slot.status == SlotStatus.CRITICA_T15) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MonoTimeBadge(
                time = slot.scheduledTime,
                containerColor = badgeBg,
                contentColor = badgeFg
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = slot.medication.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${slot.medication.dosage} · ${slot.medication.route}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isDelivered && slot.deliveredLog != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Entregada por ${slot.deliveredLog.caregiverName} a las ${CuidoOmaRepository.formatTime(slot.deliveredLog.administeredAtMillis)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ConfirmGreenDark,
                        fontWeight = FontWeight.SemiBold
                    )
                } else if (!slot.medication.warningNote.isNullOrBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = slot.medication.warningNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmberDark,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            if (isDelivered) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Bloqueada anti-doble dosis",
                    tint = ConfirmGreenDark,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                StatusPill(
                    text = statusLabel,
                    containerColor = badgeBg,
                    contentColor = badgeFg
                )
            }
        }
    }
}

@Composable
private fun SosMedicationCard(
    med: MedicationEntity,
    onRegister: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sos_med_${med.id}"),
        shape = RoundedCornerShape(18.dp),
        color = if (med.hasHighRiskAlert) CriticalRedLight.copy(alpha = 0.25f) else Color.White,
        border = BorderStroke(if (med.hasHighRiskAlert) 1.5.dp else 1.dp, if (med.hasHighRiskAlert) CriticalRed else MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(med.name, style = MaterialTheme.typography.titleMedium)
                    Text("${med.dosage} · ${med.route}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(
                    onClick = onRegister,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (med.hasHighRiskAlert) CriticalRed else MedicalBlue
                    ),
                    modifier = Modifier.testTag("register_sos_${med.id}")
                ) {
                    Text("Registrar")
                }
            }
            if (!med.warningNote.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (med.hasHighRiskAlert) CriticalRedLight else WarningAmberLight
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (med.hasHighRiskAlert) Icons.Filled.Block else Icons.Filled.Warning,
                            contentDescription = null,
                            tint = if (med.hasHighRiskAlert) CriticalRedDark else WarningAmberDark,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = med.warningNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (med.hasHighRiskAlert) CriticalRedDark else WarningAmberDark,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RegisterDoseDialog(
    medication: MedicationEntity,
    scheduledTime: String,
    defaultCaregiver: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String?, String?) -> Unit
) {
    var selectedCaregiver by remember { mutableStateOf(defaultCaregiver) }
    var reasonSos by remember { mutableStateOf("") }
    var evidenceUri by remember { mutableStateOf<Uri?>(null) }
    val isSos = !medication.isFixed || scheduledTime == "SOS"

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) evidenceUri = uri }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Confirmar entrega") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${medication.name} (${medication.dosage}) · ${if (isSos) "SOS / Eventual" else scheduledTime}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MedicalBlue
                )
                if (medication.hasHighRiskAlert && !medication.warningNote.isNullOrBlank()) {
                    Surface(
                        color = CriticalRedLight,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = medication.warningNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = CriticalRedDark,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                Text("¿Quién entregó esta dosis? *", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CaregiverDirectory.ALL.forEach { cg ->
                        val active = cg.name == selectedCaregiver
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedCaregiver = cg.name }
                                .testTag("dialog_caregiver_${cg.name.substringBefore(" ").lowercase()}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) MedicalBlueLight else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (active) BorderStroke(1.5.dp, MedicalBlue) else null
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(cg.name, style = MaterialTheme.typography.bodyMedium, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
                                if (active) Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MedicalBlue, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                if (isSos) {
                    OutlinedTextField(
                        value = reasonSos,
                        onValueChange = { reasonSos = it },
                        label = { Text("Motivo obligatorio (SOS)") },
                        placeholder = { Text("Ej: dolor de cabeza, indicación médica...") },
                        modifier = Modifier.fillMaxWidth().testTag("sos_reason_input")
                    )
                }
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (evidenceUri != null) "Foto de evidencia adjunta" else "Adjuntar foto de evidencia (opcional)")
                }
                if (evidenceUri != null) {
                    AsyncImage(
                        model = evidenceUri,
                        contentDescription = "Evidencia",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedCaregiver, reasonSos.takeIf { it.isNotBlank() }, evidenceUri?.toString()) },
                enabled = !isSos || reasonSos.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ConfirmGreen),
                modifier = Modifier.testTag("confirm_dose_button")
            ) {
                Text("Marcar ENTREGADA")
            }
        }
    )
}

@Composable
private fun AddMedicationDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, Boolean, String, String, String?, Boolean, String?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var dosage by remember { mutableStateOf("") }
    var route by remember { mutableStateOf("VO") }
    var isFixed by remember { mutableStateOf(true) }
    var timesCsv by remember { mutableStateOf("08:00") }
    var instructions by remember { mutableStateOf("") }
    var warning by remember { mutableStateOf("") }
    var highRisk by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Agregar medicamento") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre del fármaco *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dosage, onValueChange = { dosage = it }, label = { Text("Dosis (ej: 20 mg) *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = route, onValueChange = { route = it }, label = { Text("Vía (VO, Tópica, etc.)") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = isFixed, onClick = { isFixed = true }, label = { Text("Horario fijo") })
                    FilterChip(selected = !isFixed, onClick = { isFixed = false }, label = { Text("Eventual / SOS") })
                }
                if (isFixed) {
                    OutlinedTextField(value = timesCsv, onValueChange = { timesCsv = it }, label = { Text("Horas HH:mm (sep. por coma)") }, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(value = instructions, onValueChange = { instructions = it }, label = { Text("Indicaciones") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = warning, onValueChange = { warning = it }, label = { Text("Advertencia médica (opcional)") }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Alerta crítica / alto riesgo", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Switch(checked = highRisk, onCheckedChange = { highRisk = it })
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
        confirmButton = {
            Button(
                onClick = {
                    onSave(name, dosage, route, isFixed, timesCsv, instructions, warning.takeIf { it.isNotBlank() }, highRisk, null)
                },
                enabled = name.isNotBlank() && dosage.isNotBlank()
            ) {
                Text("Guardar")
            }
        }
    )
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
