package com.example

import android.app.Application
import com.example.alarm.AlarmChannels
import com.example.alarm.AlarmSoundPlayer
import com.example.alarm.MedicationAlarmScheduler
import com.example.data.db.CuidoOmaDatabase
import com.example.data.prefs.PreferencesManager
import com.example.data.repository.CuidoOmaRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CuidoOmaApplication : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: CuidoOmaDatabase
        private set
    lateinit var repository: CuidoOmaRepository
        private set
    lateinit var preferences: PreferencesManager
        private set
    lateinit var alarmScheduler: MedicationAlarmScheduler
        private set
    lateinit var soundPlayer: AlarmSoundPlayer
        private set

    override fun onCreate() {
        super.onCreate()
        AlarmChannels.ensureCreated(this)
        database = CuidoOmaDatabase.getInstance(this)
        repository = CuidoOmaRepository(database)
        preferences = PreferencesManager(this)
        alarmScheduler = MedicationAlarmScheduler(this)
        soundPlayer = AlarmSoundPlayer(this)

        applicationScope.launch {
            val meds = database.medicationDao().getActiveOnce()
            if (meds.isEmpty()) {
                CuidoOmaDatabase.seedInitialData(database)
            }
            alarmScheduler.scheduleAllForToday(database.medicationDao().getActiveOnce())
        }
    }
}
