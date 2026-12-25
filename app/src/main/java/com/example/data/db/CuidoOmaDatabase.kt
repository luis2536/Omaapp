package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.CameraFeedEntity
import com.example.data.model.CareAlertEntity
import com.example.data.model.ChatMessageEntity
import com.example.data.model.DoseLogEntity
import com.example.data.model.MedicationEntity
import com.example.data.model.RecipeDocumentEntity
import com.example.data.model.SyncQueueEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        MedicationEntity::class,
        DoseLogEntity::class,
        CareAlertEntity::class,
        CameraFeedEntity::class,
        RecipeDocumentEntity::class,
        ChatMessageEntity::class,
        SyncQueueEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class CuidoOmaDatabase : RoomDatabase() {
    abstract fun medicationDao(): MedicationDao
    abstract fun doseLogDao(): DoseLogDao
    abstract fun careAlertDao(): CareAlertDao
    abstract fun cameraFeedDao(): CameraFeedDao
    abstract fun recipeDao(): RecipeDao
    abstract fun chatDao(): ChatDao
    abstract fun syncQueueDao(): SyncQueueDao

    companion object {
        @Volatile
        private var INSTANCE: CuidoOmaDatabase? = null

        fun getInstance(context: Context): CuidoOmaDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    CuidoOmaDatabase::class.java,
                    "cuidooma_local.db"
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                INSTANCE?.let { seedInitialData(it) }
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }

        suspend fun seedInitialData(db: CuidoOmaDatabase) {
            val meds = listOf(
                MedicationEntity(
                    id = "med_omeprazol",
                    name = "Omeprazol",
                    dosage = "20 mg (1 cápsula)",
                    route = "VO",
                    isFixed = true,
                    scheduleTimesCsv = "07:00",
                    instructions = "Tomar en ayunas 30 min antes del desayuno. Protector gástrico.",
                    warningNote = null
                ),
                MedicationEntity(
                    id = "med_lasix",
                    name = "Lasix / Furosemida",
                    dosage = "20 mg",
                    route = "VO",
                    isFixed = true,
                    scheduleTimesCsv = "07:30,19:30",
                    instructions = "Diurético de asa. Vigilar diuresis, mareos al levantarse y presión arterial.",
                    warningNote = "Controlar balance hídrico y electrolitos (antecedente de lesión renal aguda)."
                ),
                MedicationEntity(
                    id = "med_neblum",
                    name = "Neblum / Sacubitrilo-Valsartán",
                    dosage = "100 mg",
                    route = "VO",
                    isFixed = true,
                    scheduleTimesCsv = "08:00,20:00",
                    instructions = "Tratamiento base para insuficiencia cardíaca Estadio C e hipertensión.",
                    warningNote = "Verificar presión arterial antes de administrar si presenta mareo o debilidad."
                ),
                MedicationEntity(
                    id = "med_vepagli",
                    name = "Vepagli / Empagliflozina",
                    dosage = "10 mg",
                    route = "VO",
                    isFixed = true,
                    scheduleTimesCsv = "10:00",
                    instructions = "Protección cardiorrenal. Mantener hidratación adecuada según indicación médica.",
                    warningNote = null
                ),
                MedicationEntity(
                    id = "med_nifedipino",
                    name = "Nifedipino",
                    dosage = "120 mg",
                    route = "VO",
                    isFixed = true,
                    scheduleTimesCsv = "17:00",
                    instructions = "Antihipertensivo de liberación prolongada. No triturar ni partir la tableta.",
                    warningNote = "Vigilar enrojecimiento facial, edema en tobillos o descenso brusco de TA."
                ),
                MedicationEntity(
                    id = "med_atorvastatina",
                    name = "Atorvastatina",
                    dosage = "40 mg",
                    route = "VO",
                    isFixed = true,
                    scheduleTimesCsv = "17:00",
                    instructions = "Control lipídico y protección vascular cerebral/cardíaca.",
                    warningNote = null
                ),
                MedicationEntity(
                    id = "med_clortalidona",
                    name = "Clortalidona (Clortiden)",
                    dosage = "25 mg",
                    route = "VO",
                    isFixed = true,
                    scheduleTimesCsv = "17:00",
                    instructions = "Diurético tiazídico coadyuvante para control estricto de hipertensión arterial.",
                    warningNote = "Atención a trastorno hidroelectrolítico en resolución (sodio/potasio)."
                ),
                MedicationEntity(
                    id = "med_milax",
                    name = "Milax",
                    dosage = "2 medidas en 100cc agua",
                    route = "VO",
                    isFixed = false,
                    scheduleTimesCsv = "",
                    instructions = "Laxante osmótico del ciclo de egreso. Disolver completamente en 100 cc de agua.",
                    warningNote = "Registrar motivo y respuesta evacuatoria."
                ),
                MedicationEntity(
                    id = "med_traceval",
                    name = "Traceval (Acetaminofén/Tramadol)",
                    dosage = "1 tableta SOS",
                    route = "VO",
                    isFixed = false,
                    scheduleTimesCsv = "",
                    instructions = "Analgésico SOS para dolor moderado a severo. Exige motivo de administración.",
                    warningNote = "Puede causar somnolencia o mareo; vigilar riesgo de caídas."
                ),
                MedicationEntity(
                    id = "med_diclofenac",
                    name = "Diclofenac Potásico",
                    dosage = "50 mg SOS",
                    route = "VO",
                    isFixed = false,
                    scheduleTimesCsv = "",
                    instructions = "Antiinflamatorio eventual (AINE). Solo administrar bajo confirmación médica explícita.",
                    warningNote = "PRECAUCIÓN CRÍTICA: Riesgo renal (antecedente de lesión renal aguda), cardíaco (IC Estadio C) y gástrico.",
                    hasHighRiskAlert = true
                ),
                MedicationEntity(
                    id = "med_vitenol",
                    name = "Vitenol",
                    dosage = "Crema tópica",
                    route = "Tópica",
                    isFixed = false,
                    scheduleTimesCsv = "",
                    instructions = "Aplicación tópica local según indicación. Ideal para cuidado dérmico/venoso.",
                    warningNote = null
                )
            )
            db.medicationDao().upsertAll(meds)

            val cameras = listOf(
                CameraFeedEntity(
                    id = "cam_oma_phone",
                    name = "Teléfono de Oma (WebRTC)",
                    location = "Habitación Principal",
                    streamUrl = "local://patient-webrtc",
                    streamType = "WEBRTC_PATIENT",
                    status = "ONLINE",
                    audioEnabled = true,
                    bidirectionalAudio = true
                ),
                CameraFeedEntity(
                    id = "cam_room_ip",
                    name = "Cámara IP / Tailscale",
                    location = "Cama / Sala",
                    streamUrl = "http://100.64.0.15:8080/video",
                    streamType = "MJPEG_HTTP",
                    status = "OFFLINE",
                    audioEnabled = true,
                    bidirectionalAudio = false
                )
            )
            db.cameraFeedDao().upsertAll(cameras)

            val now = System.currentTimeMillis()
            val docs = listOf(
                RecipeDocumentEntity(
                    id = "doc_egreso_hcm",
                    title = "Resumen de Egreso Hospitalario",
                    issuedDate = "07/12/2026",
                    source = "Hospital Central de Maracay",
                    notes = "Paciente: Omaira del Carmen Velásquez de Silva (74 años, C.I. 5.263.456, F.N. 15/02/1952). Dirección: Santa Cruz, Calle Miranda. Emergencia: José Silva 0412-0472059. Diagnósticos: ACV hemorrágico/HSA (Hunt Hess 3, Fisher III modificada) en resolución, HTA controlada, IC crónica Estadio C Clase III, cardiopatía hipertensiva compensada, LRA superada, trastorno hidroelectrolítico en resolución, anemia normocítica superada, enfermedad venosa crónica CEAP C2.",
                    createdAtMillis = now - 1000L
                ),
                RecipeDocumentEntity(
                    id = "doc_tratamientos_oma",
                    title = "Hoja \"Tratamientos Oma\" (Horarios)",
                    issuedDate = "07/12/2026",
                    source = "Registro Familiar / Cuaderno",
                    notes = "07:00 AM Omeprazol · 07:30 AM/PM Lasix 20 mg · 08:00 AM/PM Neblum 100 mg · 10:00 AM Vepagli 10 mg · 05:00 PM Nifedipino 120 mg, Atorvastatina 40 mg, Clortalidona 25 mg. Eventuales: Milax, Traceval, Diclofenac Potásico 50 mg (precaución), Vitenol crema.",
                    createdAtMillis = now
                )
            )
            db.recipeDao().upsertAll(docs)
        }
    }
}
