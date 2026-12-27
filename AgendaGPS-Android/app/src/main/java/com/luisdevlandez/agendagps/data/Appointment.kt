package com.luisdevlandez.agendagps.data

import java.time.LocalDate

/** Cita. Se guarda en `users/{uid}/appointments/{id}`, compartida con la app de iOS. */
data class Appointment(
    val id: String,
    val clientId: String,
    val clientName: String = "",      // No se guarda: se completa con los datos de la clienta
    val clientPhone: String? = null,  // No se guarda: se completa con los datos de la clienta
    val serviceName: String,
    val price: Double,
    val date: Long,
    val endDate: Long? = null,        // Hora de término planeada
    val notes: String? = null,
    val status: String? = null,
    val surveyId: String? = null,
    val treatments: Treatments? = null,
    val colorFormula: ColorFormula? = null,
    val confirmationId: String? = null, // Enlace para que la clienta confirme (colección confirmations)
    val clientAnswer: String? = null,   // No se guarda: confirmed, reschedule o cancelled, según responda la clienta
    val stampClientId: String? = null, // Clienta que recibió el sello de esta cita
) {
    val isCompleted get() = status == COMPLETED
    val isCancelled get() = status == CANCELLED

    val isConfirmed get() = clientAnswer == "confirmed"
    val wantsReschedule get() = clientAnswer == "reschedule"

    /** Citas pendientes de hoy en adelante: las únicas en las que importa si confirmó */
    val needsConfirmation: Boolean
        get() = !isCompleted && !isCancelled && date.toLocalDate() >= LocalDate.now()

    /** Hora de término, solo si es posterior al inicio */
    val validEndDate: Long? get() = endDate?.takeIf { it > date }

    /**
     * Sello que se suma al finalizar la cita (+1) o se quita al dejarla pendiente (-1).
     * Cada cita da un sello como máximo. Devuelve null si la tarjeta no cambia: ya está
     * completa, la cita ya dio su sello o la clienta no existe.
     */
    fun stampChange(completing: Boolean, stampsOf: (String) -> Int?): Pair<String, Int>? {
        if (completing) {
            if (stampClientId != null) return null
            val stamps = stampsOf(clientId) ?: return null
            return if (stamps < Client.MAX_STAMPS) clientId to 1 else null
        }
        val receiver = stampClientId ?: return null
        val stamps = stampsOf(receiver) ?: return null
        return if (stamps > 0) receiver to -1 else null
    }

    companion object {
        /** Duración que se propone al crear una cita */
        const val DEFAULT_DURATION = 60 * 60 * 1000L

        const val SCHEDULED = "Scheduled"
        const val COMPLETED = "Completed"
        const val CANCELLED = "Cancelled"

        /** Devuelve null si la cita no tiene una fecha válida. */
        fun from(id: String, f: Fields): Appointment? {
            val date = f.millis("date") ?: return null
            return Appointment(
                id = id,
                clientId = f.idText("clientId").orEmpty(),
                serviceName = f.text("serviceType").orEmpty(),
                price = (f["cost"] as? Number)?.toDouble() ?: 0.0,
                date = date,
                endDate = f.millis("endDate"),
                notes = f.text("notes"),
                status = f.text("status"),
                surveyId = f.text("surveyId"),
                treatments = f.map("treatments")?.let(Treatments::from),
                colorFormula = f.map("colorFormula")?.let(ColorFormula::from),
                confirmationId = f.text("confirmationId"),
                stampClientId = f.idText("stampClientId"),
            )
        }
    }
}

/**
 * Primera cita que se empalma con ese horario. Las canceladas no cuentan, y una cita que empieza
 * justo cuando termina otra no se empalma.
 */
fun List<Appointment>.overlapping(start: Long, end: Long, excludingId: String?): Appointment? {
    // Por minutos: unos segundos de más no deben empalmar dos citas seguidas
    fun Long.minute() = Math.floorDiv(this, 60_000L)
    val from = start.minute()
    val to = end.minute()
    return firstOrNull { other ->
        if (other.id == excludingId || other.isCancelled) return@firstOrNull false
        val otherStart = other.date.minute()
        val otherEnd = other.validEndDate?.minute()
        // Sin hora de término: solo cuenta su inicio
        if (otherEnd != null) from < otherEnd && otherStart < to else otherStart in from until to
    }
}

/** Tratamientos utilizados en una cita finalizada: qué se aplicó en cada uno. */
data class Treatments(
    val dye: String? = null,
    val bleach: String? = null,
    val straightening: String? = null,
) {
    /** Solo los tratamientos con texto, con su nombre visible */
    val entries: List<Pair<String, String>>
        get() = listOf("Tinte" to dye, "Decoloración" to bleach, "Alisado" to straightening)
            .mapNotNull { (title, detail) -> detail?.let { title to it } }

    /** Copia sin espacios sobrantes, o null si no se escribió nada */
    fun cleaned(): Treatments? =
        Treatments(dye.trimmedOrNull(), bleach.trimmedOrNull(), straightening.trimmedOrNull())
            .takeIf { it != Treatments() }

    fun toFields(): Map<String, Any> = fieldsOf(
        "dye" to dye, "bleach" to bleach, "straightening" to straightening,
    )

    companion object {
        fun from(f: Fields) = Treatments(f.text("dye"), f.text("bleach"), f.text("straightening")).cleaned()
    }
}

/** Fórmula de colorimetría. Todo es texto libre, para anotar mezclas como "30 g + 15 g". */
data class ColorFormula(
    val brand: String? = null,
    val shades: String? = null,
    val grams: String? = null,
    val peroxide: String? = null,
    val processingTime: String? = null,
    val result: String? = null,
) {
    fun cleaned(): ColorFormula? = ColorFormula(
        brand.trimmedOrNull(), shades.trimmedOrNull(), grams.trimmedOrNull(),
        peroxide.trimmedOrNull(), processingTime.trimmedOrNull(), result.trimmedOrNull(),
    ).takeIf { it != ColorFormula() }

    /** Marca y tonos en una línea, para las listas */
    val summary: String? get() = listOfNotNull(brand, shades).joinToString(" · ").trimmedOrNull()

    fun toFields(): Map<String, Any> = fieldsOf(
        "brand" to brand, "shades" to shades, "grams" to grams,
        "peroxide" to peroxide, "processingTime" to processingTime, "result" to result,
    )

    companion object {
        fun from(f: Fields) = ColorFormula(
            f.text("brand"), f.text("shades"), f.text("grams"),
            f.text("peroxide"), f.text("processingTime"), f.text("result"),
        ).cleaned()
    }
}

private fun fieldsOf(vararg pairs: Pair<String, String?>): Map<String, Any> =
    buildMap { pairs.forEach { (key, value) -> if (value != null) put(key, value) } }
