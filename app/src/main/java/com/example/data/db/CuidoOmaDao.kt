package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.CameraFeedEntity
import com.example.data.model.CareAlertEntity
import com.example.data.model.ChatMessageEntity
import com.example.data.model.DoseLogEntity
import com.example.data.model.MedicationEntity
import com.example.data.model.RecipeDocumentEntity
import com.example.data.model.SyncQueueEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicationDao {
    @Query("SELECT * FROM medications WHERE active = 1 ORDER BY isFixed DESC, scheduleTimesCsv ASC, name ASC")
    fun observeActive(): Flow<List<MedicationEntity>>

    @Query("SELECT * FROM medications WHERE active = 1")
    suspend fun getActiveOnce(): List<MedicationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(medication: MedicationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(medications: List<MedicationEntity>)

    @Query("UPDATE medications SET active = 0 WHERE id = :id")
    suspend fun archive(id: String)
}

@Dao
interface DoseLogDao {
    @Query("SELECT * FROM dose_logs ORDER BY administeredAtMillis DESC")
    fun observeAll(): Flow<List<DoseLogEntity>>

    @Query("SELECT * FROM dose_logs WHERE dateKey = :dateKey ORDER BY administeredAtMillis DESC")
    fun observeByDate(dateKey: String): Flow<List<DoseLogEntity>>

    @Query("SELECT * FROM dose_logs WHERE dateKey = :dateKey AND medicationId = :medId AND scheduledTime = :time LIMIT 1")
    suspend fun findScheduledDose(dateKey: String, medId: String, time: String): DoseLogEntity?

    @Query("SELECT * FROM dose_logs ORDER BY administeredAtMillis DESC LIMIT :limit")
    suspend fun getRecentOnce(limit: Int): List<DoseLogEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreDuplicate(log: DoseLogEntity): Long

    @Query("UPDATE dose_logs SET synced = 1 WHERE eventId IN (:eventIds)")
    suspend fun markSynced(eventIds: List<String>)
}

@Dao
interface CareAlertDao {
    @Query("SELECT * FROM care_alerts ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<CareAlertEntity>>

    @Query("SELECT * FROM care_alerts WHERE acknowledgedBy IS NULL ORDER BY createdAtMillis DESC")
    fun observeActive(): Flow<List<CareAlertEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreDuplicate(alert: CareAlertEntity): Long

    @Query("UPDATE care_alerts SET acknowledgedBy = :caregiverName, acknowledgedAtMillis = :ackMillis WHERE eventId = :eventId")
    suspend fun acknowledge(eventId: String, caregiverName: String, ackMillis: Long)
}

@Dao
interface CameraFeedDao {
    @Query("SELECT * FROM camera_feeds ORDER BY id ASC")
    fun observeAll(): Flow<List<CameraFeedEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(camera: CameraFeedEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(cameras: List<CameraFeedEntity>)

    @Update
    suspend fun update(camera: CameraFeedEntity)

    @Query("DELETE FROM camera_feeds WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface RecipeDao {
    @Query("SELECT * FROM recipe_documents ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<RecipeDocumentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(doc: RecipeDocumentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(docs: List<RecipeDocumentEntity>)

    @Query("DELETE FROM recipe_documents WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestampMillis ASC")
    fun observeAll(): Flow<List<ChatMessageEntity>>

    @Insert
    suspend fun insert(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()
}

@Dao
interface SyncQueueDao {
    @Query("SELECT * FROM sync_queue WHERE status = 'PENDING' ORDER BY createdAtMillis ASC")
    fun observePending(): Flow<List<SyncQueueEntity>>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE status = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM sync_queue WHERE status = 'PENDING' ORDER BY createdAtMillis ASC")
    suspend fun getPendingOnce(): List<SyncQueueEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun enqueue(item: SyncQueueEntity): Long

    @Query("UPDATE sync_queue SET status = 'SYNCED' WHERE eventId IN (:eventIds)")
    suspend fun markSynced(eventIds: List<String>)

    @Query("UPDATE sync_queue SET attempts = attempts + 1 WHERE eventId = :eventId")
    suspend fun incrementAttempts(eventId: String)
}
