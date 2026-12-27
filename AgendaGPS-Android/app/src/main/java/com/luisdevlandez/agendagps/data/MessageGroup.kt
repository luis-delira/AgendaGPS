package com.luisdevlandez.agendagps.data

import java.time.LocalDate

/** Grupos de clientas a las que se puede escribir desde "Mensajes". */
enum class MessageGroup(val title: String, val explanation: String, val template: String) {
    ALL(
        "Todas", "Todas las clientas con teléfono.",
        "¡Hola {nombre}! ✨ Tengo novedades en Global Pink Studio. ¡Te espero!",
    ),
    BIRTHDAYS(
        "Cumpleañeras", "Cumplen años este mes.",
        "¡Hola {nombre}! 🎂 Este mes celebro tu cumpleaños en Global Pink Studio. ¡Ven a consentirte, te espero! 💖",
    ),
    INACTIVE(
        "Sin venir", "No han venido en 60 días y no tienen cita próxima.",
        "¡Hola {nombre}! 💖 Hace tiempo que no te veo en Global Pink Studio. ¿Te agendo tu próxima cita?",
    );

    fun members(clients: List<Client>, appointments: List<Appointment>, today: LocalDate = LocalDate.now()): List<Client> = when (this) {
        ALL -> clients
        BIRTHDAYS -> birthdays(today.monthValue, clients)
        INACTIVE -> {
            val limit = today.minusDays(INACTIVE_DAYS)
            val recent = appointments.filter { !it.isCancelled && it.date.toLocalDate() >= limit }.map { it.clientId }.toSet()
            clients.filter { it.id !in recent }
        }
    }

    companion object {
        const val INACTIVE_DAYS = 60L

        /** Cumpleañeras de un mes, por día */
        fun birthdays(month: Int, clients: List<Client>): List<Client> =
            clients.filter { it.birthday?.toLocalDate()?.monthValue == month }.sortedBy { it.birthday!!.toLocalDate().dayOfMonth }

        /** "Ana (día 3), Eva (día 9) y 4 más", o null si nadie cumple años ese mes */
        fun birthdaySummary(month: Int, clients: List<Client>): String? {
            val names = birthdays(month, clients).map { "${it.name.firstWord} (día ${it.birthday!!.toLocalDate().dayOfMonth})" }
            if (names.isEmpty()) return null
            val shown = names.take(3).joinToString()
            return if (names.size > 3) "$shown y ${names.size - 3} más" else shown
        }
    }
}
