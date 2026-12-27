package com.luisdevlandez.agendagps.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luisdevlandez.agendagps.data.Appointment
import com.luisdevlandez.agendagps.data.AppointmentDraft
import com.luisdevlandez.agendagps.data.Client
import com.luisdevlandez.agendagps.data.ColorFormula
import com.luisdevlandez.agendagps.data.SalonViewModel
import com.luisdevlandez.agendagps.data.SurveyAnswers
import com.luisdevlandez.agendagps.data.Treatments
import com.luisdevlandez.agendagps.data.overlapping
import com.luisdevlandez.agendagps.data.trimmedOrNull
import com.luisdevlandez.agendagps.ui.SalonRoutes
import com.luisdevlandez.agendagps.ui.components.ChoiceDialog
import com.luisdevlandez.agendagps.ui.components.ClientRow
import com.luisdevlandez.agendagps.ui.components.ConfirmDialog
import com.luisdevlandez.agendagps.ui.components.FormBar
import com.luisdevlandez.agendagps.ui.components.FormDivider
import com.luisdevlandez.agendagps.ui.components.FormField
import com.luisdevlandez.agendagps.ui.components.FormRow
import com.luisdevlandez.agendagps.ui.components.FormScreen
import com.luisdevlandez.agendagps.ui.components.FormSection
import com.luisdevlandez.agendagps.ui.components.MessageDialog
import com.luisdevlandez.agendagps.ui.components.ScheduleRows
import com.luisdevlandez.agendagps.ui.components.ToggleRow
import com.luisdevlandez.agendagps.ui.components.ValueRow
import com.luisdevlandez.agendagps.ui.theme.Girly
import com.luisdevlandez.agendagps.util.Formats
import com.luisdevlandez.agendagps.util.Reminders
import com.luisdevlandez.agendagps.util.WhatsApp
import com.luisdevlandez.agendagps.util.toPriceOrNull

private val treatmentsSaver = listSaver<Treatments, String?>(
    save = { listOf(it.dye, it.bleach, it.straightening) },
    restore = { Treatments(it[0], it[1], it[2]) },
)

private val formulaSaver = listSaver<ColorFormula, String?>(
    save = { listOf(it.brand, it.shades, it.grams, it.peroxide, it.processingTime, it.result) },
    restore = { ColorFormula(it[0], it[1], it[2], it[3], it[4], it[5]) },
)

/** Detalles de una cita ya creada: finalizar, tratamientos, fórmula de color y encuesta. */
@Composable
fun AppointmentScreen(salon: SalonViewModel, go: SalonRoutes, id: String) {
    val appointments by salon.appointments.collectAsStateWithLifecycle()
    val appointment = appointments?.firstOrNull { it.id == id }
    LaunchedEffect(appointments, appointment) {
        if (appointments != null && appointment == null) go.back() // Se borró desde otro teléfono
    }
    if (appointment != null) AppointmentContent(salon, go, appointment)
}

@Composable
private fun AppointmentContent(salon: SalonViewModel, go: SalonRoutes, appointment: Appointment) {
    val context = LocalContext.current
    val clients by salon.clients.collectAsStateWithLifecycle()
    val stamps = clients?.firstOrNull { it.id == appointment.clientId }?.stamps
    val canSend = WhatsApp.canSend(appointment.clientPhone)

    val pending = remember { Reminders.pending(context, appointment.id) }
    var before24h by rememberSaveable { mutableStateOf(pending.before24h) }
    var before30m by rememberSaveable { mutableStateOf(pending.before30m) }
    var treatments by rememberSaveable(stateSaver = treatmentsSaver) { mutableStateOf(appointment.treatments ?: Treatments()) }
    var formula by rememberSaveable(stateSaver = formulaSaver) { mutableStateOf(appointment.colorFormula ?: ColorFormula()) }
    var finishing by remember { mutableStateOf(false) }
    var cancelling by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }
    var surveyError by remember { mutableStateOf<String?>(null) }

    val finish = {
        salon.setCompleted(appointment.id, true)
        // Sus recordatorios se cancelan: que "Guardar" no los vuelva a programar
        before24h = false
        before30m = false
    }
    val sendSurvey = {
        sending = true
        salon.prepareSurvey(
            appointment.id,
            onLink = { sending = false; WhatsApp.send(context, WhatsApp.surveyMessage(appointment, it), appointment.clientPhone) },
            onError = { sending = false; surveyError = it },
        )
    }

    FormScreen(bar = {
        FormBar(
            appointment.clientName, onCancel = go::back,
            subtitle = "${appointment.serviceName} · ${Formats.shortDateTime(appointment.date)}",
        ) {
            if (appointment.isCompleted) {
                salon.saveServiceRecord(appointment.id, treatments, formula)
            } else if (!appointment.isCancelled) {
                salon.setReminders(appointment.id, before24h, before30m)
            }
            go.back()
        }
    }) {
        if (appointment.needsConfirmation) {
            FormSection {
                ActionRow(
                    "Pedir confirmación por WhatsApp", Icons.AutoMirrored.Filled.Chat, color = Color.White, busy = confirming,
                    enabled = canSend && !confirming && appointment.date > System.currentTimeMillis(),
                    modifier = Modifier.background(Girly.WhatsApp),
                ) {
                    confirming = true
                    salon.prepareConfirmation(
                        appointment.id,
                        onLink = { confirming = false; WhatsApp.send(context, WhatsApp.confirmationMessage(appointment, it), appointment.clientPhone) },
                        onError = { confirming = false; surveyError = it },
                    )
                }
                FormRow {
                    Text("Asistencia", Modifier.weight(1f))
                    ConfirmationLabel(appointment)
                }
            }
        }

        FormSection("Servicio") {
            if (appointment.isCompleted) {
                FormRow {
                    Icon(Icons.Filled.Verified, null, tint = Girly.DeepRose)
                    Text("Servicio finalizado", color = Girly.DeepRose)
                }
                if (stamps != null) {
                    FormDivider()
                    ValueRow("Tarjeta de fidelidad", if (stamps >= Client.MAX_STAMPS) "Completa 🎁" else "$stamps de ${Client.MAX_STAMPS} sellos")
                }
                FormDivider()
                ActionRow("Volver a marcar como pendiente", color = Girly.SoftText) { salon.setCompleted(appointment.id, false) }
            } else if (appointment.isCancelled) {
                FormRow { Text("Cita cancelada", color = Girly.Danger) }
                FormDivider()
                ActionRow("Volver a marcar como pendiente", color = Girly.SoftText) { salon.setCancelled(appointment.id, false) }
            } else {
                ActionRow("Finalizar servicio", Icons.Filled.Verified, bold = true) { finishing = true }
            }
        }

        if (!appointment.isCompleted && !appointment.isCancelled) {
            FormSection("Notificaciones de la App") {
                ToggleRow("Avisarme 24 horas antes", before24h) { before24h = it }
                FormDivider()
                ToggleRow("Avisarme 30 min antes", before30m) { before30m = it }
            }
        }

        FormSection(footer = "Clienta, servicio, precio, fecha y notas.") {
            ActionRow("Editar datos de la cita", Icons.Filled.Edit, color = Girly.SoftText) { go.editAppointment(appointment.id) }
        }

        if (appointment.isCompleted) {
            FormSection("Tratamientos utilizados", "Escribe lo que se aplicó y toca Guardar. Deja vacío lo que no se haya hecho.") {
                DetailField("Tinte", "Qué se aplicó", treatments.dye) { treatments = treatments.copy(dye = it) }
                FormDivider()
                DetailField("Decoloración", "Qué se aplicó", treatments.bleach) { treatments = treatments.copy(bleach = it) }
                FormDivider()
                DetailField("Alisado", "Qué se aplicó", treatments.straightening) { treatments = treatments.copy(straightening = it) }
            }

            FormSection("Fórmulas de colorimetría", "Toca Guardar para conservar la fórmula en esta cita.") {
                DetailField("Marca utilizada", "Marca del tinte", formula.brand) { formula = formula.copy(brand = it) }
                FormDivider()
                DetailField("Tonos y numeraciones", "P. ej. 7.1 + 8.0", formula.shades) { formula = formula.copy(shades = it) }
                FormDivider()
                DetailField("Gramos utilizados", "P. ej. 30 g + 15 g", formula.grams) { formula = formula.copy(grams = it) }
                FormDivider()
                DetailField("Peróxido y volumen", "P. ej. 60 ml de 20 vol", formula.peroxide) { formula = formula.copy(peroxide = it) }
                FormDivider()
                DetailField("Tiempo de pose", "P. ej. 35 min", formula.processingTime) { formula = formula.copy(processingTime = it) }
                FormDivider()
                DetailField("Resultado obtenido", "Cómo quedó el color", formula.result) { formula = formula.copy(result = it) }
            }

            SurveySection(salon, appointment, canSend, sending, sendSurvey)
        }
    }

    if (finishing) {
        val isCardFull = (stamps ?: 0) >= Client.MAX_STAMPS
        ChoiceDialog(
            "¿Finalizar este servicio?",
            when {
                stamps == null -> "La cita quedará marcada como finalizada."
                isCardFull -> "Su tarjeta de fidelidad ya está completa. Canjea el premio antes de finalizar para que esta cita sume un sello."
                else -> "Se sumará un sello a su tarjeta de fidelidad."
            },
            onDismiss = { finishing = false },
            choices = buildList {
                if (canSend) add("Finalizar y enviar encuesta" to { finish(); sendSurvey() })
                add("Solo finalizar" to finish)
                add("Cancelar cita" to { cancelling = true })
            },
            cancelLabel = "Volver",
        )
    }
    if (cancelling) {
        ConfirmDialog(
            "¿Cancelar esta cita?", "Quedará como cancelada y se quitarán sus recordatorios. La clienta no recibe ningún aviso.",
            "Cancelar cita", onDismiss = { cancelling = false }, dismissLabel = "Volver",
        ) {
            salon.setCancelled(appointment.id, true)
            before24h = false
            before30m = false
        }
    }
    surveyError?.let { MessageDialog("No se pudo preparar el enlace", it) { surveyError = null } }
}

@Composable
private fun SurveySection(salon: SalonViewModel, appointment: Appointment, canSend: Boolean, sending: Boolean, onSend: () -> Unit) {
    val surveys by salon.surveys.collectAsStateWithLifecycle()
    val answers = surveys.firstOrNull { it.id == appointment.surveyId }?.answers

    FormSection("Encuesta", if (!canSend && answers == null) "Agrega el teléfono de la clienta para poder enviarle la encuesta." else null) {
        if (answers == null) {
            ActionRow(
                if (appointment.surveyId == null) "Enviar encuesta por WhatsApp" else "Reenviar encuesta",
                Icons.AutoMirrored.Filled.Send, enabled = canSend && !sending, busy = sending, onClick = onSend,
            )
            return@FormSection
        }
        ValueRow("Atención", "${SurveyAnswers.face(answers.attention)} ${answers.attention} de 5")
        answers.result?.let { FormDivider(); ValueRow("Resultado", it.title) }
        answers.comfort?.let { FormDivider(); ValueRow("Durante la cita", it.title) }
        answers.liked?.let { FormDivider(); Comment("Lo que más le gustó", it) }
        answers.toImprove?.let { FormDivider(); Comment("Le gustaría que mejorara", it) }
    }
}

@Composable
private fun Comment(title: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(16.dp, 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Girly.SoftText)
    }
}

@Composable
private fun DetailField(label: String, placeholder: String, value: String?, onChange: (String) -> Unit) =
    FormField(value.orEmpty(), onChange, placeholder, label = label, maxLines = 6)

/** Fila de formulario que actúa como botón. */
@Composable
fun ActionRow(
    text: String, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, color: Color = Girly.Pink,
    bold: Boolean = false, enabled: Boolean = true, busy: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    FormRow(modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick).alpha(if (enabled || busy) 1f else 0.5f)) {
        if (icon != null) Icon(icon, null, tint = color)
        Text(text, Modifier.weight(1f), color = color, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
    }
}

// MARK: Crear una cita y editar sus datos

@Composable
fun NewAppointmentScreen(salon: SalonViewModel, go: SalonRoutes, date: Long?) {
    var before24h by rememberSaveable { mutableStateOf(true) }
    var before30m by rememberSaveable { mutableStateOf(true) }
    AppointmentForm(
        salon, go, "Nueva cita", appointment = null,
        initial = (date ?: System.currentTimeMillis()).let { AppointmentDraft("", "", 0.0, it, it + Appointment.DEFAULT_DURATION, null) },
        onSave = { salon.addAppointment(it, before24h, before30m) },
    ) {
        FormSection("Recordatorios para ti") {
            ToggleRow("Avisarme 24 horas antes", before24h) { before24h = it }
            FormDivider()
            ToggleRow("Avisarme 30 min antes", before30m) { before30m = it }
        }
    }
}

@Composable
fun AppointmentDataScreen(salon: SalonViewModel, go: SalonRoutes, id: String) {
    val appointments by salon.appointments.collectAsStateWithLifecycle()
    val appointment = appointments?.firstOrNull { it.id == id } ?: return
    AppointmentForm(
        salon, go, "Datos de la cita", appointment,
        initial = appointment.run { AppointmentDraft(clientId, serviceName, price, date, endDate ?: (date + Appointment.DEFAULT_DURATION), notes) },
        onSave = { salon.updateAppointmentData(id, it) },
    )
}

@Composable
private fun AppointmentForm(
    salon: SalonViewModel, go: SalonRoutes, title: String, appointment: Appointment?, initial: AppointmentDraft,
    onSave: (AppointmentDraft) -> Unit, extra: @Composable () -> Unit = {},
) {
    val clients by salon.clients.collectAsStateWithLifecycle()
    var clientId by rememberSaveable { mutableStateOf(initial.clientId) }
    var service by rememberSaveable { mutableStateOf(initial.serviceName) }
    var price by rememberSaveable { mutableStateOf(if (appointment == null) "" else "%.2f".format(java.util.Locale.US, initial.price).removeSuffix(".00")) }
    var date by rememberSaveable { mutableStateOf(initial.date) }
    var endDate by rememberSaveable { mutableStateOf(initial.endDate) }
    var notes by rememberSaveable { mutableStateOf(initial.notes.orEmpty()) }

    val validPrice = price.toPriceOrNull()
    val valid = clientId.isNotEmpty() && service.isNotBlank() && validPrice != null && endDate > date
    var conflict by remember { mutableStateOf<Appointment?>(null) }

    val save = {
        onSave(AppointmentDraft(clientId, service.trim(), validPrice ?: 0.0, date, endDate, notes.trimmedOrNull()))
        go.back()
    }

    FormScreen(bar = {
        FormBar(title, onCancel = go::back, saveEnabled = valid) {
            // Si no cambió el horario, no tiene sentido volver a avisar
            val changed = appointment == null || date != appointment.date || endDate != appointment.endDate
            conflict = if (changed) salon.appointments.value.orEmpty().overlapping(date, endDate, appointment?.id) else null
            if (conflict == null) save()
        }
    }) {
        FormSection("Clienta") {
            when {
                clients == null -> FormRow { Text("Cargando clientas...", color = Girly.SoftText) }
                clients!!.isEmpty() -> FormRow { Text("Por favor, agrega clientas primero.", color = Girly.Danger) }
                else -> ClientRow(clients!!, clientId) { clientId = it }
            }
        }
        FormSection("Detalles del servicio") {
            FormField(service, { service = it }, "Servicio (p. ej. corte, tinte)")
            FormDivider()
            FormField(price, { price = it }, "Precio", keyboard = KeyboardType.Decimal, prefix = "$")
            FormDivider()
            ScheduleRows(date, endDate) { start, end -> date = start; endDate = end }
        }
        extra()
        FormSection("Notas") {
            FormField(notes, { notes = it }, "Notas (opcional)", minLines = 3, maxLines = 8)
        }
    }
    conflict?.let { other ->
        ChoiceDialog(
            "Se empalma con otra cita",
            "${other.clientName} tiene ${other.serviceName}: ${Formats.timeRange(other.date, other.validEndDate)}",
            onDismiss = { conflict = null },
            choices = listOf("Guardar de todas formas" to save),
            cancelLabel = "Cambiar horario",
        )
    }
}
