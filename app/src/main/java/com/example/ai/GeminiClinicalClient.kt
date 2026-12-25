package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

class GeminiClinicalClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun askGemini(
        context: Context,
        apiKey: String,
        systemContext: String,
        userPrompt: String,
        imageUri: Uri? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Configura tu Gemini API Key en la pestaña Ajustes y Récipes para consultar al Médico IA.")
            )
        }

        runCatching {
            val partsArray = JSONArray().apply {
                put(JSONObject().put("text", userPrompt.ifBlank { "Analiza esta imagen médica, récipe o caja de medicamento para Oma." }))
                if (imageUri != null) {
                    val b64 = encodeImageToBase64Jpeg(context, imageUri)
                    if (b64 != null) {
                        put(
                            JSONObject().put(
                                "inline_data",
                                JSONObject()
                                    .put("mime_type", "image/jpeg")
                                    .put("data", b64)
                            )
                        )
                    }
                }
            }

            val bodyJson = JSONObject().apply {
                put(
                    "system_instruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemContext)))
                )
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", partsArray)
                    )
                )
                put(
                    "generationConfig",
                    JSONObject()
                        .put("temperature", 0.3)
                        .put("maxOutputTokens", 1200)
                )
            }

            val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${apiKey.trim()}"
            val request = Request.Builder()
                .url(url)
                .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errorMsg = runCatching {
                        JSONObject(raw).getJSONObject("error").getString("message")
                    }.getOrDefault("Error HTTP ${response.code} al consultar Gemini.")
                    throw IllegalStateException(errorMsg)
                }
                val json = JSONObject(raw)
                val candidates = json.optJSONArray("candidates")
                    ?: throw IllegalStateException("La respuesta no contiene sugerencias clínicas.")
                val text = candidates.getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")
                text.trim()
            }
        }
    }

    private fun encodeImageToBase64Jpeg(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val original = BitmapFactory.decodeStream(stream) ?: return null
                val maxDim = 1024
                val scale = minOf(1f, maxDim.toFloat() / maxOf(original.width, original.height))
                val targetW = (original.width * scale).toInt().coerceAtLeast(1)
                val targetH = (original.height * scale).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(original, targetW, targetH, true)
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
                Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            }
        }.getOrNull()
    }
}
