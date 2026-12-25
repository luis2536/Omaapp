package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object PatientProfile {
    const val FULL_NAME = "Omaira del Carmen Velásquez de Silva"
    const val SHORT_NAME = "Oma"
    const val AGE = 74
    const val ID_NUMBER = "5.263.456"
    const val BIRTH_DATE = "15/02/1952"
    const val ADDRESS = "Santa Cruz, Calle Miranda"
    const val DISCHARGE_SOURCE = "Hospital Central de Maracay"
    const val DISCHARGE_DATE = "07/12/2026"
    const val EMERGENCY_CONTACT = "José Silva (0412-0472059)"
    const val EMERGENCY_PHONE = "04120472059"

    val DIAGNOSES = listOf(
        "ACV hemorrágico / hemorragia subaracnoidea (Hunt Hess 3, Fisher III modificada) en resolución",
        "Hipertensión arterial sistémica controlada",
        "Insuficiencia cardíaca crónica Estadio C Clase III",
        "Cardiopatía hipertensiva compensada",
        "Lesión renal aguda superada",
        "Trastorno hidroelectrolítico en resolución",
        "Anemia normocítica superada",
        "Enfermedad venosa crónica CEAP C2"
    )
}

data class Caregiver(
    val name: String,
    val relation: String,
    val phone: String = "",
    val isEmergency: Boolean = false
)

object CaregiverDirectory {
    val ALL = listOf(
        Caregiver("David Silva", "Esposo"),
        Caregiver("José Antonio / José Silva", "Hijo (Emergencia)", "0412-0472059", isEmergency = true),
        Caregiver("Angibel Silva", "Hija"),
        Caregiver("Estivalin Pinto", "Nuera"),
        Caregiver("Luis Ramos", "Nieto"),
        Caregiver("María Elena", "Familiar / Cuidadora")
    )
}

enum class DeviceRole(val id: String, val label: String, val description: String) {
    HOST("HOST", "Servidor Principal (Host)", "Mantiene la base local y coordina la red Portal Sky / Tailscale."),
    CAREGIVER("CAREGIVER", "Cuidador (Cliente)", "Registra tomas, recibe alarmas escalonadas y monitorea a Oma."),
    PATIENT("PATIENT", "Paciente (Teléfono de Oma)", "Botón gigante de ayuda, voz en vivo y cámara WebRTC/local.")
}

@Entity(tableName = "medications")
data class MedicationEntity(
    @PrimaryKey val id: String,
    val name: String,
    val dosage: String,
    val route: String,
    val isFixed: Boolean,
    val scheduleTimesCsv: String, // e.g. "07:30,19:30" or "" for SOS
    val instructions: String,
    val warningNote: String? = null,
    val hasHighRiskAlert: Boolean = false,
    val photoUri: String? = null,
    val active: Boolean = true
) {
    fun scheduleList(): List<String> =
        scheduleTimesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

@Entity(
    tableName = "dose_logs",
    indices = [
        Index(value = ["eventId"], unique = true),
        Index(value = ["dateKey", "medicationId", "scheduledTime"])
    ]
)
data class DoseLogEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0,
    val eventId: String,
    val medicationId: String,
    val medicationName: String,
    val dateKey: String,        // yyyy-MM-dd
    val scheduledTime: String,  // HH:mm or "SOS"
    val administeredAtMillis: Long,
    val caregiverName: String,
    val status: String = "ENTREGADA",
    val reasonSos: String? = null,
    val evidencePhotoUri: String? = null,
    val wasLate: Boolean = false,
    val delayMinutes: Int = 0,
    val synced: Boolean = false
)

@Entity(
    tableName = "care_alerts",
    indices = [Index(value = ["eventId"], unique = true)]
)
data class CareAlertEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0,
    val eventId: String,
    val type: String, // VOICE_SOS, MANUAL_SOS, ALARM_T15, DOUBLE_DOSE_BLOCK, CAMERA_CAPTURE
    val title: String,
    val message: String,
    val urgency: String, // CRITICA, ALTA, MEDIA, INFO
    val detectedKeywords: String = "",
    val createdAtMillis: Long,
    val acknowledgedBy: String? = null,
    val acknowledgedAtMillis: Long? = null,
    val photoUri: String? = null,
    val synced: Boolean = false
)

@Entity(tableName = "camera_feeds")
data class CameraFeedEntity(
    @PrimaryKey val id: String,
    val name: String,
    val location: String,
    val streamUrl: String,
    val streamType: String, // WEBRTC_PATIENT, MJPEG_HTTP, RTSP_TAILSCALE
    val status: String,     // ONLINE, RECONECTANDO, OFFLINE
    val audioEnabled: Boolean = true,
    val bidirectionalAudio: Boolean = false,
    val lastCaptureUri: String? = null
)

@Entity(tableName = "recipe_documents")
data class RecipeDocumentEntity(
    @PrimaryKey val id: String,
    val title: String,
    val issuedDate: String,
    val source: String,
    val notes: String,
    val photoUri: String? = null,
    val createdAtMillis: Long
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // user, model
    val content: String,
    val attachmentUri: String? = null,
    val timestampMillis: Long
)

@Entity(
    tableName = "sync_queue",
    indices = [Index(value = ["eventId"], unique = true)]
)
data class SyncQueueEntity(
    @PrimaryKey val eventId: String,
    val entityType: String, // DOSE_LOG, CARE_ALERT, MEDICATION, RECIPE
    val payloadJson: String,
    val createdAtMillis: Long,
    val status: String = "PENDING", // PENDING, SYNCED
    val attempts: Int = 0
)
