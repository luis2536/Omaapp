package com.example.sync

import com.example.data.model.SyncQueueEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class SyncOutcome(
    val success: Boolean,
    val syncedIds: List<String>,
    val message: String
)

class LocalSyncClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun pushPendingEvents(
        serverBaseUrl: String,
        items: List<SyncQueueEntity>
    ): SyncOutcome = withContext(Dispatchers.IO) {
        if (items.isEmpty()) {
            return@withContext SyncOutcome(true, emptyList(), "Todo está sincronizado localmente.")
        }
        val cleanUrl = serverBaseUrl.trim().trimEnd('/')
        if (cleanUrl.isBlank()) {
            return@withContext SyncOutcome(false, emptyList(), "Configura la URL/IP del Host (Portal Sky o Tailscale).")
        }
        runCatching {
            val eventsArray = JSONArray()
            items.forEach { item ->
                eventsArray.put(
                    JSONObject()
                        .put("event_id", item.eventId)
                        .put("entity_type", item.entityType)
                        .put("created_at", item.createdAtMillis)
                        .put("payload", JSONObject(item.payloadJson))
                )
            }
            val body = JSONObject().put("events", eventsArray).toString()
            val req = Request.Builder()
                .url("$cleanUrl/api/sync/events")
                .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(req).execute().use { res ->
                if (res.isSuccessful) {
                    SyncOutcome(
                        success = true,
                        syncedIds = items.map { it.eventId },
                        message = "Sincronizados ${items.size} evento(s) con $cleanUrl"
                    )
                } else {
                    SyncOutcome(
                        success = false,
                        syncedIds = emptyList(),
                        message = "Host respondió HTTP ${res.code}. Los datos siguen protegidos en cola local."
                    )
                }
            }
        }.getOrElse { ex ->
            SyncOutcome(
                success = false,
                syncedIds = emptyList(),
                message = "Sin conexión con $cleanUrl (modo Local-First activo): ${ex.localizedMessage ?: "timeout"}"
            )
        }
    }
}
