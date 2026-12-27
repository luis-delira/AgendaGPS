package com.luisdevlandez.agendagps.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luisdevlandez.agendagps.AgendaApplication
import com.luisdevlandez.agendagps.ui.theme.Girly

/** Fondo degradado de toda la app. */
@Composable
fun GirlyBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize().background(Girly.Background), content = content)
}

/** Título grande de cada pestaña, con un botón opcional a la derecha. */
@Composable
fun ScreenTitle(text: String, action: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text, Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = Girly.DeepRose,
        )
        action()
    }
}

/** Encabezado de sección con contador dorado. */
@Composable
fun SectionHeader(title: String, count: Int, icon: ImageVector) {
    Row(
        Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Girly.Pink)
        Text(
            title, Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Girly.DeepRose,
        )
        Text(
            "$count",
            Modifier.background(Girly.GoldGradient, CircleShape).padding(horizontal = 10.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White,
        )
    }
}

/** Botón principal: degradado rosa con borde dorado. */
@Composable
fun GirlyButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .shadow(if (enabled) 8.dp else 0.dp, shape, spotColor = Girly.Pink)
            .background(Girly.PinkGradient, shape)
            .border(1.5.dp, Girly.Gold.copy(alpha = 0.7f), shape)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 16.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, tint = Color.White)
        Text(text, color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}

/** Botón verde de WhatsApp. */
@Composable
fun WhatsAppButton(text: String, onClick: () -> Unit, icon: ImageVector, enabled: Boolean = true) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .clip(shape)
            .background(Girly.WhatsApp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White)
        Text(text, color = Color.White, fontWeight = FontWeight.Bold)
    }
}

/** Pantalla vacía, con icono, título y explicación. */
@Composable
fun EmptyState(icon: ImageVector, title: String, message: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, Modifier.size(52.dp), tint = Girly.SoftText)
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Girly.SoftText)
        Text(message, color = Girly.SoftText, textAlign = TextAlign.Center)
    }
}

@Composable
fun Loading(text: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator(color = Girly.Pink)
        Text(text, color = Girly.SoftText)
    }
}

/** Foto guardada en este teléfono; mientras carga, o si no está, muestra `placeholder`. */
@Composable
fun LocalPhoto(filename: String?, maxSize: Dp, modifier: Modifier = Modifier, scale: ContentScale = ContentScale.Crop, placeholder: @Composable () -> Unit) {
    val photos = (LocalContext.current.applicationContext as AgendaApplication).photos
    val pixels = with(LocalDensity.current) { maxSize.roundToPx() }
    val bitmap by produceState<Bitmap?>(null, filename, pixels) {
        value = filename?.let { photos.load(it, pixels) }
    }
    val image = bitmap
    if (image != null) {
        Image(image.asImageBitmap(), null, modifier, contentScale = scale)
    } else {
        placeholder()
    }
}

/** Foto de perfil redonda, o un icono rosa si no hay. */
@Composable
fun Avatar(filename: String?, size: Dp, ring: Dp = 2.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(Color.White).border(ring, Girly.GoldGradient, CircleShape), Alignment.Center) {
        // El doble del tamaño: al recortar en círculo, el lado corto debe seguir nítido
        LocalPhoto(filename, size * 2, Modifier.fillMaxSize().padding(ring).clip(CircleShape)) {
            Icon(Icons.Filled.AccountCircle, null, Modifier.fillMaxSize(), tint = Girly.LightPink)
        }
    }
}

/** Desliza a la izquierda para borrar. Siempre pregunta antes, para evitar borrados por accidente. */
@Composable
fun SwipeToDelete(question: String, detail: String, onDelete: () -> Unit, corner: Dp = 20.dp, content: @Composable () -> Unit) {
    var confirming by remember { mutableStateOf(false) }
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = {
            if (it == SwipeToDismissBoxValue.EndToStart) confirming = true
            false // La fila vuelve a su sitio; se borra solo al confirmar
        },
        positionalThreshold = { it * 0.35f },
    )
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            if (state.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Box(Modifier.fillMaxSize().background(Girly.Danger, RoundedCornerShape(corner)).padding(end = 24.dp), Alignment.CenterEnd) {
                    Icon(Icons.Filled.Delete, "Eliminar", tint = Color.White)
                }
            }
        },
    ) { content() }

    if (confirming) {
        ConfirmDialog(question, detail, "Eliminar", onDismiss = { confirming = false }) { onDelete() }
    }
}

@Composable
fun ConfirmDialog(title: String, message: String, action: String, onDismiss: () -> Unit, dismissLabel: String = "Cancelar", onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onConfirm() }) { Text(action, color = Girly.Danger, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel) } },
    )
}

/** Aviso con un solo botón. */
@Composable
fun MessageDialog(title: String, message: String?, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = message?.let { { Text(it) } },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Entendido") } },
    )
}

/** Pregunta con varias opciones, una debajo de otra. */
@Composable
fun ChoiceDialog(
    title: String,
    message: String,
    /** Se llama antes de cada opción, para cerrar el diálogo */
    onDismiss: () -> Unit,
    choices: List<Pair<String, () -> Unit>>,
    onCancel: () -> Unit = onDismiss,
    cancelLabel: String = "Cancelar",
    preview: @Composable () -> Unit = {},
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = {
            // Se desplaza si no cabe, en teléfonos pequeños o con letra grande
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
                preview()
                Text(message)
            }
        },
        confirmButton = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                choices.forEach { (label, action) ->
                    TextButton(onClick = { onDismiss(); action() }, Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                        Text(label, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                }
                TextButton(onClick = onCancel, Modifier.fillMaxWidth()) { Text(cancelLabel, color = Girly.SoftText) }
            }
        },
    )
}
