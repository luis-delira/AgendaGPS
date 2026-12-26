package com.luisdevlandez.agendagps.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luisdevlandez.agendagps.data.Client
import com.luisdevlandez.agendagps.data.SalonViewModel
import com.luisdevlandez.agendagps.ui.SalonRoutes
import com.luisdevlandez.agendagps.ui.components.Avatar
import com.luisdevlandez.agendagps.ui.components.ChoiceDialog
import com.luisdevlandez.agendagps.ui.components.GirlyBackground
import com.luisdevlandez.agendagps.ui.components.GirlyButton
import com.luisdevlandez.agendagps.ui.components.WhatsAppButton
import com.luisdevlandez.agendagps.ui.theme.Girly
import com.luisdevlandez.agendagps.ui.theme.girlyCard
import com.luisdevlandez.agendagps.util.WhatsApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Tarjeta de fidelidad: sellos, premio y envío por WhatsApp. */
@Composable
fun LoyaltyScreen(salon: SalonViewModel, go: SalonRoutes, clientId: String) {
    val clients by salon.clients.collectAsStateWithLifecycle()
    val profiles by salon.photos.profiles.collectAsStateWithLifecycle()
    val client = clients?.firstOrNull { it.id == clientId } ?: return
    val isComplete = client.stamps >= Client.MAX_STAMPS
    val canSend = WhatsApp.canSend(client.phone)
    var sending by remember { mutableStateOf(false) }

    GirlyBackground {
        Column {
            BackBar("Fidelidad", go::back)
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Avatar(profiles[salon.photoKey(clientId)], 90.dp, ring = 3.dp)
                Text(client.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Girly.DeepRose, textAlign = TextAlign.Center)
                StampsCard(client.stamps)

                if (isComplete) {
                    Column(
                        Modifier.fillMaxWidth().girlyCard().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("🎁 ¡Premio ganado!", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Girly.DeepRose)
                        Text("La clienta completó su tarjeta y merece su premio.", color = Girly.SoftText, textAlign = TextAlign.Center)
                        GirlyButton("Canjear premio y reiniciar tarjeta", { salon.setStamps(clientId, 0) })
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    GirlyButton("Agregar sello", { salon.setStamps(clientId, client.stamps + 1) }, icon = Icons.Filled.Verified, enabled = !isComplete)
                    TextButton(onClick = { salon.setStamps(clientId, client.stamps - 1) }, enabled = client.stamps > 0) {
                        Text("Quitar un sello", color = Girly.SoftText)
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WhatsAppButton("Enviar tarjeta por WhatsApp", { sending = true }, Icons.AutoMirrored.Filled.Chat, canSend)
                    Text(
                        if (canSend) "Puedes enviar la imagen de su tarjeta con un mensaje para animarla a completarla."
                        else "Agrega el teléfono de la clienta para poder enviarle su tarjeta.",
                        style = MaterialTheme.typography.bodySmall, color = Girly.SoftText, textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
    if (sending) SendDialog(salon, client) { sending = false }
}

/**
 * WhatsApp deja abrir el chat de un número solo con texto. Con imagen hay que elegir allí a la
 * clienta, así que se ofrecen las dos formas.
 */
@Composable
private fun SendDialog(salon: SalonViewModel, client: Client, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    val message = WhatsApp.loyaltyCardMessage(client)
    var open by remember { mutableStateOf(true) }

    val sendImage: () -> Unit = {
        scope.launch {
            val bitmap = layer.toImageBitmap().asAndroidBitmap()
            open = false
            val uri = withContext(Dispatchers.IO) {
                val (file, uri) = salon.photos.sharedFile("tarjeta.png")
                file.outputStream().use { bitmap.copy(Bitmap.Config.ARGB_8888, false).compress(Bitmap.CompressFormat.PNG, 100, it) }
                uri
            }
            WhatsApp.sendImage(context, uri, message)
            onDismiss()
        }
    }
    if (!open) return
    ChoiceDialog(
        "Enviar tarjeta",
        "Con imagen, elige a ${client.name} en WhatsApp. Si envías solo el mensaje, su chat se abre directamente.",
        onDismiss = {},
        onCancel = onDismiss,
        choices = listOf(
            "Enviar con imagen" to sendImage,
            "Enviar solo el mensaje" to { WhatsApp.send(context, message, client.phone); onDismiss() },
        ),
    ) {
        // Lo que se ve aquí es exactamente la imagen que se envía
        Box(
            Modifier.drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            },
        ) { CardImage(client) }
    }
}

/** Imagen para la clienta: su nombre y sus sellos, sin botones. */
@Composable
private fun CardImage(client: Client) {
    Column(
        Modifier.fillMaxWidth().background(Girly.Background).padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(client.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Girly.DeepRose, textAlign = TextAlign.Center)
        StampsCard(client.stamps, compact = true)
        if (client.stamps >= Client.MAX_STAMPS) {
            Text("🎁 ¡Premio ganado!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Girly.DeepRose)
        }
    }
}

/** La tarjeta con sus 6 sellos en dos filas. */
@Composable
private fun StampsCard(stamps: Int, compact: Boolean = false) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().shadow(10.dp, shape, spotColor = Girly.Pink)
            .background(Color.White, shape).background(Girly.GlamGradient, shape).border(1.5.dp, Girly.GoldGradient, shape)
            .padding(if (compact) 16.dp else 24.dp)
            .clearAndSetSemantics { contentDescription = "Tarjeta de fidelidad: $stamps de ${Client.MAX_STAMPS} sellos" },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 20.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.AutoAwesome, null, Modifier.size(16.dp), tint = Color.White)
            Text("TARJETA DE FIDELIDAD", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
            Icon(Icons.Filled.AutoAwesome, null, Modifier.size(16.dp), tint = Color.White)
        }
        (1..Client.MAX_STAMPS).chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                row.forEach { Stamp(it, it <= stamps, if (compact) 52 else 64) }
            }
        }
        Text("$stamps de ${Client.MAX_STAMPS} sellos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

/** Un sello: corazón rosa si está puesto, su número si falta. */
@Composable
private fun Stamp(number: Int, isStamped: Boolean, size: Int) {
    Box(
        Modifier.size(size.dp).background(Color.White.copy(alpha = if (isStamped) 1f else 0.85f), CircleShape)
            .then(if (isStamped) Modifier.border(2.dp, Girly.GoldGradient, CircleShape) else Modifier),
        Alignment.Center,
    ) {
        if (isStamped) {
            Icon(Icons.Filled.Favorite, null, Modifier.size((size * 0.45f).dp), tint = Girly.Pink)
        } else {
            Text("$number", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Girly.LightPink)
        }
    }
}
