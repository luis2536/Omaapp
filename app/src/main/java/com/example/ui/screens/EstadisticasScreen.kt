package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.DoseLogEntity
import com.example.data.repository.CuidoOmaRepository
import com.example.ui.CuidoOmaUiState
import com.example.ui.components.StatusPill
import com.example.ui.theme.ConfirmGreen
import com.example.ui.theme.ConfirmGreenDark
import com.example.ui.theme.ConfirmGreenLight
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MedicalBlue
import com.example.ui.theme.MedicalBlueLight
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberDark
import com.example.ui.theme.WarningAmberLight

@Composable
fun EstadisticasScreen(
    uiState: CuidoOmaUiState,
    modifier: Modifier = Modifier
) {
    val stats = uiState.stats
    val totalLogged = uiState.allLogs.size

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("Estadísticas compartidas", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Métricas sincronizadas en tiempo real entre todos los cuidadores",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 2x2 KPI Grid
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatKpiCard(
                    label = "Adherencia hoy",
                    value = "${stats.dailyAdherencePct}%",
                    subtitle = "${stats.deliveredToday}/${stats.totalScheduledToday} dosis",
                    accentColor = ConfirmGreen,
                    containerColor = ConfirmGreenLight.copy(alpha = 0.6f),
                    modifier = Modifier.weight(1f)
                )
                StatKpiCard(
                    label = "Adherencia 7 días",
                    value = "${stats.weeklyAdherencePct}%",
                    subtitle = "Promedio semanal",
                    accentColor = MedicalBlue,
                    containerColor = MedicalBlueLight.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatKpiCard(
                    label = "A tiempo / Atraso",
                    value = "${stats.onTimeCount} / ${stats.lateCount}",
                    subtitle = "Regla T+15 min",
                    accentColor = WarningAmberDark,
                    containerColor = WarningAmberLight.copy(alpha = 0.65f),
                    modifier = Modifier.weight(1f)
                )
                StatKpiCard(
                    label = "Resp. promedio",
                    value = if (stats.avgAlertResponseMin > 0) "${stats.avgAlertResponseMin} min" else "—",
                    subtitle = "Alertas atendidas",
                    accentColor = MedicalBlue,
                    containerColor = Color.White,
                    borderColor = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 7-day adherence Compose Canvas chart
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.BarChart, contentDescription = null, tint = MedicalBlue, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Adherencia últimos 7 días", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(14.dp))
                    WeeklyBarChart(
                        data = stats.last7DaysPcts,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                    )
                }
            }
        }

        // Caregiver contribution table
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Groups, contentDescription = null, tint = MedicalBlue, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Entregas por cuidador", style = MaterialTheme.typography.titleMedium)
                    }
                    if (stats.caregiverCounts.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Aún no hay tomas registradas.\nRegistra una dosis en 'Hoy' para ver las métricas familiares.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        stats.caregiverCounts.forEach { (name, count) ->
                            val ratio = if (totalLogged > 0) count.toFloat() / totalLogged else 0f
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    Text(
                                        "$count (${(ratio * 100).toInt()}%)",
                                        fontFamily = JetBrainsMono,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MedicalBlue
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp),
                                    color = MedicalBlue,
                                    trackColor = MedicalBlueLight
                                )
                            }
                        }
                    }
                }
            }
        }

        // Audit history
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                Icon(Icons.Filled.History, contentDescription = null, tint = MedicalBlue, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Historial reciente (${uiState.allLogs.size})", style = MaterialTheme.typography.titleLarge)
            }
        }

        if (uiState.allLogs.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        "Sin eventos auditados todavía.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            items(items = uiState.allLogs.take(20), key = { it.eventId }) { log ->
                HistoryLogRow(log)
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun StatKpiCard(
    label: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    containerColor: Color,
    borderColor: Color = Color.Transparent,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = if (borderColor != Color.Transparent) BorderStroke(1.dp, borderColor) else null
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = accentColor)
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WeeklyBarChart(
    data: List<Pair<String, Int>>,
    modifier: Modifier = Modifier
) {
    val barColor = MedicalBlue
    val goodColor = ConfirmGreen
    val trackColor = MedicalBlueLight.copy(alpha = 0.55f)
    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val count = data.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.52f).coerceAtMost(42f)
                data.forEachIndexed { idx, (_, pct) ->
                    val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                    // Track
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(x, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                    // Filled bar
                    val barH = (size.height * (pct / 100f)).coerceAtLeast(if (pct > 0) 10f else 0f)
                    if (barH > 0f) {
                        drawRoundRect(
                            color = if (pct >= 80) goodColor else barColor,
                            topLeft = Offset(x, size.height - barH),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(12f, 12f)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            data.forEach { (day, pct) ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "$pct%",
                        fontFamily = JetBrainsMono,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = day,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryLogRow(log: DoseLogEntity) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = ConfirmGreen, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(log.medicationName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                StatusPill(
                    text = if (log.wasLate) "Atraso ${log.delayMinutes}m" else log.scheduledTime,
                    containerColor = if (log.wasLate) WarningAmberLight else ConfirmGreenLight,
                    contentColor = if (log.wasLate) WarningAmberDark else ConfirmGreenDark
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${log.caregiverName} · ${CuidoOmaRepository.formatDateTime(log.administeredAtMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (!log.evidencePhotoUri.isNullOrBlank()) {
                    Icon(Icons.Filled.Image, contentDescription = "Tiene foto de evidencia", tint = MedicalBlue, modifier = Modifier.size(16.dp))
                }
            }
            if (!log.reasonSos.isNullOrBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text("Motivo SOS: ${log.reasonSos}", style = MaterialTheme.typography.labelSmall, color = WarningAmberDark)
            }
        }
    }
}
