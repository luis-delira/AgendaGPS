package com.luisdevlandez.agendagps.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luisdevlandez.agendagps.data.Appointment
import com.luisdevlandez.agendagps.data.Client
import com.luisdevlandez.agendagps.data.HairDiagnosis
import com.luisdevlandez.agendagps.data.SalonViewModel
import com.luisdevlandez.agendagps.data.toLocalDate
import com.luisdevlandez.agendagps.ui.SalonRoutes
import com.luisdevlandez.agendagps.ui.components.Avatar
import com.luisdevlandez.agendagps.ui.components.EmptyState
import com.luisdevlandez.agendagps.ui.components.GirlyBackground
import com.luisdevlandez.agendagps.ui.theme.Girly
import com.luisdevlandez.agendagps.ui.theme.girlyCard
import com.luisdevlandez.agendagps.util.Formats
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackBar(title: String, onBack: () -> Unit, action: @Composable () -> Unit = {}) {
    CenterAlignedTopAppBar(
        title = { Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Girly.DeepRose, maxLines = 1) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = Girly.Pink) } },
        actions = { action() },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
    )
}

/** Ficha de la clienta: datos, sellos, citas, diagnóstico capilar y fotos de los trabajos. */
@Composable
fun ClientScreen(salon: SalonViewModel, go: SalonRoutes, id: String) {
    val clients by salon.clients.collectAsStateWithLifecycle()
    val appointments by salon.appointments.collectAsStateWithLifecycle()
    val profiles by salon.photos.profiles.collectAsStateWithLifecycle()
    val client = clients?.firstOrNull { it.id == id }
    LaunchedEffect(clients, client) {
        if (clients != null && client == null) go.back() // Se borró desde otro teléfono
    }

    GirlyBackground {
        Column {
            BackBar("Detalles", go::back) {
                TextButton(onClick = { go.editClient(id) }) { Text("Editar", fontWeight = FontWeight.SemiBold) }
            }
            if (client == null) return@Column
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(16.dp, 8.dp, 16.dp, 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Avatar(profiles[salon.photoKey(id)], 130.dp, ring = 3.dp)
                Text(
                    client.name, Modifier.padding(bottom = 8.dp), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = Girly.DeepRose,
                )

                InfoRow(Icons.Filled.Phone, client.phone)
                client.email?.let { InfoRow(Icons.Filled.Email, it) }
                LoyaltyRow(client) { go.loyalty(id) }
                client.birthday?.let {
                    InfoRow(Icons.Filled.CardGiftcard, listOfNotNull(Formats.date(it), client.ageText).joinToString(" · "), if (client.isBirthdayToday) "🎂 ¡Hoy!" else null)
                }
                client.notes?.let {
                    Column(Modifier.fillMaxWidth().girlyCard(14.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Notas adicionales", fontWeight = FontWeight.SemiBold, color = Girly.Gold)
                        Text(it, color = Girly.SoftText)
                    }
                }
                AppointmentsSection(appointments.orEmpty().ofClient(id), { go.clientAppointments(id) }) { go.appointment(it) }
                DiagnosisSection(client.hairDiagnosis) { go.diagnosis(id) }
                PhotoHistorySection(salon, id) { go.photo(id, it) }
            }
        }
    }
}

/** Citas de una clienta, de la más reciente a la más antigua. */
private fun List<Appointment>.ofClient(id: String) = filter { it.clientId == id }.sortedByDescending { it.date }

@Composable
private fun InfoRow(icon: ImageVector, text: String, badge: String? = null) {
    Row(
        Modifier.fillMaxWidth().girlyCard(14.dp).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Girly.Pink)
        Text(text, Modifier.weight(1f), color = Girly.DeepRose)
        if (badge != null) Text(badge, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Girly.Pink)
    }
}

@Composable
private fun LoyaltyRow(client: Client, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().girlyCard(14.dp).clickable(role = Role.Button, onClick = onClick).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Verified, null, tint = Girly.Gold)
        Text("Sellos de fidelidad", Modifier.weight(1f), color = Girly.DeepRose)
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            for (i in 1..Client.MAX_STAMPS) {
                val filled = i <= client.stamps
                Icon(
                    if (filled) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, null,
                    Modifier.size(14.dp), tint = if (filled) Girly.Pink else Girly.LightPink,
                )
            }
        }
        Text("${client.stamps}/${Client.MAX_STAMPS}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = Girly.Gold)
    }
}

/** Tarjeta de la ficha con icono, título y una acción a la derecha. */
@Composable
fun DetailCard(icon: ImageVector, title: String, action: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().girlyCard(14.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Girly.Pink)
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Girly.DeepRose)
            action()
        }
        content()
    }
}

@Composable
private fun AppointmentsSection(appointments: List<Appointment>, onAll: () -> Unit, onOpen: (String) -> Unit) {
    DetailCard(Icons.Filled.CalendarMonth, "Citas", action = {
        if (appointments.isNotEmpty()) TextButton(onClick = onAll) { Text("Ver todas (${appointments.size})", fontWeight = FontWeight.Bold) }
    }) {
        if (appointments.isEmpty()) Text("Esta clienta aún no tiene citas.", color = Girly.SoftText)
        appointments.take(3).forEachIndexed { i, appointment ->
            if (i > 0) HorizontalDivider(color = Girly.LightPink.copy(alpha = 0.5f))
            ClientAppointmentRow(appointment) { onOpen(appointment.id) }
        }
    }
}

/** Fecha, servicio, estado, tratamientos y fórmula de una cita. */
@Composable
private fun ClientAppointmentRow(appointment: Appointment, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(appointment.serviceName, Modifier.weight(1f), fontWeight = FontWeight.Bold, color = Girly.DeepRose)
            Text(Formats.price(appointment.price), style = MaterialTheme.typography.bodyMedium, color = Girly.SoftText)
        }
        Row {
            Text("${Formats.date(appointment.date)}, ${Formats.timeRange(appointment.date, appointment.validEndDate)}", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = Girly.SoftText)
            StatusLabel(appointment)
        }
        appointment.treatments?.entries?.forEach { (title, detail) -> LabeledLine(title, detail) }
        appointment.colorFormula?.summary?.let { LabeledLine("Fórmula", it) }
    }
}

@Composable
private fun LabeledLine(title: String, detail: String) = Text(
    buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("$title: ") }
        append(detail)
    },
    style = MaterialTheme.typography.bodySmall, color = Girly.SoftText,
)

/** Todas las citas de una clienta, separadas en próximas y anteriores. */
@Composable
fun ClientAppointmentsScreen(salon: SalonViewModel, go: SalonRoutes, id: String) {
    val clients by salon.clients.collectAsStateWithLifecycle()
    val all by salon.appointments.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    // Una cita finalizada o cancelada ya no es "próxima", aunque su fecha no haya pasado
    val (upcoming, past) = all.orEmpty().ofClient(id).partition { it.date.toLocalDate() >= today && !it.isCompleted && !it.isCancelled }

    GirlyBackground {
        Column {
            BackBar("Citas de ${clients?.firstOrNull { it.id == id }?.name.orEmpty()}", go::back)
            if (all != null && upcoming.isEmpty() && past.isEmpty()) {
                EmptyState(Icons.Filled.EventBusy, "Sin citas", "Esta clienta aún no tiene citas.")
            }
            LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                group("Próximas", upcoming.reversed(), go)
                group("Anteriores", past, go)
            }
        }
    }
}

private fun LazyListScope.group(title: String, items: List<Appointment>, go: SalonRoutes) {
    if (items.isEmpty()) return
    item(key = title) {
        Text("$title (${items.size})", Modifier.padding(start = 8.dp, top = 8.dp), style = MaterialTheme.typography.titleSmall, color = Girly.SoftText)
    }
    items(items, key = { it.id }) { appointment ->
        Column(Modifier.girlyCard(14.dp)) {
            ClientAppointmentRow(appointment, Modifier.padding(16.dp, 8.dp)) { go.appointment(appointment.id) }
        }
    }
}

/** Resumen del diagnóstico capilar en la ficha. */
@Composable
private fun DiagnosisSection(diagnosis: HairDiagnosis?, onEdit: () -> Unit) {
    DetailCard(Icons.Filled.ContentCut, "Historial y diagnóstico capilar", action = {
        TextButton(onClick = onEdit) { Text(if (diagnosis == null) "Agregar" else "Editar", fontWeight = FontWeight.Bold) }
    }) {
        if (diagnosis == null) {
            Text(
                "Aún no hay diagnóstico. Registra el tipo, largo, grosor y condición de su cabello, y sus procesos químicos anteriores.",
                style = MaterialTheme.typography.bodyMedium, color = Girly.SoftText,
            )
            return@DetailCard
        }
        DiagnosisRow("Tipo de cabello", diagnosis.hairType?.label)
        DiagnosisRow("Largo", diagnosis.length?.label)
        DiagnosisRow("Grosor", diagnosis.thickness?.label)
        DiagnosisRow("Condición", diagnosis.conditions.joinToString { it.label }.ifEmpty { null })
        DiagnosisText("Tratamientos anteriores", diagnosis.previousTreatments.joinToString("\n").ifEmpty { "Ninguno" })

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Procesos químicos anteriores", style = MaterialTheme.typography.bodyMedium, color = Girly.SoftText)
            if (diagnosis.chemicalProcesses.isEmpty()) {
                Text("Ninguno registrado", style = MaterialTheme.typography.bodyMedium, color = Girly.DeepRose)
            }
            diagnosis.chemicalProcesses.forEach { ProcessLabel(it) }
        }
        DiagnosisText("Recomendaciones realizadas", diagnosis.recommendations)
        DiagnosisText("Productos que utiliza en casa", diagnosis.homeProducts)
        diagnosis.updatedAt?.let {
            Text("Actualizado el ${Formats.longDate(it)}", style = MaterialTheme.typography.bodySmall, color = Girly.SoftText)
        }
    }
}

@Composable
fun ProcessLabel(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.WaterDrop, null, Modifier.size(16.dp), tint = Girly.Pink)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Girly.DeepRose)
    }
}

@Composable
private fun DiagnosisRow(title: String, value: String?) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = Girly.SoftText)
        Text(
            value ?: "Sin registrar", Modifier.weight(1f), textAlign = TextAlign.End,
            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold,
            color = if (value == null) Girly.LightPink else Girly.DeepRose,
        )
    }
}

@Composable
private fun DiagnosisText(title: String, text: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = Girly.SoftText)
        Text(text ?: "Sin registrar", style = MaterialTheme.typography.bodyMedium, color = if (text == null) Girly.LightPink else Girly.DeepRose)
    }
}
