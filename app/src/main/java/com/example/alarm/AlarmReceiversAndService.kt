package com.example.alarm

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.R
import com.example.data.db.CuidoOmaDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val medName = intent.getStringExtra(MedicationAlarmScheduler.EXTRA_MED_NAME) ?: "Medicamento"
        val dosage = intent.getStringExtra(MedicationAlarmScheduler.EXTRA_DOSAGE) ?: ""
        val time = intent.getStringExtra(MedicationAlarmScheduler.EXTRA_TIME) ?: ""
        val stage = intent.getStringExtra(MedicationAlarmScheduler.EXTRA_STAGE) ?: "T-0"

        val (title, body, channel) = when (stage) {
            "T-10" -> Triple(
                "Aviso preventivo (10 min): $medName",
                "Preparar $medName $dosage para Oma (turno $time).",
                AlarmChannels.CHANNEL_ALARM
            )
            "T+15" -> Triple(
                "ALERTA CRÍTICA (+15 min): $medName",
                "Sin registro de entrega para Oma ($time). Verificar inmediatamente con los cuidadores.",
                AlarmChannels.CHANNEL_ALERT
            )
            else -> Triple(
                "Hora de medicamento: $medName",
                "Administrar $medName $dosage a Oma ($time). Selecciona quién la entregó para bloquear doble dosis.",
                AlarmChannels.CHANNEL_ALARM
            )
        }
        AlarmChannels.showNotification(
            context = context,
            id = (medName + time + stage).hashCode(),
            channelId = channel,
            title = title,
            body = body
        )
        AlarmSoundPlayer(context).playEscalatedTone(
            when (stage) {
                "T+15" -> "CRITICA"
                "T-0" -> "ALTA"
                else -> "MEDIA"
            }
        )
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val meds = CuidoOmaDatabase.getInstance(context).medicationDao().getActiveOnce()
                MedicationAlarmScheduler(context).scheduleAllForToday(meds)
            }
            pending.finish()
        }
    }
}

class CareMonitorService : Service() {
    override fun onCreate() {
        super.onCreate()
        AlarmChannels.ensureCreated(this)
        val notification = NotificationCompat.Builder(this, AlarmChannels.CHANNEL_MONITOR)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("CuidoOma activo")
            .setContentText("Supervisando alarmas y alertas de Oma en segundo plano.")
            .setOngoing(true)
            .build()
        startForeground(MONITOR_NOTIFICATION_ID, notification)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val MONITOR_NOTIFICATION_ID = 4201
    }
}
