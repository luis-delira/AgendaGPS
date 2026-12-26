package com.luisdevlandez.agendagps.ui.screens

import android.content.Intent
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luisdevlandez.agendagps.data.SalonViewModel
import com.luisdevlandez.agendagps.data.trimmedOrNull
import com.luisdevlandez.agendagps.ui.SalonRoutes
import com.luisdevlandez.agendagps.ui.components.ConfirmDialog
import com.luisdevlandez.agendagps.ui.components.DateRow
import com.luisdevlandez.agendagps.ui.components.FormBar
import com.luisdevlandez.agendagps.ui.components.FormDivider
import com.luisdevlandez.agendagps.ui.components.FormField
import com.luisdevlandez.agendagps.ui.components.FormScreen
import com.luisdevlandez.agendagps.ui.components.FormSection
import com.luisdevlandez.agendagps.ui.components.Loading
import com.luisdevlandez.agendagps.ui.components.LocalPhoto
import com.luisdevlandez.agendagps.ui.components.MessageDialog
import com.luisdevlandez.agendagps.ui.theme.Girly
import com.luisdevlandez.agendagps.util.ClientPhoto
import com.luisdevlandez.agendagps.util.Formats
import kotlinx.coroutines.launch

/** Historial de trabajos de la ficha: fotos guardadas solo en este teléfono. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhotoHistorySection(salon: SalonViewModel, clientId: String, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photos by remember(clientId) { salon.photoHistory(clientId) }.collectAsStateWithLifecycle()
    var importing by remember { mutableStateOf(false) }
    var failed by remember { mutableIntStateOf(0) }
    var choosing by remember { mutableStateOf(false) }
    var cameraFile by rememberSaveable { mutableStateOf("") }

    val library = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            importing = true
            failed = salon.addPhotos(clientId, uris)
            importing = false
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val (file, uri) = salon.photos.sharedFile(cameraFile)
        scope.launch {
            if (taken) {
                importing = true
                failed = salon.addPhotos(clientId, listOf(uri))
                importing = false
            }
            file.delete()
        }
    }
    val hasCamera = remember { Intent(MediaStore.ACTION_IMAGE_CAPTURE).resolveActivity(context.packageManager) != null }

    DetailCard(Icons.Filled.PhotoLibrary, "Historial de trabajos", action = {
        Box {
            TextButton(onClick = { choosing = true }, enabled = !importing) {
                Icon(Icons.Filled.AddCircle, null, Modifier.padding(end = 4.dp).size(18.dp))
                Text("Agregar", fontWeight = FontWeight.Bold)
            }
            DropdownMenu(choosing, { choosing = false }) {
                if (hasCamera) {
                    DropdownMenuItem({ Text("Tomar foto") }, leadingIcon = { Icon(Icons.Filled.CameraAlt, null) }, onClick = {
                        choosing = false
                        cameraFile = "foto-${System.currentTimeMillis()}.jpg"
                        camera.launch(salon.photos.sharedFile(cameraFile).second)
                    })
                }
                DropdownMenuItem({ Text("Elegir de la galería") }, leadingIcon = { Icon(Icons.Filled.PhotoLibrary, null) }, onClick = {
                    choosing = false
                    library.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                })
            }
        }
    }) {
        if (importing) Loading("Guardando fotos...")
        if (photos.isEmpty() && !importing) {
            Text(
                "Aún no hay fotos. Agrega fotos de los trabajos para llevar un historial.",
                style = MaterialTheme.typography.bodyMedium, color = Girly.SoftText,
            )
        }
        FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp), maxItemsInEachRow = 3) {
            photos.sortedByDescending { it.date }.forEach { photo -> Thumbnail(photo, Modifier.weight(1f)) { onOpen(photo.filename) } }
            // Huecos para que la última fila no se estire
            repeat((3 - photos.size % 3) % 3) { Box(Modifier.weight(1f)) }
        }
    }
    if (failed > 0) {
        MessageDialog("Algunas fotos no se guardaron", "No se pudieron abrir $failed. Prueba con otras imágenes.") { failed = 0 }
    }
}

@Composable
private fun Thumbnail(photo: ClientPhoto, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = photo.note ?: "Foto del trabajo" },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(Girly.Blush), Alignment.Center) {
            LocalPhoto(photo.filename, 180.dp, Modifier.fillMaxWidth().aspectRatio(1f)) {
                Icon(Icons.Filled.Image, null, tint = Girly.LightPink)
            }
        }
        Text(Formats.date(photo.date), style = MaterialTheme.typography.labelSmall, color = Girly.SoftText)
    }
}

/** Una foto del historial: imagen completa, fecha y nota editables, y borrar. */
@Composable
fun PhotoScreen(salon: SalonViewModel, go: SalonRoutes, clientId: String, filename: String) {
    val photos by remember(clientId) { salon.photoHistory(clientId) }.collectAsStateWithLifecycle()
    val photo = photos.firstOrNull { it.filename == filename } ?: return
    var date by rememberSaveable { mutableStateOf(photo.date) }
    var note by rememberSaveable { mutableStateOf(photo.note.orEmpty()) }
    var deleting by remember { mutableStateOf(false) }

    FormScreen(bar = {
        FormBar("Foto del historial", onCancel = go::back) {
            salon.updatePhoto(clientId, photo.copy(date = date, note = note.trimmedOrNull()))
            go.back()
        }
    }) {
        LocalPhoto(filename, 480.dp, Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)), ContentScale.FillWidth) { Loading("Abriendo foto...") }
        FormSection("Detalles") {
            DateRow("Fecha", date, withTime = false) { date = it }
            FormDivider()
            FormField(note, { note = it }, "¿Qué se hizo? (opcional)", minLines = 2, maxLines = 5)
        }
        FormSection {
            ActionRow("Eliminar foto", Icons.Filled.Delete, color = Girly.Danger) { deleting = true }
        }
    }
    if (deleting) {
        ConfirmDialog(
            "¿Eliminar esta foto del historial?", "La foto se borrará de este teléfono y no se podrá recuperar.",
            "Eliminar", onDismiss = { deleting = false },
        ) {
            go.back()
            salon.deletePhoto(clientId, filename)
        }
    }
}
