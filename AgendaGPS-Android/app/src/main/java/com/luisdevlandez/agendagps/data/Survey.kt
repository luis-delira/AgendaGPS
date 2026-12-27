package com.luisdevlandez.agendagps.data

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/**
 * Encuesta de satisfacción de una cita, en `surveys/{token}`. El token aleatorio va en el
 * enlace que recibe la clienta. Como la página es pública, aquí solo va el nombre de pila
 * y el servicio: nunca el teléfono ni el diagnóstico.
 */
data class Survey(
    val id: String,
    val firstName: String,
    val serviceName: String,
    val status: String,
    val createdAt: Long? = null,
    val answeredAt: Long? = null,
    val answers: SurveyAnswers? = null,
) {
    val isAnswered get() = status == ANSWERED && answers != null

    companion object {
        const val PENDING = "pending"
        const val ANSWERED = "answered"

        fun from(id: String, f: Fields) = Survey(
            id = id,
            firstName = f.text("firstName").orEmpty(),
            serviceName = f.text("serviceName").orEmpty(),
            status = f.text("status").orEmpty(),
            createdAt = f.millis("createdAt"),
            answeredAt = f.millis("answeredAt"),
            answers = f.map("answers")?.let(SurveyAnswers::from),
        )
    }
}

/** Respuestas. Los campos y valores coinciden con firebase/public/encuesta.html y con las reglas. */
data class SurveyAnswers(
    val attention: Int,           // 1 a 5
    val result: Result? = null,   // null en las encuestas con las preguntas anteriores
    val comfort: Comfort? = null, // null en las encuestas con las preguntas anteriores
    val liked: String? = null,
    val toImprove: String? = null,
) {
    enum class Result(val value: String, val title: String, val isPositive: Boolean) {
        LOVED("encanto", "¡Me encantó!", true),
        SATISFIED("satisfecha", "Muy satisfecha", true),
        COULD_IMPROVE("puedeMejorar", "Puede mejorar", false),
        NOT_EXPECTED("noEsperaba", "No fue lo que esperaba", false),
    }

    enum class Comfort(val value: String, val title: String) {
        PAMPERED("consentida", "Muy cómoda y consentida"),
        COMFORTABLE("comoda", "Cómoda"),
        COULD_IMPROVE("podriaMejorar", "Hay algo que podrías mejorar"),
    }

    companion object {
        private val faces = listOf("😢", "🙁", "😐", "😊", "🥰")

        fun face(rating: Int): String = faces[rating.coerceIn(1, faces.size) - 1]

        fun from(f: Fields): SurveyAnswers? {
            val attention = f.int("atencion") ?: return null
            return SurveyAnswers(
                attention = attention,
                result = Result.entries.firstOrNull { it.value == f["servicio"] },
                comfort = Comfort.entries.firstOrNull { it.value == f["cita"] },
                liked = f.text("gusto"),
                toImprove = f.text("mejorar"),
            )
        }
    }
}

/** Resumen de todas las encuestas, listo para las gráficas. */
class SurveyStats(surveys: List<Survey>, zone: ZoneId = ZoneId.systemDefault()) {
    data class OptionCount(val title: String, val count: Int)
    data class MonthAverage(val month: YearMonth, val average: Double)
    data class Comment(val id: String, val text: String, val firstName: String, val serviceName: String)

    private val answered = surveys.filter { it.isAnswered }
    private val answers = answered.mapNotNull { it.answers }

    val sentCount = surveys.size
    val answeredCount = answers.size
    val average = answers.map { it.attention }.mean()

    /** 0 a 1; null si nadie ha respondido esa pregunta */
    val satisfiedRate: Double? = answers.mapNotNull { it.result }
        .takeIf { it.isNotEmpty() }
        ?.let { results -> results.count { it.isPositive }.toDouble() / results.size }

    /** De 🥰 a 😢 */
    val attention = (5 downTo 1).map { rating ->
        OptionCount(SurveyAnswers.face(rating), answers.count { it.attention == rating })
    }
    val results = SurveyAnswers.Result.entries.map { option ->
        OptionCount(option.title, answers.count { it.result == option })
    }
    val comfort = SurveyAnswers.Comfort.entries.map { option ->
        OptionCount(option.title, answers.count { it.comfort == option })
    }

    /** Últimos 6 meses con respuestas */
    val monthly = answered.filter { it.answeredAt != null }
        .groupBy { YearMonth.from(Instant.ofEpochMilli(it.answeredAt!!).atZone(zone)) }
        .map { (month, items) -> MonthAverage(month, items.mapNotNull { it.answers?.attention }.mean()) }
        .sortedBy { it.month }
        .takeLast(6)

    /** Los 3 comentarios más recientes de cada tipo */
    val liked = latest { it.liked }
    val toImprove = latest { it.toImprove }

    private fun latest(field: (SurveyAnswers) -> String?): List<Comment> =
        answered.sortedByDescending { it.answeredAt ?: 0 }
            .mapNotNull { survey ->
                val text = survey.answers?.let(field) ?: return@mapNotNull null
                Comment(survey.id, text, survey.firstName, survey.serviceName)
            }
            .take(3)

    private fun List<Int>.mean() = if (isEmpty()) 0.0 else average()
}
