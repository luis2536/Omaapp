package com.example.alarm

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.MedicationEntity
import java.util.Calendar

enum class EscalationStage(val offsetMinutes: Int, val tag: String, val label: String) {
    T_MINUS_10(-10, "T-10", "Aviso preventivo"),
    T_ZERO(0, "T-0", "Hora exacta de toma"),
    T_PLUS_15(15, "T+15", "Alerta crítica sin registro")
}

object AlarmChannels {
    const val CHANNEL_ALARM = "cuidooma_alarms"
    const val CHANNEL_ALERT = "cuidooma_alerts"
    const val CHANNEL_MONITOR = "cuidooma_monitor"

    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val alarmAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALARM, "Alarmas de Medicamentos", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Alarmas escalonadas T-10, T-0 y T+15 de CuidoOma"
                setSound(alarmSound, alarmAttrs)
                enableVibration(true)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERT, "Alertas Críticas de Oma", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Botón de ayuda, voz urgente y bloqueos de doble dosis"
                enableVibration(true)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_MONITOR, "Servicio de Monitoreo", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Mantiene activa la coordinación local de CuidoOma"
            }
        )
    }

    fun showNotification(
        context: Context,
        id: Int,
        channelId: String,
        title: String,
        body: String
    ) {
        ensureCreated(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(id, notification)
    }
}

class AlarmSoundPlayer(private val context: Context) {
    private var ringtone: Ringtone? = null

    fun playEscalatedTone(urgency: String) {
        vibrate(urgency)
        runCatching {
            val toneType = when (urgency) {
                "CRITICA" -> ToneGenerator.TONE_SUP_ERROR
                "ALTA" -> ToneGenerator.TONE_PROP_BEEP2
                else -> ToneGenerator.TONE_PROP_ACK
            }
            val tg = ToneGenerator(android.media.AudioManager.STREAM_ALARM, 90)
            tg.startTone(toneType, if (urgency == "CRITICA") 900 else 450)
        }
    }

    fun startPersistentAlarm() {
        stopPersistentAlarm()
        vibrate("CRITICA")
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ringtone = RingtoneManager.getRingtone(context, uri)?.apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    isLooping = true
                }
                play()
            }
        }
    }

    fun stopPersistentAlarm() {
        runCatching { ringtone?.stop() }
        ringtone = null
    }

    fun vibrate(urgency: String) {
        val pattern = when (urgency) {
            "CRITICA" -> longArrayOf(0, 350, 150, 350, 150, 500)
            "ALTA" -> longArrayOf(0, 250, 120, 250)
            else -> longArrayOf(0, 150)
        }
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, -1)
            }
        }
    }
}

class MedicationAlarmScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleAllForToday(medications: List<MedicationEntity>) {
        medications.filter { it.isFixed && it.active }.forEach { med ->
            med.scheduleList().forEach { time ->
                EscalationStage.entries.forEach { stage ->
                    scheduleStage(med, time, stage)
                }
            }
        }
    }

    fun scheduleSnooze(medName: String, scheduledTime: String, minutes: Int = 5) {
        val triggerAt = System.currentTimeMillis() + minutes * 60_000L
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_MED_NAME, medName)
            putExtra(EXTRA_TIME, scheduledTime)
            putExtra(EXTRA_STAGE, EscalationStage.T_ZERO.tag)
        }
        val reqCode = (medName + scheduledTime + "SNOOZE").hashCode()
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactSafe(triggerAt, pi)
    }

    private fun scheduleStage(med: MedicationEntity, timeStr: String, stage: EscalationStage) {
        val parts = timeStr.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return
        val m = parts.getOrNull(1)?.toIntOrNull() ?: return

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MINUTE, stage.offsetMinutes)
        }
        if (cal.timeInMillis <= System.currentTimeMillis()) return

        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_MED_ID, med.id)
            putExtra(EXTRA_MED_NAME, med.name)
            putExtra(EXTRA_DOSAGE, med.dosage)
            putExtra(EXTRA_TIME, timeStr)
            putExtra(EXTRA_STAGE, stage.tag)
        }
        val reqCode = ("${med.id}_${timeStr}_${stage.tag}").hashCode()
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactSafe(cal.timeInMillis, pi)
    }

    private fun scheduleExactSafe(triggerAt: Long, pi: PendingIntent) {
        runCatching {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        }
    }

    companion object {
        const val EXTRA_MED_ID = "extra_med_id"
        const val EXTRA_MED_NAME = "extra_med_name"
        const val EXTRA_DOSAGE = "extra_dosage"
        const val EXTRA_TIME = "extra_time"
        const val EXTRA_STAGE = "extra_stage"
    }
}
