package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.CuidoOmaApplication
import com.example.ai.GeminiClinicalClient
import com.example.alarm.AlarmChannels
import com.example.data.model.CameraFeedEntity
import com.example.data.model.CareAlertEntity
import com.example.data.model.ChatMessageEntity
import com.example.data.model.DeviceRole
import com.example.data.model.DoseLogEntity
import com.example.data.model.MedicationEntity
import com.example.data.model.RecipeDocumentEntity
import com.example.data.prefs.AppPreferences
import com.example.data.repository.DoseRegistrationResult
import com.example.sync.LocalSyncClient
import com.example.voice.VoiceKeywordClassifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class AppTab(val label: String) {
    HOY("Hoy"),
    VIGILANCIA("Vigilancia"),
    ESTADISTICAS("Estadísticas"),
    MEDICO_IA("Médico IA"),
    AJUSTES("Ajustes")
}

enum class SlotStatus {
    ENTREGADA,
    CRITICA_T15,
    AHORA_T0,
    PROXIMA_T10,
    PENDIENTE
}

data class ScheduledDoseSlot(
    val medication: MedicationEntity,
    val scheduledTime: String,
    val status: SlotStatus,
    val deliveredLog: DoseLogEntity?,
    val minutesDiff: Int
)

data class CareStats(
    val totalScheduledToday: Int = 0,
    val deliveredToday: Int = 0,
    val dailyAdherencePct: Int = 0,
    val weeklyAdherencePct: Int = 0,
    val onTimeCount: Int = 0,
    val lateCount: Int = 0,
    val avgAlertResponseMin: Int = 0,
    val caregiverCounts: Map<String, Int> = emptyMap(),
    val last7DaysPcts: List<Pair<String, Int>> = emptyList()
)

data class ActiveAlarmBanner(
    val title: String,
    val message: String,
    val urgency: String, // CRITICA, ALTA, MEDIA, BLOQUEO
    val medId: String? = null,
    val scheduledTime: String? = null,
    val isPersistent: Boolean = false
)

data class CuidoOmaUiState(
    val preferences: AppPreferences = AppPreferences(),
    val medications: List<MedicationEntity> = emptyList(),
    val todaySlots: List<ScheduledDoseSlot> = emptyList(),
    val sosMedications: List<MedicationEntity> = emptyList(),
    val todayLogs: List<DoseLogEntity> = emptyList(),
    val allLogs: List<DoseLogEntity> = emptyList(),
    val allAlerts: List<CareAlertEntity> = emptyList(),
    val activeAlerts: List<CareAlertEntity> = emptyList(),
    val cameras: List<CameraFeedEntity> = emptyList(),
    val recipes: List<RecipeDocumentEntity> = emptyList(),
    val chatMessages: List<ChatMessageEntity> = emptyList(),
    val pendingSyncCount: Int = 0,
    val stats: CareStats = CareStats(),
    val activeBanner: ActiveAlarmBanner? = null,
    val isAiLoading: Boolean = false,
    val isSyncing: Boolean = false,
    val statusMessage: String? = null
)

class CuidoOmaViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as CuidoOmaApplication
    private val repo = app.repository
    private val prefs = app.preferences
    private val sound = app.soundPlayer
    private val scheduler = app.alarmScheduler
    private val gemini = GeminiClinicalClient()
    private val syncClient = LocalSyncClient()

    private val activeBanner = MutableStateFlow<ActiveAlarmBanner?>(null)
    private val isAiLoading = MutableStateFlow(false)
    private val isSyncing = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)

    private data class CoreBundle(
        val preferences: AppPreferences,
        val medications: List<MedicationEntity>,
        val todayLogs: List<DoseLogEntity>,
        val allLogs: List<DoseLogEntity>,
        val allAlerts: List<CareAlertEntity>
    )

    private data class ExtraBundle(
        val cameras: List<CameraFeedEntity>,
        val recipes: List<RecipeDocumentEntity>,
        val chatMessages: List<ChatMessageEntity>,
        val pendingSync: Int
    )

    private val coreFlow = combine(
        prefs.preferencesFlow,
        repo.medications,
        repo.observeTodayLogs(),
        repo.allDoseLogs,
        repo.allAlerts
    ) { p, meds, todayLogs, allLogs, allAlerts ->
        CoreBundle(p, meds, todayLogs, allLogs, allAlerts)
    }

    private val extraFlow = combine(
        repo.cameras,
        repo.recipes,
        repo.chatMessages,
        repo.pendingSyncCount
    ) { cams, docs, chat, pending ->
        ExtraBundle(cams, docs, chat, pending)
    }

    val uiState: StateFlow<CuidoOmaUiState> = combine(
        coreFlow,
        extraFlow,
        activeBanner,
        isAiLoading,
        isSyncing,
        statusMessage
    ) { args ->
        val core = args[0] as CoreBundle
        val extra = args[1] as ExtraBundle
        val banner = args[2] as ActiveAlarmBanner?
        val aiLoading = args[3] as Boolean
        val syncing = args[4] as Boolean
        val msg = args[5] as String?

        val slots = buildTodaySlots(core.medications, core.todayLogs)
        val sosMeds = core.medications.filter { !it.isFixed }
        val stats = computeStats(core.medications, core.todayLogs, core.allLogs, core.allAlerts)

        CuidoOmaUiState(
            preferences = core.preferences,
            medications = core.medications,
            todaySlots = slots,
            sosMedications = sosMeds,
            todayLogs = core.todayLogs,
            allLogs = core.allLogs,
            allAlerts = core.allAlerts,
            activeAlerts = core.allAlerts.filter { it.acknowledgedBy == null },
            cameras = extra.cameras,
            recipes = extra.recipes,
            chatMessages = extra.chatMessages,
            pendingSyncCount = extra.pendingSync,
            stats = stats,
            activeBanner = banner,
            isAiLoading = aiLoading,
            isSyncing = syncing,
            statusMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CuidoOmaUiState()
    )

    fun dismissBanner() {
        sound.stopPersistentAlarm()
        activeBanner.value = null
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    fun setActiveCaregiver(name: String) {
        viewModelScope.launch { prefs.setActiveCaregiver(name) }
    }

    fun setDeviceRole(role: DeviceRole) {
        viewModelScope.launch {
            prefs.setDeviceRole(role)
            statusMessage.value = "Rol actualizado a: ${role.label}"
        }
    }

    fun setServerUrl(url: String) {
        viewModelScope.launch {
            prefs.setServerUrl(url)
            statusMessage.value = "Servidor configurado: $url"
        }
    }

    fun setGeminiApiKey(key: String) {
        viewModelScope.launch {
            prefs.setGeminiApiKey(key)
            statusMessage.value = if (key.isBlank()) "Gemini API Key eliminada" else "Gemini API Key guardada localmente"
        }
    }

    fun setAlarmSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setAlarmSoundEnabled(enabled) }
    }

    fun setVoiceAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setVoiceAlertsEnabled(enabled) }
    }

    fun registerDose(
        medication: MedicationEntity,
        scheduledTime: String,
        caregiverName: String,
        reasonSos: String? = null,
        evidencePhotoUri: String? = null
    ) {
        viewModelScope.launch {
            when (val res = repo.registerDose(medication, scheduledTime, caregiverName, reasonSos, evidencePhotoUri)) {
                is DoseRegistrationResult.Success -> {
                    sound.stopPersistentAlarm()
                    activeBanner.value = null
                    statusMessage.value = "Confirmada: ${medication.name} entregada por $caregiverName."
                }
                is DoseRegistrationResult.AlreadyDelivered -> {
                    if (uiState.value.preferences.alarmSoundEnabled) {
                        sound.playEscalatedTone("CRITICA")
                    }
                    activeBanner.value = ActiveAlarmBanner(
                        title = "DOBLE DOSIS BLOQUEADA",
                        message = "${medication.name} ($scheduledTime) ya fue entregada por ${res.existing.caregiverName} a las ${formatTime(res.existing.administeredAtMillis)}. No administrar nuevamente.",
                        urgency = "BLOQUEO",
                        medId = medication.id,
                        scheduledTime = scheduledTime
                    )
                }
            }
        }
    }

    fun snoozeAlarm(medName: String, scheduledTime: String) {
        sound.stopPersistentAlarm()
        scheduler.scheduleSnooze(medName, scheduledTime, 5)
        activeBanner.value = null
        statusMessage.value = "Alarma de $medName pospuesta 5 minutos."
    }

    fun triggerManualSos() {
        viewModelScope.launch {
            if (uiState.value.preferences.voiceAlertsEnabled) {
                sound.startPersistentAlarm()
            }
            val alert = repo.recordAlert(
                type = "MANUAL_SOS",
                title = "¡OMA PIDIÓ AYUDA!",
                message = "Botón gigante de emergencia pulsado desde el teléfono de Oma.",
                urgency = "CRITICA",
                detectedKeywords = "botón ayuda"
            )
            AlarmChannels.showNotification(
                app,
                alert.eventId.hashCode(),
                AlarmChannels.CHANNEL_ALERT,
                alert.title,
                alert.message
            )
            activeBanner.value = ActiveAlarmBanner(
                title = alert.title,
                message = alert.message,
                urgency = "CRITICA",
                isPersistent = true
            )
        }
    }

    fun processVoiceTranscript(transcript: String) {
        val clean = transcript.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val result = VoiceKeywordClassifier.classify(clean)
            if (uiState.value.preferences.voiceAlertsEnabled && (result.urgency == "CRITICA" || result.urgency == "ALTA")) {
                sound.playEscalatedTone(result.urgency)
            }
            val alert = repo.recordAlert(
                type = "VOICE_SOS",
                title = "${result.label} (Voz de Oma)",
                message = "\"$clean\"",
                urgency = result.urgency,
                detectedKeywords = result.detectedKeywords.joinToString(", ")
            )
            AlarmChannels.showNotification(
                app,
                alert.eventId.hashCode(),
                AlarmChannels.CHANNEL_ALERT,
                alert.title,
                alert.message
            )
            if (result.urgency == "CRITICA" || result.urgency == "ALTA") {
                activeBanner.value = ActiveAlarmBanner(
                    title = alert.title,
                    message = alert.message,
                    urgency = result.urgency
                )
            } else {
                statusMessage.value = "Voz registrada (${result.urgency}): \"$clean\""
            }
        }
    }

    fun acknowledgeAlert(eventId: String) {
        viewModelScope.launch {
            sound.stopPersistentAlarm()
            val caregiver = uiState.value.preferences.activeCaregiver
            repo.acknowledgeAlert(eventId, caregiver)
            if (activeBanner.value?.urgency == "CRITICA") {
                activeBanner.value = null
            }
            statusMessage.value = "Alerta confirmada como vista por $caregiver."
        }
    }

    fun saveMedication(
        existingId: String?,
        name: String,
        dosage: String,
        route: String,
        isFixed: Boolean,
        scheduleTimesCsv: String,
        instructions: String,
        warningNote: String?,
        hasHighRiskAlert: Boolean,
        photoUri: String?
    ) {
        viewModelScope.launch {
            val med = MedicationEntity(
                id = existingId ?: "med_${UUID.randomUUID().toString().take(8)}",
                name = name.trim(),
                dosage = dosage.trim(),
                route = route.trim(),
                isFixed = isFixed,
                scheduleTimesCsv = if (isFixed) scheduleTimesCsv.trim() else "",
                instructions = instructions.trim(),
                warningNote = warningNote?.takeIf { it.isNotBlank() },
                hasHighRiskAlert = hasHighRiskAlert,
                photoUri = photoUri
            )
            repo.saveMedication(med)
            scheduler.scheduleAllForToday(uiState.value.medications + med)
            statusMessage.value = "Medicamento guardado: ${med.name}"
        }
    }

    fun archiveMedication(id: String) {
        viewModelScope.launch {
            repo.archiveMedication(id)
            statusMessage.value = "Medicamento archivado."
        }
    }

    fun saveCamera(camera: CameraFeedEntity) {
        viewModelScope.launch {
            repo.saveCamera(camera)
            statusMessage.value = "Cámara guardada: ${camera.name}"
        }
    }

    fun deleteCamera(id: String) {
        viewModelScope.launch { repo.deleteCamera(id) }
    }

    fun toggleCameraStatus(camera: CameraFeedEntity) {
        val next = when (camera.status) {
            "ONLINE" -> "RECONECTANDO"
            "RECONECTANDO" -> "OFFLINE"
            else -> "ONLINE"
        }
        viewModelScope.launch { repo.saveCamera(camera.copy(status = next)) }
    }

    fun toggleCameraAudio(camera: CameraFeedEntity) {
        viewModelScope.launch { repo.saveCamera(camera.copy(audioEnabled = !camera.audioEnabled)) }
    }

    fun recordCameraCapture(camera: CameraFeedEntity, photoUri: String? = null) {
        viewModelScope.launch {
            repo.recordAlert(
                type = "CAMERA_CAPTURE",
                title = "Captura de ${camera.name}",
                message = "Instantánea guardada en historial de vigilancia (${camera.location}).",
                urgency = "INFO",
                photoUri = photoUri
            )
            statusMessage.value = "Captura guardada en historial."
        }
    }

    fun saveRecipe(title: String, source: String, issuedDate: String, notes: String, photoUri: String?) {
        viewModelScope.launch {
            repo.saveRecipe(
                RecipeDocumentEntity(
                    id = "doc_${UUID.randomUUID().toString().take(8)}",
                    title = title.trim(),
                    issuedDate = issuedDate.trim().ifBlank { todayDisplay() },
                    source = source.trim().ifBlank { "Registro Familiar" },
                    notes = notes.trim(),
                    photoUri = photoUri,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
            statusMessage.value = "Récipe guardado en base local."
        }
    }

    fun deleteRecipe(id: String) {
        viewModelScope.launch { repo.deleteRecipe(id) }
    }

    fun sendAiMessage(prompt: String, imageUri: Uri?) {
        val text = prompt.trim()
        if (text.isEmpty() && imageUri == null) return
        viewModelScope.launch {
            repo.addChatMessage(
                role = "user",
                content = text.ifBlank { "Analizar imagen adjunta de récipe o medicamento." },
                attachmentUri = imageUri?.toString()
            )
            isAiLoading.value = true
            val contextText = repo.buildClinicalContext()
            val apiKey = uiState.value.preferences.geminiApiKey
            val result = gemini.askGemini(app, apiKey, contextText, text, imageUri)
            result.onSuccess { answer ->
                repo.addChatMessage("model", answer)
            }.onFailure { err ->
                repo.addChatMessage("model", "⚠️ ${err.localizedMessage ?: "No se pudo consultar a Gemini."}")
            }
            isAiLoading.value = false
        }
    }

    fun clearChat() {
        viewModelScope.launch { repo.clearChat() }
    }

    fun syncNow() {
        if (isSyncing.value) return
        viewModelScope.launch {
            isSyncing.value = true
            val pending = repo.getPendingSyncItems()
            val outcome = syncClient.pushPendingEvents(uiState.value.preferences.serverUrl, pending)
            if (outcome.success) {
                repo.markSyncSuccess(outcome.syncedIds)
                prefs.setLastSyncMillis(System.currentTimeMillis())
            } else {
                pending.forEach { repo.incrementSyncAttempt(it.eventId) }
            }
            statusMessage.value = outcome.message
            isSyncing.value = false
        }
    }

    // --- Test Simulator Actions ---
    fun simulateAlarmT0() {
        sound.startPersistentAlarm()
        val firstMed = uiState.value.medications.firstOrNull { it.isFixed }
        activeBanner.value = ActiveAlarmBanner(
            title = "PRUEBA T-0: Hora exacta de toma",
            message = "Alarma persistente simulada para ${firstMed?.name ?: "Lasix / Furosemida 20 mg"} (${firstMed?.dosage ?: "20 mg"}). Confirma entrega o pospón.",
            urgency = "ALTA",
            medId = firstMed?.id,
            scheduledTime = firstMed?.scheduleList()?.firstOrNull() ?: "07:30",
            isPersistent = true
        )
        AlarmChannels.showNotification(
            app,
            9001,
            AlarmChannels.CHANNEL_ALARM,
            "Prueba de Alarma CuidoOma",
            "Esta es una prueba sonora escalonada T-0."
        )
    }

    fun simulateDoubleDoseBlock() {
        sound.playEscalatedTone("CRITICA")
        viewModelScope.launch {
            repo.recordAlert(
                type = "DOUBLE_DOSE_BLOCK",
                title = "SIMULACIÓN: Bloqueo Doble Dosis",
                message = "Ejemplo de bloqueo: Angibel Silva intentó marcar Lasix 20 mg (07:30), pero ya fue entregada por David Silva.",
                urgency = "ALTA",
                detectedKeywords = "simulación, doble dosis"
            )
        }
        activeBanner.value = ActiveAlarmBanner(
            title = "DOBLE DOSIS BLOQUEADA (Prueba)",
            message = "Lasix / Furosemida 20 mg (07:30) ya fue entregada por David Silva a las 07:32 AM. El sistema impide repetir la toma.",
            urgency = "BLOQUEO"
        )
    }

    fun simulateVoiceAlert() {
        processVoiceTranscript("Ayuda por favor, siento un dolor fuerte en la cabeza y un poco de mareo")
    }

    private fun buildTodaySlots(
        medications: List<MedicationEntity>,
        todayLogs: List<DoseLogEntity>
    ): List<ScheduledDoseSlot> {
        val nowCal = Calendar.getInstance()
        val nowMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
        val slots = mutableListOf<ScheduledDoseSlot>()

        medications.filter { it.isFixed && it.active }.forEach { med ->
            med.scheduleList().forEach { time ->
                val parts = time.split(":")
                val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
                val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
                val slotMin = h * 60 + m
                val diff = nowMinutes - slotMin
                val delivered = todayLogs.firstOrNull { it.medicationId == med.id && it.scheduledTime == time }

                val status = when {
                    delivered != null -> SlotStatus.ENTREGADA
                    diff > 15 -> SlotStatus.CRITICA_T15
                    diff in 0..15 -> SlotStatus.AHORA_T0
                    diff in -10..-1 -> SlotStatus.PROXIMA_T10
                    else -> SlotStatus.PENDIENTE
                }
                slots.add(ScheduledDoseSlot(med, time, status, delivered, diff))
            }
        }
        return slots.sortedWith(compareBy({ it.scheduledTime }, { it.medication.name }))
    }

    private fun computeStats(
        medications: List<MedicationEntity>,
        todayLogs: List<DoseLogEntity>,
        allLogs: List<DoseLogEntity>,
        allAlerts: List<CareAlertEntity>
    ): CareStats {
        val dailyTotalSlots = medications.filter { it.isFixed && it.active }.sumOf { it.scheduleList().size }.coerceAtLeast(1)
        val deliveredTodayKeys = todayLogs.filter { it.scheduledTime != "SOS" }
            .map { "${it.medicationId}_${it.scheduledTime}" }.toSet().size
        val dailyPct = ((deliveredTodayKeys * 100f) / dailyTotalSlots).toInt().coerceIn(0, 100)

        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val labelFmt = SimpleDateFormat("EEE", Locale("es", "VE"))
        val cal = Calendar.getInstance()
        val last7 = mutableListOf<Pair<String, Int>>()
        var weekTotalPct = 0
        for (i in 6 downTo 0) {
            val c = cal.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, -i)
            val key = fmt.format(c.time)
            val count = allLogs.filter { it.dateKey == key && it.scheduledTime != "SOS" }
                .map { "${it.medicationId}_${it.scheduledTime}" }.toSet().size
            val pct = ((count * 100f) / dailyTotalSlots).toInt().coerceIn(0, 100)
            last7.add(labelFmt.format(c.time).replaceFirstChar { it.uppercase() }.take(3) to pct)
            weekTotalPct += pct
        }
        val fixedLogs = allLogs.filter { it.scheduledTime != "SOS" }
        val onTime = fixedLogs.count { !it.wasLate }
        val late = fixedLogs.count { it.wasLate }

        val ackedAlerts = allAlerts.filter { it.acknowledgedAtMillis != null }
        val avgRespMin = if (ackedAlerts.isEmpty()) 0 else {
            (ackedAlerts.map { ((it.acknowledgedAtMillis!! - it.createdAtMillis) / 60_000L).coerceAtLeast(1) }.average()).toInt()
        }

        val caregiverMap = allLogs.groupingBy { it.caregiverName }.eachCount()
            .entries.sortedByDescending { it.value }
            .associate { it.key to it.value }

        return CareStats(
            totalScheduledToday = dailyTotalSlots,
            deliveredToday = deliveredTodayKeys,
            dailyAdherencePct = dailyPct,
            weeklyAdherencePct = weekTotalPct / 7,
            onTimeCount = onTime,
            lateCount = late,
            avgAlertResponseMin = avgRespMin,
            caregiverCounts = caregiverMap,
            last7DaysPcts = last7
        )
    }

    private fun todayDisplay(): String =
        SimpleDateFormat("dd/MM/yyyy", Locale("es", "VE")).format(Date())

    private fun formatTime(millis: Long): String =
        SimpleDateFormat("hh:mm a", Locale("es", "VE")).format(Date(millis))
}
