package com.luisdevlandez.agendagps.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luisdevlandez.agendagps.data.Client
import com.luisdevlandez.agendagps.data.ClientDraft
import com.luisdevlandez.agendagps.data.MessageGroup
import com.luisdevlandez.agendagps.data.SalonViewModel
import com.luisdevlandez.agendagps.data.matchingNameOrPhone
import com.luisdevlandez.agendagps.data.trimmedOrNull
import com.luisdevlandez.agendagps.ui.SalonRoutes
import com.luisdevlandez.agendagps.ui.components.Avatar
import com.luisdevlandez.agendagps.ui.components.DateRow
import com.luisdevlandez.agendagps.ui.components.EmptyState
import com.luisdevlandez.agendagps.ui.components.FormBar
import com.luisdevlandez.agendagps.ui.components.FormDivider
import com.luisdevlandez.agendagps.ui.components.FormField
import com.luisdevlandez.agendagps.ui.components.FormScreen
import com.luisdevlandez.agendagps.ui.components.FormSection
import com.luisdevlandez.agendagps.ui.components.GirlyBackground
import com.luisdevlandez.agendagps.ui.components.Loading
import com.luisdevlandez.agendagps.ui.components.MessageDialog
import com.luisdevlandez.agendagps.ui.components.ScreenTitle
import com.luisdevlandez.agendagps.ui.components.SwipeToDelete
import com.luisdevlandez.agendagps.ui.components.ToggleRow
import com.luisdevlandez.agendagps.ui.theme.Girly
import com.luisdevlandez.agendagps.ui.theme.girlyCard
import com.luisdevlandez.agendagps.util.Formats
import kotlinx.coroutines.launch

/** Lista de clientas en orden alfabético, con buscador. */
@Composable
fun ClientsScreen(salon: SalonViewModel, go: SalonRoutes) {
    val clients by salon.clients.collectAsStateWithLifecycle()
    val profiles by salon.photos.profiles.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(clients, query) { clients.orEmpty().matchingNameOrPhone(query) }

    GirlyBackground {
        Column {
            ScreenTitle("Clientas") {
                IconButton(onClick = { go.messages(MessageGroup.ALL) }) { Icon(Icons.Filled.Email, "Mensajes por grupo", tint = Girly.Pink) }
                IconButton(onClick = go::newClient) { Icon(Icons.Filled.AddCircle, "Nueva clienta", tint = Girly.Pink) }
            }
            if (!clients.isNullOrEmpty()) SearchField(query) { query = it }

            when {
                clients == null -> Loading("Cargando clientas...")
                clients!!.isEmpty() -> EmptyState(Icons.Filled.PersonAdd, "Sin Clientas", "Aún no has agregado ninguna clienta.")
                shown.isEmpty() -> EmptyState(Icons.Filled.SearchOff, "Sin resultados", "Ninguna clienta coincide con “${query.trim()}”.")
                else -> LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(shown, key = { it.id }) { client ->
                        SwipeToDelete(
                            "¿Eliminar a ${client.name}?", "Se borrarán sus datos y sus fotos de este teléfono. No se podrán recuperar.",
                            onDelete = { salon.deleteClient(client.id) },
                        ) {
                            ClientCard(client, profiles[salon.photoKey(client.id)], { go.client(client.id) }, { go.loyalty(client.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        query, onChange, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        placeholder = { Text("Buscar por nombre o teléfono", color = Girly.SoftText) },
        leadingIcon = { Icon(Icons.Filled.Search, null, tint = Girly.SoftText) },
        trailingIcon = {
            if (query.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Filled.Close, "Borrar búsqueda", tint = Girly.SoftText) }
        },
        singleLine = true, shape = CircleShape,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, autoCorrectEnabled = false),
        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White),
    )
}

@Composable
private fun ClientCard(client: Client, photo: String?, onOpen: () -> Unit, onLoyalty: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().girlyCard().clickable(role = Role.Button, onClick = onOpen).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(photo, 55.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(client.name, fontWeight = FontWeight.SemiBold, color = Girly.DeepRose)
            Text(client.phone, style = MaterialTheme.typography.bodyMedium, color = Girly.SoftText)
            client.birthday?.let {
                if (client.isBirthdayToday) {
                    Text(listOfNotNull("🎂 ¡Hoy!", client.ageText).joinToString(" · "), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Girly.Pink)
                } else {
                    Text(listOfNotNull("🎁 ${Formats.date(it)}", client.ageText).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Girly.SoftText)
                }
            }
        }
        // Sellos de su tarjeta; al tocarlos se abre la tarjeta de fidelidad
        Row(
            Modifier.clip(CircleShape).background(Girly.Blush).border(1.dp, Girly.GoldGradient, CircleShape)
                .clickable(role = Role.Button, onClickLabel = "abrir tarjeta de fidelidad", onClick = onLoyalty)
                .semantics { contentDescription = "${client.stamps} de ${Client.MAX_STAMPS} sellos" }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Verified, null, Modifier.size(14.dp), tint = Girly.Gold)
            Text("${client.stamps}/${Client.MAX_STAMPS}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Girly.Gold)
        }
        Icon(Icons.Filled.ChevronRight, null, Modifier.size(18.dp), tint = Girly.LightPink)
    }
}

/** Nueva clienta, o editar una que ya existe. */
@Composable
fun ClientFormScreen(salon: SalonViewModel, go: SalonRoutes, clientId: String?) {
    val clients by salon.clients.collectAsStateWithLifecycle()
    val client = clients?.firstOrNull { it.id == clientId }
    if (clientId != null && client == null) return

    val profiles by salon.photos.profiles.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(client?.name.orEmpty()) }
    var phone by rememberSaveable { mutableStateOf(client?.phone.orEmpty()) }
    var email by rememberSaveable { mutableStateOf(client?.email.orEmpty()) }
    var notes by rememberSaveable { mutableStateOf(client?.notes.orEmpty()) }
    var hasBirthday by rememberSaveable { mutableStateOf(client?.birthday != null) }
    var birthday by rememberSaveable { mutableStateOf(client?.birthday ?: System.currentTimeMillis()) }
    var newPhoto by rememberSaveable { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    var photoFailed by remember { mutableStateOf(false) }

    // Una foto elegida pero no guardada no debe quedarse ocupando espacio
    fun discardPhoto() { newPhoto?.let(salon.photos::delete); newPhoto = null }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            importing = true
            val saved = salon.photos.import(uri)
            importing = false
            if (saved == null) photoFailed = true else { discardPhoto(); newPhoto = saved.first }
        }
    }
    val cancel = { discardPhoto(); go.back() }
    androidx.activity.compose.BackHandler(onBack = cancel)

    FormScreen(bar = {
        FormBar(
            if (client == null) "Nueva clienta" else "Editar clienta", onCancel = cancel,
            saveLabel = if (importing) "Guardando..." else "Guardar",
            saveEnabled = name.isNotBlank() && phone.isNotBlank() && !importing,
        ) {
            val draft = ClientDraft(name.trim(), phone.trim(), email.trimmedOrNull(), notes.trimmedOrNull(), birthday.takeIf { hasBirthday })
            if (client == null) salon.addClient(draft, newPhoto) else salon.updateClient(client.id, draft, newPhoto)
            go.back()
        }
    }) {
        Column(
            Modifier.align(Alignment.CenterHorizontally).clip(MaterialTheme.shapes.large)
                .clickable(role = Role.Button) { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val photo = newPhoto ?: client?.let { profiles[salon.photoKey(it.id)] }
            if (photo != null) {
                Avatar(photo, 100.dp)
            } else {
                Icon(Icons.Filled.AddAPhoto, null, Modifier.size(80.dp).background(Girly.PinkGradient, CircleShape).padding(20.dp), tint = Color.White)
            }
            Text(if (photo == null) "Agregar foto" else "Cambiar foto", style = MaterialTheme.typography.bodySmall, color = Girly.SoftText)
        }

        FormSection("Información personal") {
            FormField(name, { name = it }, "Nombre completo", capitalization = KeyboardCapitalization.Words)
            FormDivider()
            FormField(phone, { phone = it }, "Teléfono", keyboard = KeyboardType.Phone)
            FormDivider()
            FormField(email, { email = it }, "Correo (opcional)", keyboard = KeyboardType.Email, capitalization = KeyboardCapitalization.None)
        }
        FormSection("Cumpleaños") {
            ToggleRow("Agregar cumpleaños", hasBirthday) { hasBirthday = it }
            if (hasBirthday) {
                FormDivider()
                DateRow("Fecha", birthday, withTime = false) { birthday = it }
            }
        }
        FormSection("Notas adicionales") {
            FormField(notes, { notes = it }, "Notas (opcional)", minLines = 4, maxLines = 10)
        }
    }
    if (photoFailed) MessageDialog("No se pudo abrir la foto", "Prueba con otra imagen.") { photoFailed = false }
}
