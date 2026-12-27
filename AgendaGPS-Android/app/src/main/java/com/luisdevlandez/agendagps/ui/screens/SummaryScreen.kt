package com.luisdevlandez.agendagps.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luisdevlandez.agendagps.data.Appointment
import com.luisdevlandez.agendagps.data.SalonViewModel
import com.luisdevlandez.agendagps.data.toLocalDate
import com.luisdevlandez.agendagps.ui.SalonRoutes
import com.luisdevlandez.agendagps.ui.components.EmptyState
import com.luisdevlandez.agendagps.ui.components.GirlyBackground
import com.luisdevlandez.agendagps.ui.components.Loading
import com.luisdevlandez.agendagps.ui.components.ScreenTitle
import com.luisdevlandez.agendagps.ui.components.SectionHeader
import com.luisdevlandez.agendagps.ui.theme.Girly
import com.luisdevlandez.agendagps.ui.theme.girlyCard
import com.luisdevlandez.agendagps.util.Formats
import java.time.LocalDate

/** Resumen: ganancias de hoy, citas de hoy y mañana, y resultados de las encuestas. */
@Composable
fun SummaryScreen(salon: SalonViewModel, go: SalonRoutes) {
    val appointments by salon.appointments.collectAsStateWithLifecycle()
    val surveys by salon.surveys.collectAsStateWithLifecycle()
    val surveysError by salon.surveysError.collectAsStateWithLifecycle()

    val today = LocalDate.now()
    val todays = appointments.orEmpty().filter { it.date.toLocalDate() == today }
    val tomorrows = appointments.orEmpty().filter { it.date.toLocalDate() == today.plusDays(1) }

    GirlyBackground {
        Column {
            ScreenTitle("Resumen") {
                IconButton(onClick = salon::signOut) {
                    Icon(Icons.AutoMirrored.Filled.Logout, "Cerrar sesión", tint = Girly.Pink)
                }
            }
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Earnings(todays.filter { !it.isCancelled }.sumOf { it.price })

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader("Citas de Hoy", todays.size, Icons.Filled.Favorite)
                    when {
                        appointments == null -> Loading("Cargando citas...")
                        todays.isEmpty() -> EmptyState(Icons.Filled.Bedtime, "Día Libre", "No tienes citas programadas para hoy.")
                        else -> todays.forEach { SummaryAppointment(it) { go.appointment(it.id) } }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader("Mañana", tomorrows.size, Icons.Filled.CalendarMonth)
                    if (tomorrows.isEmpty()) {
                        Text("No hay citas agendadas para mañana.", Modifier.fillMaxWidth().padding(16.dp), color = Girly.SoftText, textAlign = TextAlign.Center)
                    } else {
                        tomorrows.forEach { SummaryAppointment(it) { go.appointment(it.id) } }
                    }
                }

                SurveyResults(surveys, surveysError, salon::fetchSurveys, go::surveys)
            }
        }
    }
}

@Composable
private fun Earnings(total: Double) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().shadow(10.dp, shape, spotColor = Girly.Pink)
            .background(Color.White, shape).background(Girly.GlamGradient, shape)
            .border(1.5.dp, Girly.GoldGradient, shape).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.AutoAwesome, null, tint = Color.White)
            Text("GANANCIAS ESTIMADAS HOY", color = Color.White, style = MaterialTheme.typography.titleSmall)
        }
        Text(Formats.price(total), color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Cita con barra rosa, clienta, servicio, hora y precio. */
@Composable
private fun SummaryAppointment(appointment: Appointment, onClick: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().girlyCard()
            .clickable(role = Role.Button, onClick = onClick).padding(16.dp).height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        PinkBar()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(appointment.clientName, fontWeight = FontWeight.SemiBold, color = Girly.DeepRose)
            Text(appointment.serviceName, style = MaterialTheme.typography.bodyMedium, color = Girly.SoftText)
            ConfirmationLabel(appointment)
            if (appointment.isCancelled) StatusLabel(appointment)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(Formats.time(appointment.date), fontWeight = FontWeight.SemiBold, color = Girly.Pink)
            appointment.validEndDate?.let {
                Text("a ${Formats.time(it)}", style = MaterialTheme.typography.bodySmall, color = Girly.SoftText)
            }
            Text(Formats.price(appointment.price), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = Girly.Gold)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = Girly.LightPink)
    }
}

@Composable
fun PinkBar() = Box(Modifier.width(5.dp).fillMaxHeight().background(Girly.PinkGradient, RoundedCornerShape(4.dp)))

/** Etiqueta de estado de una cita terminada o cancelada. */
@Composable
fun StatusLabel(appointment: Appointment) {
    if (appointment.isCompleted) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Verified, null, Modifier.height(14.dp), tint = Girly.DeepRose)
            Text("Finalizada", style = MaterialTheme.typography.bodySmall, color = Girly.DeepRose)
        }
    } else if (appointment.isCancelled) {
        Text("Cancelada", style = MaterialTheme.typography.bodySmall, color = Girly.Danger)
    } else {
        Spacer(Modifier)
    }
}
