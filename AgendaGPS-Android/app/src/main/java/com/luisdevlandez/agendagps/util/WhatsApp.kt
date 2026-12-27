package com.luisdevlandez.agendagps.util

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.luisdevlandez.agendagps.data.Appointment
import com.luisdevlandez.agendagps.data.Client
import com.luisdevlandez.agendagps.data.firstWord
import java.net.URLEncoder

/** Abre WhatsApp con mensajes ya escritos. */
object WhatsApp {
    /** Código de país que se agrega a los números de 10 dígitos (México) */
    private const val COUNTRY_CODE = "52"

    private val packages = listOf("com.whatsapp", "com.whatsapp.w4b")

    /** Solo dígitos y con código de país, como lo pide wa.me. */
    fun normalizedPhone(phone: String?): String? {
        val digits = phone.orEmpty().filter { it.isDigit() }
        return when (digits.length) {
            0 -> null
            10 -> COUNTRY_CODE + digits
            else -> digits
        }
    }

    fun canSend(phone: String?): Boolean = normalizedPhone(phone) != null

    fun link(message: String, number: String): String =
        "https://wa.me/$number?text=" + URLEncoder.encode(message, "UTF-8").replace("+", "%20")

    /** Abre la conversación con el mensaje listo para enviar. Devuelve si se pudo abrir. */
    fun send(context: Context, message: String, phone: String?): Boolean {
        val number = normalizedPhone(phone) ?: return false
        return open(context, Intent(Intent.ACTION_VIEW, Uri.parse(link(message, number))))
    }

    /**
     * Envía una imagen con el mensaje como texto. WhatsApp no permite elegir el chat desde otra
     * app cuando se adjunta una imagen: la dueña lo elige allí.
     */
    fun sendImage(context: Context, image: Uri, message: String) {
        val intents = packages.filter { isInstalled(context, it) }.map { name ->
            context.grantUriPermission(name, image, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                setPackage(name)
                putExtra(Intent.EXTRA_STREAM, image)
                putExtra(Intent.EXTRA_TEXT, message)
                clipData = ClipData.newRawUri(null, image)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        when (intents.size) {
            0 -> Toast.makeText(context, "WhatsApp no está instalado en este teléfono.", Toast.LENGTH_LONG).show()
            1 -> open(context, intents.first())
            // WhatsApp y WhatsApp Business: se pregunta con cuál
            else -> open(context, Intent.createChooser(intents.first(), "Enviar tarjeta con").apply {
                putExtra(Intent.EXTRA_INITIAL_INTENTS, intents.drop(1).toTypedArray())
            })
        }
    }

    private fun isInstalled(context: Context, name: String): Boolean =
        runCatching { context.packageManager.getPackageInfo(name, 0) }.isSuccess

    private fun open(context: Context, intent: Intent): Boolean {
        try {
            context.startActivity(intent)
            return true
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No se pudo abrir WhatsApp.", Toast.LENGTH_LONG).show()
            return false
        }
    }

    // MARK: Mensajes

    /** Estado de la tarjeta de fidelidad y una invitación a completarla. */
    fun loyaltyCardMessage(client: Client): String {
        val max = Client.MAX_STAMPS
        val stamps = client.stamps.coerceIn(0, max)
        val remaining = max - stamps
        val card = "💖".repeat(stamps) + "🤍".repeat(remaining)
        val encouragement = when (remaining) {
            0 -> "🎁 ¡Completaste tu tarjeta! Tu premio te está esperando en tu próxima visita."
            1 -> "¡Solo te falta 1 sello para ganar tu premio! 🎁 Te espero muy pronto."
            max -> "Con cada visita sumas un sello. ¡Completa los $max y gana tu premio! 🎁"
            else -> "¡Vas muy bien! Te faltan $remaining sellos para ganar tu premio. 🎁 Agenda tu próxima cita y sigue sumando."
        }
        return """
            ¡Hola ${client.name.firstWord}! ✨

            Así va tu tarjeta de fidelidad:
            $card
            Llevas $stamps de $max sellos.

            $encouragement
        """.trimIndent()
    }

    fun surveyMessage(appointment: Appointment, link: String): String = """
        ¡Hola ${appointment.clientName.firstWord}! 💖

        Gracias por tu visita. ¿Me cuentas cómo te fue con tu servicio de ${appointment.serviceName}? Es una encuesta muy corta:

        $link

        ¡Tu opinión me ayuda a mejorar! ✨
    """.trimIndent()

    /** Recordatorio de una cita, con el enlace para confirmarla. */
    fun confirmationMessage(appointment: Appointment, link: String): String = """
        ¡Hola ${appointment.clientName.firstWord}! 💖

        Te recuerdo tu cita de ${appointment.serviceName}:
        📅 ${Formats.fullDateTime(appointment.date)}

        Confírmala aquí, solo toma un segundo:
        $link

        ¡Te espero! ✨
    """.trimIndent()
}
