package com.luisdevlandez.agendagps.data

import com.google.firebase.Timestamp
import java.text.Collator
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import java.util.Date
import java.util.Locale

/** Clienta. Se guarda en `users/{uid}/clients/{id}`, compartida con la app de iOS. */
data class Client(
    val id: String,
    val name: String,
    val phone: String,
    val email: String? = null,
    val notes: String? = null,
    val birthday: Long? = null,
    val stamps: Int = 0,
    val hairDiagnosis: HairDiagnosis? = null,
) {
    /** "34 años", o null si no hay fecha de nacimiento o el año no se indicó (es el actual) */
    val ageText: String?
        get() = birthday?.toLocalDate()?.let { ageOn(it, LocalDate.now()) }?.takeIf { it > 0 }
            ?.let { if (it == 1) "1 año" else "$it años" }

    val isBirthdayToday: Boolean
        get() {
            val day = birthday?.toLocalDate() ?: return false
            val today = LocalDate.now()
            return day.month == today.month && day.dayOfMonth == today.dayOfMonth
        }

    companion object {
        /** Sellos para ganar el premio */
        const val MAX_STAMPS = 6

        fun from(id: String, f: Fields) = Client(
            id = id,
            name = f.text("name").orEmpty(),
            phone = f.text("phone").orEmpty(),
            email = f.text("email"),
            notes = f.text("notes"),
            birthday = f.millis("birthday"),
            stamps = f.int("stamps") ?: 0,
            hairDiagnosis = f.map("hairDiagnosis")?.let(HairDiagnosis::from),
        )
    }
}

fun ageOn(birthday: LocalDate, day: LocalDate): Int = Period.between(birthday, day).years

fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

/** Orden alfabético en español, sin distinguir mayúsculas (la Ñ va después de la N). */
fun List<Client>.sortedByName(): List<Client> {
    val collator = Collator.getInstance(Locale.forLanguageTag("es-MX")).apply { strength = Collator.SECONDARY }
    return sortedWith { a, b -> collator.compare(a.name.trim(), b.name.trim()) }
}

private fun String.folded(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()

/** Clientas cuyo nombre contiene todas las palabras buscadas, sin importar mayúsculas, acentos ni orden. */
fun List<Client>.matching(query: String): List<Client> {
    val words = query.folded().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return this
    return filter { client -> client.name.folded().let { name -> words.all { it in name } } }
}

/**
 * Igual, pero también busca en los dígitos del teléfono, sin importar espacios, guiones, paréntesis
 * ni el código de país. Si la búsqueda tiene letras, solo cuenta el nombre.
 */
fun List<Client>.matchingNameOrPhone(query: String): List<Client> {
    val digits = if (query.any { it.isLetter() }) "" else query.filter { it.isDigit() }.takeLast(10)
    val byName = matching(query).toSet()
    return filter { client -> client in byName || (digits.isNotEmpty() && digits in client.phone.filter { it.isDigit() }) }
}

// MARK: Diagnóstico capilar

interface HairOption {
    val value: String
    val label: String
}

enum class HairType(override val value: String, override val label: String) : HairOption {
    LACIO("lacio", "Lacio"), ONDULADO("ondulado", "Ondulado"), RIZADO("rizado", "Rizado")
}

enum class HairLength(override val value: String, override val label: String) : HairOption {
    HOMBROS("hombros", "Hombros"), BRA("bra", "Bra"), ESPALDA("espalda", "Espalda"), CINTURA("cintura", "Cintura")
}

enum class HairThickness(override val value: String, override val label: String) : HairOption {
    FINO("fino", "Fino"), MEDIO("medio", "Medio"), GRUESO("grueso", "Grueso")
}

enum class HairCondition(override val value: String, override val label: String) : HairOption {
    SALUDABLE("saludable", "Saludable"), RESECO("reseco", "Reseco"), POROSO("poroso", "Poroso"),
    SENSIBILIZADO("sensibilizado", "Sensibilizado"), DANADO("danado", "Dañado")
}

private inline fun <reified T> optionOf(value: String?): T? where T : Enum<T>, T : HairOption =
    enumValues<T>().firstOrNull { it.value == value }

/** Historial y diagnóstico capilar (campo `hairDiagnosis` de la clienta). */
data class HairDiagnosis(
    val hairType: HairType? = null,
    val length: HairLength? = null,
    val thickness: HairThickness? = null,
    val conditions: List<HairCondition> = emptyList(), // Puede tener varias
    val chemicalProcesses: List<String> = emptyList(),
    val hasDye: Boolean = false,
    val hasBleach: Boolean = false,
    val hasStraightening: Boolean = false,
    val dyeNotes: String? = null,
    val bleachNotes: String? = null,
    val straighteningNotes: String? = null,
    val recommendations: String? = null,
    val homeProducts: String? = null,
    val updatedAt: Long? = null,
) {
    /** Tratamientos marcados, con sus notas: "Tinte: 7.1 hace dos meses" */
    val previousTreatments: List<String>
        get() = listOf(
            Triple("Tinte", hasDye, dyeNotes), Triple("Decoloración", hasBleach, bleachNotes), Triple("Alisado", hasStraightening, straighteningNotes),
        ).filter { it.second }.map { (title, _, notes) -> if (notes == null) title else "$title: $notes" }

    fun toFields(): Map<String, Any> = buildMap {
        hairType?.let { put("hairType", it.value) }
        length?.let { put("length", it.value) }
        thickness?.let { put("thickness", it.value) }
        put("conditions", conditions.map { it.value })
        // Formato anterior: una sola. Se sigue escribiendo para versiones sin actualizar
        conditions.firstOrNull()?.let { put("condition", it.value) }
        put("chemicalProcesses", chemicalProcesses)
        put("hasDye", hasDye)
        put("hasBleach", hasBleach)
        put("hasStraightening", hasStraightening)
        dyeNotes.trimmedOrNull()?.takeIf { hasDye }?.let { put("dyeNotes", it) }
        bleachNotes.trimmedOrNull()?.takeIf { hasBleach }?.let { put("bleachNotes", it) }
        straighteningNotes.trimmedOrNull()?.takeIf { hasStraightening }?.let { put("straighteningNotes", it) }
        recommendations?.let { put("recommendations", it) }
        homeProducts?.let { put("homeProducts", it) }
        updatedAt?.let { put("updatedAt", Timestamp(Date(it))) }
    }

    companion object {
        fun from(f: Fields) = HairDiagnosis(
            hairType = optionOf<HairType>(f.text("hairType")),
            length = optionOf<HairLength>(f.text("length")),
            thickness = optionOf<HairThickness>(f.text("thickness")),
            conditions = ((f["conditions"] as? List<*>) ?: listOf(f["condition"])).let { saved ->
                HairCondition.entries.filter { it.value in saved }
            },
            chemicalProcesses = (f["chemicalProcesses"] as? List<*>)?.filterIsInstance<String>().orEmpty(),
            hasDye = f.bool("hasDye"),
            hasBleach = f.bool("hasBleach"),
            hasStraightening = f.bool("hasStraightening"),
            dyeNotes = f.text("dyeNotes"),
            bleachNotes = f.text("bleachNotes"),
            straighteningNotes = f.text("straighteningNotes"),
            recommendations = f.text("recommendations"),
            homeProducts = f.text("homeProducts"),
            updatedAt = f.millis("updatedAt"),
        )
    }
}
