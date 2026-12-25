package com.example.data.repository

import com.example.data.db.CuidoOmaDatabase
import com.example.data.model.CameraFeedEntity
import com.example.data.model.CareAlertEntity
import com.example.data.model.ChatMessageEntity
import com.example.data.model.DoseLogEntity
import com.example.data.model.MedicationEntity
import com.example.data.model.PatientProfile
import com.example.data.model.RecipeDocumentEntity
import com.example.data.model.SyncQueueEntity
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed class DoseRegistrationResult {
    data class Success(val log: DoseLogEntity) : DoseRegistrationResult()
    data class AlreadyDelivered(val existing: DoseLogEntity) : DoseRegistrationResult()
}

class CuidoOmaRepository(private val db: CuidoOmaDatabase) {

    val medications: Flow<List<MedicationEntity>> = db.medicationDao().observeActive()
    val allDoseLogs: Flow<List<DoseLogEntity>> = db.doseLogDao().observeAll()
    val allAlerts: Flow<List<CareAlertEntity>> = db.careAlertDao().observeAll()
    val activeAlerts: Flow<List<CareAlertEntity>> = db.careAlertDao().observeActive()
    val cameras: Flow<List<CameraFeedEntity>> = db.cameraFeedDao().observeAll()
    val recipes: Flow<List<RecipeDocumentEntity>> = db.recipeDao().observeAll()
    val chatMessages: Flow<List<ChatMessageEntity>> = db.chatDao().observeAll()
    val pendingSyncCount: Flow<Int> = db.syncQueueDao().observePendingCount()

    fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun observeTodayLogs(): Flow<List<DoseLogEntity>> = db.doseLogDao().observeByDate(todayKey())

    /**
     * Strict anti-double-dose logic:
     * For fixed scheduled doses, verifies no existing record exists for (dateKey, medicationId, scheduledTime).
     */
    suspend fun registerDose(
        medication: MedicationEntity,
        scheduledTime: String,
        caregiverName: String,
        reasonSos: String? = null,
        evidencePhotoUri: String? = null,
        overrideDateKey: String? = null
    ): DoseRegistrationResult {
        val dateKey = overrideDateKey ?: todayKey()
        if (medication.isFixed && scheduledTime != "SOS") {
            val existing = db.doseLogDao().findScheduledDose(dateKey, medication.id, scheduledTime)
            if (existing != null) {
                recordAlert(
                    type = "DOUBLE_DOSE_BLOCK",
                    title = "Bloqueo de Doble Dosis",
                    message = "$caregiverName intentó registrar ${medication.name} ($scheduledTime), pero ya fue entregada por ${existing.caregiverName} a las ${formatTime(existing.administeredAtMillis)}.",
                    urgency = "ALTA",
                    detectedKeywords = "doble dosis, ${medication.name}"
                )
                return DoseRegistrationResult.AlreadyDelivered(existing)
            }
        }

        val now = System.currentTimeMillis()
        val delayMin = computeDelayMinutes(scheduledTime, now)
        val eventId = UUID.randomUUID().toString()
        val log = DoseLogEntity(
            eventId = eventId,
            medicationId = medication.id,
            medicationName = medication.name,
            dateKey = dateKey,
            scheduledTime = scheduledTime,
            administeredAtMillis = now,
            caregiverName = caregiverName,
            status = "ENTREGADA",
            reasonSos = reasonSos?.takeIf { it.isNotBlank() },
            evidencePhotoUri = evidencePhotoUri,
            wasLate = medication.isFixed && delayMin > 15,
            delayMinutes = delayMin.coerceAtLeast(0),
            synced = false
        )
        db.doseLogDao().insertIgnoreDuplicate(log)
        enqueueSyncEvent(
            eventId = eventId,
            entityType = "DOSE_LOG",
            payload = JSONObject().apply {
                put("event_id", eventId)
                put("medication_id", log.medicationId)
                put("medication_name", log.medicationName)
                put("date_key", log.dateKey)
                put("scheduled_time", log.scheduledTime)
                put("caregiver_name", log.caregiverName)
                put("administered_at", log.administeredAtMillis)
                put("was_late", log.wasLate)
                put("delay_minutes", log.delayMinutes)
                put("reason_sos", log.reasonSos ?: "")
            }
        )
        return DoseRegistrationResult.Success(log)
    }

    suspend fun recordAlert(
        type: String,
        title: String,
        message: String,
        urgency: String,
        detectedKeywords: String = "",
        photoUri: String? = null
    ): CareAlertEntity {
        val eventId = UUID.randomUUID().toString()
        val alert = CareAlertEntity(
            eventId = eventId,
            type = type,
            title = title,
            message = message,
            urgency = urgency,
            detectedKeywords = detectedKeywords,
            createdAtMillis = System.currentTimeMillis(),
            photoUri = photoUri,
            synced = false
        )
        db.careAlertDao().insertIgnoreDuplicate(alert)
        enqueueSyncEvent(
            eventId = eventId,
            entityType = "CARE_ALERT",
            payload = JSONObject().apply {
                put("event_id", eventId)
                put("type", alert.type)
                put("title", alert.title)
                put("message", alert.message)
                put("urgency", alert.urgency)
                put("created_at", alert.createdAtMillis)
            }
        )
        return alert
    }

    suspend fun acknowledgeAlert(eventId: String, caregiverName: String) {
        db.careAlertDao().acknowledge(eventId, caregiverName, System.currentTimeMillis())
    }

    suspend fun saveMedication(med: MedicationEntity) {
        db.medicationDao().upsert(med)
        val eventId = UUID.randomUUID().toString()
        enqueueSyncEvent(
            eventId = eventId,
            entityType = "MEDICATION",
            payload = JSONObject().apply {
                put("event_id", eventId)
                put("id", med.id)
                put("name", med.name)
                put("dosage", med.dosage)
                put("schedule", med.scheduleTimesCsv)
                put("is_fixed", med.isFixed)
            }
        )
    }

    suspend fun archiveMedication(id: String) = db.medicationDao().archive(id)

    suspend fun saveCamera(camera: CameraFeedEntity) = db.cameraFeedDao().upsert(camera)

    suspend fun deleteCamera(id: String) = db.cameraFeedDao().delete(id)

    suspend fun saveRecipe(doc: RecipeDocumentEntity) {
        db.recipeDao().upsert(doc)
        val eventId = UUID.randomUUID().toString()
        enqueueSyncEvent(
            eventId = eventId,
            entityType = "RECIPE",
            payload = JSONObject().apply {
                put("event_id", eventId)
                put("id", doc.id)
                put("title", doc.title)
                put("issued_date", doc.issuedDate)
                put("source", doc.source)
            }
        )
    }

    suspend fun deleteRecipe(id: String) = db.recipeDao().delete(id)

    suspend fun addChatMessage(role: String, content: String, attachmentUri: String? = null) {
        db.chatDao().insert(
            ChatMessageEntity(
                role = role,
                content = content,
                attachmentUri = attachmentUri,
                timestampMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearChat() = db.chatDao().clearAll()

    suspend fun getPendingSyncItems(): List<SyncQueueEntity> = db.syncQueueDao().getPendingOnce()

    suspend fun markSyncSuccess(eventIds: List<String>) {
        if (eventIds.isEmpty()) return
        db.syncQueueDao().markSynced(eventIds)
        db.doseLogDao().markSynced(eventIds)
    }

    suspend fun incrementSyncAttempt(eventId: String) = db.syncQueueDao().incrementAttempts(eventId)

    private suspend fun enqueueSyncEvent(eventId: String, entityType: String, payload: JSONObject) {
        db.syncQueueDao().enqueue(
            SyncQueueEntity(
                eventId = eventId,
                entityType = entityType,
                payloadJson = payload.toString(),
                createdAtMillis = System.currentTimeMillis(),
                status = "PENDING"
            )
        )
    }

    /**
     * Builds the real clinical system context injected into every Gemini AI query.
     */
    suspend fun buildClinicalContext(): String {
        val meds = db.medicationDao().getActiveOnce()
        val recentLogs = db.doseLogDao().getRecentOnce(15)
        val fixedMeds = meds.filter { it.isFixed }.joinToString("\n") {
            "- ${it.name} (${it.dosage}, ${it.route}) — Horario: ${it.scheduleTimesCsv}. ${it.warningNote ?: ""}"
        }
        val sosMeds = meds.filter { !it.isFixed }.joinToString("\n") {
            "- ${it.name} (${it.dosage}, ${it.route}) — Eventual/SOS. ${it.warningNote ?: ""}"
        }
        val logsText = if (recentLogs.isEmpty()) {
            "Sin tomas registradas aún."
        } else {
            recentLogs.joinToString("\n") {
                "- ${it.dateKey} ${it.scheduledTime}: ${it.medicationName} entregada por ${it.caregiverName} a las ${formatTime(it.administeredAtMillis)}${if (it.reasonSos != null) " (Motivo: ${it.reasonSos})" else ""}"
            }
        }
        return """
Eres un asistente clínico informativo de apoyo para los cuidadores familiares de ${PatientProfile.FULL_NAME} ("Oma").
Responde SIEMPRE en español, de forma clara, directa, estructurada y con advertencias de seguridad cuando corresponda. Aclara brevemente que no sustituyes el criterio del médico tratante.

DATOS DEL PACIENTE:
- Nombre: ${PatientProfile.FULL_NAME} (${PatientProfile.AGE} años, C.I. ${PatientProfile.ID_NUMBER}, F.N. ${PatientProfile.BIRTH_DATE})
- Dirección: ${PatientProfile.ADDRESS}
- Egreso: ${PatientProfile.DISCHARGE_SOURCE} (${PatientProfile.DISCHARGE_DATE})
- Emergencia: ${PatientProfile.EMERGENCY_CONTACT}

DIAGNÓSTICOS DE EGRESO:
${PatientProfile.DIAGNOSES.joinToString("\n") { "- $it" }}

MEDICAMENTOS FIJOS ACTIVOS:
$fixedMeds

MEDICAMENTOS EVENTUALES / SOS:
$sosMeds

HISTORIAL RECIENTE DE ADMINISTRACIONES:
$logsText

REGLA CLÍNICA CRÍTICA: Si preguntan por AINEs como Diclofenac o Ibuprofeno, advierte explícitamente el riesgo por lesión renal aguda superada, insuficiencia cardíaca Estadio C y sangrado/protección gástrica.
        """.trimIndent()
    }

    private fun computeDelayMinutes(scheduledTime: String, nowMillis: Long): Int {
        if (!scheduledTime.contains(":")) return 0
        val parts = scheduledTime.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return 0
        val m = parts.getOrNull(1)?.toIntOrNull() ?: return 0
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return ((nowMillis - cal.timeInMillis) / 60_000L).toInt()
    }

    companion object {
        fun formatTime(millis: Long): String =
            SimpleDateFormat("hh:mm a", Locale("es", "VE")).format(Date(millis))

        fun formatDateTime(millis: Long): String =
            SimpleDateFormat("dd/MM hh:mm a", Locale("es", "VE")).format(Date(millis))
    }
}
