package com.luisdevlandez.agendagps.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Reviews
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luisdevlandez.agendagps.data.SalonViewModel
import com.luisdevlandez.agendagps.data.Survey
import com.luisdevlandez.agendagps.data.SurveyAnswers
import com.luisdevlandez.agendagps.ui.SalonRoutes
import com.luisdevlandez.agendagps.ui.components.EmptyState
import com.luisdevlandez.agendagps.ui.components.GirlyBackground
import com.luisdevlandez.agendagps.ui.components.SwipeToDelete
import com.luisdevlandez.agendagps.ui.theme.Girly
import com.luisdevlandez.agendagps.ui.theme.girlyCard
import com.luisdevlandez.agendagps.util.Formats

/** Encuestas enviadas: quién respondió, quién falta, y borrarlas deslizando. */
@Composable
fun SurveysScreen(salon: SalonViewModel, go: SalonRoutes) {
    val surveys by salon.surveys.collectAsStateWithLifecycle()
    val appointments by salon.appointments.collectAsStateWithLifecycle()
    val (answered, pending) = surveys.sortedByDescending { it.answeredAt ?: it.createdAt ?: Long.MAX_VALUE }.partition { it.isAnswered }

    GirlyBackground {
        Column {
            BackBar("Encuestas", go::back)
            if (surveys.isEmpty()) EmptyState(Icons.Filled.Reviews, "Sin encuestas", "Aún no has enviado ninguna.")
            LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Respondidas" to answered, "Pendientes" to pending).filter { it.second.isNotEmpty() }.forEach { (title, group) ->
                    item(key = title) {
                        Text("$title (${group.size})", Modifier.padding(start = 8.dp, top = 8.dp), style = MaterialTheme.typography.titleSmall, color = Girly.SoftText)
                    }
                    items(group, key = { it.id }) { survey ->
                        SwipeToDelete(
                            "¿Eliminar esta encuesta?", "Dejará de contar en las gráficas y su enlace ya no funcionará.",
                            onDelete = { salon.deleteSurvey(survey.id) }, corner = 14.dp,
                        ) {
                            // El nombre completo sale de la cita; si se borró, queda el de pila
                            SurveyRow(survey, appointments?.firstOrNull { it.surveyId == survey.id }?.clientName ?: survey.firstName)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SurveyRow(survey: Survey, client: String) {
    val small = MaterialTheme.typography.bodySmall
    Column(Modifier.fillMaxWidth().girlyCard(14.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            Text(client, Modifier.weight(1f), fontWeight = FontWeight.Bold, color = Girly.DeepRose)
            Text(if (survey.isAnswered) "Respondida" else "Pendiente", style = small, color = if (survey.isAnswered) Girly.Confirmed else Girly.SoftText)
        }
        Row {
            Text(survey.serviceName, Modifier.weight(1f), style = small, color = Girly.SoftText)
            (survey.answeredAt ?: survey.createdAt)?.let { Text(Formats.date(it), style = small, color = Girly.SoftText) }
        }
        survey.answers?.let {
            Text(listOfNotNull(SurveyAnswers.face(it.attention), it.result?.title).joinToString(" "), style = small, color = Girly.SoftText)
        }
    }
}
