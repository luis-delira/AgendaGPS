package com.luisdevlandez.agendagps.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luisdevlandez.agendagps.data.Appointment
import com.luisdevlandez.agendagps.data.SalonViewModel
import com.luisdevlandez.agendagps.data.toLocalDate
import com.luisdevlandez.agendagps.ui.SalonRoutes
import com.luisdevlandez.agendagps.ui.components.EmptyState
import com.luisdevlandez.agendagps.ui.components.GirlyBackground
import com.luisdevlandez.agendagps.ui.components.Loading
import com.luisdevlandez.agendagps.ui.components.ScreenTitle
import com.luisdevlandez.agendagps.ui.components.SwipeToDelete
import com.luisdevlandez.agendagps.ui.theme.Girly
import com.luisdevlandez.agendagps.ui.theme.girlyCard
import com.luisdevlandez.agendagps.util.Formats
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

/** Agenda: calendario del mes y las citas del día elegido. */
@Composable
fun AgendaScreen(salon: SalonViewModel, go: SalonRoutes) {
    val appointments by salon.appointments.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf(LocalDate.now()) }
    var month by rememberSaveable { mutableStateOf(YearMonth.now()) }
    val busyDays = remember(appointments) { appointments.orEmpty().map { it.date.toLocalDate() }.toSet() }
    val ofDay = appointments.orEmpty().filter { it.date.toLocalDate() == selected }

    GirlyBackground {
        Column {
            ScreenTitle("Agenda") {
                IconButton(onClick = { go.newAppointment(newAppointmentTime(selected)) }) {
                    Icon(Icons.Filled.AddCircle, "Nueva cita", tint = Girly.Pink)
                }
            }
            LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item(key = "calendario") {
                    MonthCalendar(
                        month, selected, busyDays, onMonth = { month = it },
                        onSelect = { selected = it; month = YearMonth.from(it) },
                    )
                }
                when {
                    appointments == null -> item { Loading("Cargando agenda...") }
                    ofDay.isEmpty() -> item { EmptyState(Icons.Filled.EventBusy, "Día Libre", "No tienes citas programadas para este día.") }
                    else -> items(ofDay, key = { it.id }) { appointment ->
                        SwipeToDelete(
                            "¿Eliminar esta cita?", "La cita de ${appointment.clientName} se borrará y no se podrá recuperar.",
                            onDelete = { salon.deleteAppointment(appointment.id) },
                        ) { AgendaRow(appointment) { go.appointment(appointment.id) } }
                    }
                }
            }
        }
    }
}

/** El día elegido a la hora actual, como en iOS. */
private fun newAppointmentTime(day: LocalDate): Long =
    day.atTime(LocalTime.now().withSecond(0).withNano(0)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

@Composable
private fun AgendaRow(appointment: Appointment, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().girlyCard().clickable(role = Role.Button, onClick = onClick).padding(16.dp).height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PinkBar()
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(appointment.clientName, fontWeight = FontWeight.SemiBold, color = Girly.DeepRose)
            Row {
                Text(appointment.serviceName, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = Girly.SoftText)
                Text(Formats.price(appointment.price), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = Girly.Gold)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Filled.Schedule, null, Modifier.size(14.dp), tint = Girly.Pink)
                Text(Formats.timeRange(appointment.date, appointment.validEndDate), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = Girly.Pink)
                ConfirmationLabel(appointment)
                StatusLabel(appointment)
            }
        }
    }
}

private val weekDays = listOf("D", "L", "M", "M", "J", "V", "S") // En México la semana empieza en domingo

/** Calendario mensual con un punto rosa en los días que tienen citas. */
@Composable
private fun MonthCalendar(month: YearMonth, selected: LocalDate, busyDays: Set<LocalDate>, onMonth: (YearMonth) -> Unit, onSelect: (LocalDate) -> Unit) {
    val today = LocalDate.now()
    Column(Modifier.fillMaxWidth().girlyCard().padding(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                Formats.monthTitle(month), Modifier.weight(1f).padding(start = 12.dp),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Girly.DeepRose,
            )
            if (selected != today || month != YearMonth.from(today)) TextButton(onClick = { onSelect(today) }) { Text("Hoy") }
            IconButton(onClick = { onMonth(month.minusMonths(1)) }) { Icon(Icons.Filled.ChevronLeft, "Mes anterior", tint = Girly.Pink) }
            IconButton(onClick = { onMonth(month.plusMonths(1)) }) { Icon(Icons.Filled.ChevronRight, "Mes siguiente", tint = Girly.Pink) }
        }
        Row(Modifier.clearAndSetSemantics {}) {
            weekDays.forEach {
                Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = Girly.SoftText)
            }
        }
        val blanks = month.atDay(1).dayOfWeek.value % 7
        val cells = List(blanks) { null } + (1..month.lengthOfMonth()).map(month::atDay)
        cells.chunked(7).forEach { week ->
            Row {
                week.forEach { day -> DayCell(day, day == selected, day == today, day in busyDays, Modifier.weight(1f)) { onSelect(it) } }
                repeat(7 - week.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun DayCell(day: LocalDate?, isSelected: Boolean, isToday: Boolean, isBusy: Boolean, modifier: Modifier, onSelect: (LocalDate) -> Unit) {
    if (day == null) {
        Box(modifier)
        return
    }
    Column(
        modifier.selectable(isSelected, role = Role.Button) { onSelect(day) }.padding(vertical = 2.dp)
            .clearAndSetSemantics { contentDescription = Formats.longDate(newAppointmentTime(day)) + if (isBusy) ", con citas" else "" },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape)
                .then(if (isSelected) Modifier.background(Girly.PinkGradient) else Modifier)
                .then(if (isToday && !isSelected) Modifier.border(1.5.dp, Girly.Pink, CircleShape) else Modifier),
            Alignment.Center,
        ) {
            Text(
                "${day.dayOfMonth}", fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) Color.White else if (isToday) Girly.Pink else MaterialTheme.colorScheme.onSurface,
            )
        }
        Box(Modifier.size(6.dp).then(if (isBusy) Modifier.background(Girly.Pink, CircleShape) else Modifier))
    }
}
