package com.luisdevlandez.agendagps.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luisdevlandez.agendagps.data.Appointment
import com.luisdevlandez.agendagps.data.Client
import com.luisdevlandez.agendagps.data.MessageGroup
import com.luisdevlandez.agendagps.data.SalonViewModel
import com.luisdevlandez.agendagps.data.firstWord
import com.luisdevlandez.agendagps.data.matchingNameOrPhone
import com.luisdevlandez.agendagps.ui.SalonRoutes
import com.luisdevlandez.agendagps.ui.components.FormDivider
import com.luisdevlandez.agendagps.ui.components.FormField
import com.luisdevlandez.agendagps.ui.components.FormRow
import com.luisdevlandez.agendagps.ui.components.FormScreen
import com.luisdevlandez.agendagps.ui.components.FormSection
import com.luisdevlandez.agendagps.ui.theme.Girly
import com.luisdevlandez.agendagps.util.WhatsApp
import java.time.LocalDate
import java.time.YearMonth

/**
 * Mensajes por grupo. WhatsApp no permite que una app envíe sola: aquí se abre cada chat con el
 * mensaje escrito y se lleva la cuenta de a quién ya se le abrió.
 */
@Composable
fun MessagesScreen(salon: SalonViewModel, go: SalonRoutes, initial: MessageGroup) {
    val context = LocalContext.current
    val clients by salon.clients.collectAsStateWithLifecycle()
    val appointments by salon.appointments.collectAsStateWithLifecycle()
    var group by rememberSaveable { mutableStateOf(initial) }
    var text by rememberSaveable { mutableStateOf(initial.template) }
    var excluded by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var query by rememberSaveable { mutableStateOf("") }
    var opened by remember(group) { mutableStateOf(OpenedChats.load(context, group)) }

    val members = remember(group, clients, appointments) {
        group.members(clients.orEmpty(), appointments.orEmpty()).filter { WhatsApp.canSend(it.phone) }
    }
    val included = members.filter { it.id !in excluded }
    val pending = included.filter { it.id !in opened }
    val shown = members.matchingNameOrPhone(query)
    val allSelected = shown.none { it.id in excluded }

    fun open(client: Client) {
        if (!WhatsApp.send(context, text.replace("{nombre}", client.name.firstWord), client.phone)) return
        opened = opened + client.id
        OpenedChats.save(context, group, opened)
    }

    FormScreen(bar = { BackBar("Mensajes", go::back) }) {
        FormSection(footer = group.explanation) {
            Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MessageGroup.entries.forEach { option ->
                    GroupTab(option.title, option == group, Modifier.weight(1f)) {
                        group = option
                        text = option.template
                        excluded = emptyList()
                        query = ""
                    }
                }
            }
        }
        FormSection("Mensaje", "{nombre} se cambia por el nombre de cada clienta.") {
            FormField(text, { text = it }, "Escribe el mensaje", minLines = 3, maxLines = 8)
        }
        FormSection(footer = "Se abre WhatsApp con el mensaje listo. Pulsa enviar y vuelve aquí para la siguiente.") {
            val next = pending.firstOrNull()
            if (next != null) {
                ActionRow(
                    "Escribir a ${next.name.firstWord} (${included.size - pending.size + 1} de ${included.size})",
                    Icons.AutoMirrored.Filled.Send, bold = true, enabled = text.isNotBlank(),
                ) { open(next) }
            } else {
                FormRow {
                    Text(
                        when {
                            members.isEmpty() -> "No hay clientas con teléfono en este grupo."
                            included.isEmpty() -> "Selecciona al menos una clienta."
                            else -> "Ya abriste el chat de todas. 💖"
                        },
                        color = Girly.SoftText,
                    )
                }
            }
            if (opened.isNotEmpty()) {
                FormDivider()
                ActionRow("Empezar de nuevo", color = Girly.SoftText) {
                    opened = emptySet()
                    OpenedChats.save(context, group, opened)
                }
            }
        }
        if (members.isNotEmpty()) {
            FormSection("Clientas (${included.size} de ${members.size})") {
                FormField(query, { query = it }, "Buscar por nombre o teléfono")
                FormDivider()
                if (shown.isEmpty()) {
                    FormRow { Text("Sin resultados", color = Girly.SoftText) }
                } else {
                    ActionRow(if (allSelected) "Deseleccionar todas" else "Seleccionar todas", bold = true) {
                        val ids = shown.map { it.id }
                        excluded = if (allSelected) excluded + ids else excluded - ids.toSet()
                    }
                }
                shown.forEach { client ->
                    FormDivider()
                    val isIncluded = client.id !in excluded
                    FormRow(Modifier.toggleable(isIncluded, role = Role.Checkbox) { excluded = if (it) excluded - client.id else excluded + client.id }) {
                        Checkbox(isIncluded, onCheckedChange = null)
                        Text(client.name, Modifier.weight(1f), color = if (isIncluded) Girly.DeepRose else Girly.SoftText)
                        if (client.id in opened) Text("Chat abierto", style = MaterialTheme.typography.bodySmall, color = Girly.SoftText)
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupTab(title: String, isSelected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier.clip(shape).then(if (isSelected) Modifier.background(Girly.PinkGradient) else Modifier.background(Girly.Blush))
            .selectable(isSelected, role = Role.Tab, onClick = onClick).fillMaxWidth().padding(vertical = 12.dp),
        Alignment.Center,
    ) {
        Text(title, maxLines = 1, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = if (isSelected) Color.White else Girly.DeepRose)
    }
}

/**
 * A quién ya se le abrió el chat, guardado en el teléfono para no repetir si Android cierra la app.
 * Las cumpleañeras cuentan por mes y los demás grupos por día.
 */
private object OpenedChats {
    private fun store(context: Context) = context.getSharedPreferences("mensajes", Context.MODE_PRIVATE)
    private fun period(group: MessageGroup) = if (group == MessageGroup.BIRTHDAYS) "${YearMonth.now()}" else "${LocalDate.now()}"

    fun load(context: Context, group: MessageGroup): Set<String> = store(context).run {
        if (getString("${group.name}-periodo", null) != period(group)) emptySet() else getStringSet(group.name, null).orEmpty().toSet()
    }

    fun save(context: Context, group: MessageGroup, ids: Set<String>) = store(context).edit {
        putString("${group.name}-periodo", period(group))
        putStringSet(group.name, ids)
    }
}

/** Respuesta de la clienta. Solo en citas pendientes de hoy en adelante. */
@Composable
fun ConfirmationLabel(appointment: Appointment) {
    if (!appointment.needsConfirmation) return
    val (text, icon, color) = when {
        appointment.isConfirmed -> Triple("Confirmada", Icons.Filled.CheckCircle, Girly.Confirmed)
        appointment.wantsReschedule -> Triple("Pide reagendar", Icons.Filled.EventRepeat, Girly.Warning)
        else -> Triple("No confirmada", Icons.AutoMirrored.Filled.HelpOutline, Girly.SoftText)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(14.dp), tint = color)
        Text(text, style = MaterialTheme.typography.bodySmall, color = color)
    }
}
