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
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luisdevlandez.agendagps.ui.components.EmptyState
import com.luisdevlandez.agendagps.ui.components.GirlyBackground
import com.luisdevlandez.agendagps.ui.components.ScreenTitle
import com.luisdevlandez.agendagps.ui.components.SwipeToDelete
import com.luisdevlandez.agendagps.ui.theme.Girly
import com.luisdevlandez.agendagps.ui.theme.girlyCard
import com.luisdevlandez.agendagps.util.DeliveredNotifications
import com.luisdevlandez.agendagps.util.Formats

/** Recordatorios que ya se mostraron en este teléfono. */
@Composable
fun NotificationsScreen() {
    val context = LocalContext.current.applicationContext
    val items by remember { DeliveredNotifications.items(context) }.collectAsStateWithLifecycle()

    GirlyBackground {
        Column {
            ScreenTitle("Notificaciones")
            if (items.isNullOrEmpty()) {
                EmptyState(Icons.Filled.NotificationsOff, "Sin notificaciones recientes", "No se han mostrado notificaciones recientemente.")
                return@Column
            }
            LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(items.orEmpty(), key = { it.id }) { item ->
                    SwipeToDelete("¿Eliminar esta notificación?", "Solo se quita de esta lista.", { DeliveredNotifications.delete(context, item.id) }) {
                        Row(Modifier.fillMaxWidth().girlyCard().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Filled.NotificationsActive, null, tint = Girly.Pink)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(item.title, fontWeight = FontWeight.SemiBold, color = Girly.DeepRose)
                                Text(item.body, style = MaterialTheme.typography.bodyMedium, color = Girly.SoftText)
                                Text(
                                    "Recibida: ${Formats.date(item.date)} a las ${Formats.time(item.date)}",
                                    style = MaterialTheme.typography.bodySmall, color = Girly.Gold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
