package com.luisdevlandez.agendagps.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luisdevlandez.agendagps.BuildConfig
import com.luisdevlandez.agendagps.data.SalonViewModel
import com.luisdevlandez.agendagps.ui.components.Avatar
import com.luisdevlandez.agendagps.ui.components.GirlyBackground
import com.luisdevlandez.agendagps.ui.components.ScreenTitle
import com.luisdevlandez.agendagps.ui.theme.Girly
import com.luisdevlandez.agendagps.ui.theme.girlyCard
import kotlinx.coroutines.launch

/** Perfil de la dueña: foto y nombre, cifras del negocio y cuenta. */
@Composable
fun ProfileScreen(salon: SalonViewModel) {
    val user by salon.user.collectAsStateWithLifecycle()
    val clients by salon.clients.collectAsStateWithLifecycle()
    val appointments by salon.appointments.collectAsStateWithLifecycle()
    val profiles by salon.photos.profiles.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var editingName by rememberSaveable { mutableStateOf(false) }
    val session = user ?: return

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { salon.photos.import(uri)?.let { salon.photos.setProfile(session.uid, it.first) } }
    }

    GirlyBackground {
        Column {
            ScreenTitle("Perfil")
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth().girlyCard().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        // Sin recorte: la insignia de la cámara sobresale del círculo
                        Modifier.clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button) { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                            .semantics { contentDescription = "Cambiar foto de perfil" },
                    ) {
                        Avatar(profiles[session.uid], 72.dp)
                        Icon(
                            Icons.Filled.CameraAlt, null,
                            Modifier.align(Alignment.BottomEnd).size(24.dp).background(Girly.PinkGradient, CircleShape)
                                .border(1.5.dp, Color.White, CircleShape).padding(5.dp),
                            tint = Color.White,
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(session.displayName.ifEmpty { "Tu nombre" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Girly.DeepRose)
                        Text(session.email, style = MaterialTheme.typography.bodyMedium, color = Girly.SoftText)
                    }
                    IconButton(onClick = { editingName = true }) { Icon(Icons.Filled.Edit, "Editar nombre", tint = Girly.Pink) }
                }

                ProfileSection("Mi negocio") {
                    ProfileRow(Icons.Filled.People, Girly.Pink, "Clientas", "${clients.orEmpty().size}")
                    RowDivider()
                    ProfileRow(Icons.Filled.CalendarMonth, Girly.Gold, "Citas agendadas", "${appointments.orEmpty().size}")
                }
                ProfileSection("Cuenta") {
                    ProfileRow(Icons.Filled.Email, Girly.Pink, "Correo", session.email)
                    RowDivider()
                    ProfileRow(Icons.AutoMirrored.Filled.Logout, Girly.Danger, "Cerrar sesión", titleColor = Girly.Danger, onClick = salon::signOut)
                }
                ProfileSection("Información") {
                    ProfileRow(Icons.Filled.AutoAwesome, Girly.Gold, "Versión", BuildConfig.VERSION_NAME)
                }
            }
        }
    }
    if (editingName) NameDialog(session.displayName, { editingName = false }, salon::updateDisplayName)
}

@Composable
private fun NameDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar nombre") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Este nombre se mostrará en tu perfil.")
                OutlinedTextField(name, { name = it }, placeholder = { Text("Tu nombre") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onSave(name.trim()) }, enabled = name.isNotBlank()) { Text("Guardar", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun ProfileSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title.uppercase(), Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Girly.SoftText)
        Column(Modifier.fillMaxWidth().girlyCard(16.dp), content = content)
    }
}

@Composable
private fun RowDivider() = HorizontalDivider(Modifier.padding(start = 56.dp), color = Girly.LightPink.copy(alpha = 0.5f))

@Composable
private fun ProfileRow(
    icon: ImageVector, iconColor: Color, title: String, value: String? = null,
    titleColor: Color = Girly.DeepRose, onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(30.dp).background(iconColor, RoundedCornerShape(8.dp)).padding(6.dp), tint = Color.White)
        Text(title, color = titleColor)
        Text(value.orEmpty(), Modifier.weight(1f), textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = Girly.SoftText)
        if (onClick != null) Icon(Icons.Filled.ChevronRight, null, Modifier.size(18.dp), tint = Girly.LightPink)
    }
}
