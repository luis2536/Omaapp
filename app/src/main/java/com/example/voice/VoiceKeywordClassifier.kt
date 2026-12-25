package com.example.voice

import java.text.Normalizer

data class VoiceAlertClassification(
    val urgency: String, // CRITICA, ALTA, MEDIA, INFO
    val label: String,
    val detectedKeywords: List<String>
)

object VoiceKeywordClassifier {
    private val criticalKeywords = listOf(
        "ayuda", "auxilio", "socorro", "dolor", "pecho", "aire",
        "ahogo", "ahogar", "respira", "cai", "caida", "sangre",
        "desmayo", "cabeza", "emergencia", "urgente", "fuerte"
    )
    private val highKeywords = listOf(
        "mareo", "mareada", "vueltas", "vomito", "nausea", "bano",
        "orinar", "fiebre", "presion", "corazon", "mal", "temblor"
    )
    private val mediumKeywords = listOf(
        "agua", "sed", "comida", "hambre", "visita", "frio",
        "calor", "pastilla", "medicina", "cobija", "luz", "david", "jose", "angibel"
    )

    fun classify(rawTranscript: String): VoiceAlertClassification {
        val norm = normalize(rawTranscript)
        val crit = criticalKeywords.filter { norm.contains(it) }
        val high = highKeywords.filter { norm.contains(it) }
        val med = mediumKeywords.filter { norm.contains(it) }

        return when {
            crit.isNotEmpty() -> VoiceAlertClassification(
                urgency = "CRITICA",
                label = "Urgencia Crítica detectada",
                detectedKeywords = crit
            )
            high.isNotEmpty() -> VoiceAlertClassification(
                urgency = "ALTA",
                label = "Alerta de Atención Prioritaria",
                detectedKeywords = high
            )
            med.isNotEmpty() -> VoiceAlertClassification(
                urgency = "MEDIA",
                label = "Solicitud de Cuidado / Confort",
                detectedKeywords = med
            )
            else -> VoiceAlertClassification(
                urgency = "INFO",
                label = "Mensaje de voz recibido",
                detectedKeywords = emptyList()
            )
        }
    }

    private fun normalize(text: String): String {
        val stripped = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        return Regex("\\p{InCombiningDiacriticalMarks}+").replace(stripped, "")
    }
}
