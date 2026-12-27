package com.luisdevlandez.agendagps.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Reviews
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.luisdevlandez.agendagps.data.Survey
import com.luisdevlandez.agendagps.data.SurveyStats
import com.luisdevlandez.agendagps.ui.components.SectionHeader
import com.luisdevlandez.agendagps.ui.theme.Girly
import com.luisdevlandez.agendagps.ui.theme.girlyCard
import com.luisdevlandez.agendagps.util.Formats
import kotlin.math.roundToInt

/** Sección de Resumen con los resultados de las encuestas de satisfacción. */
@Composable
fun SurveyResults(surveys: List<Survey>, error: String?, onRetry: () -> Unit, onAll: () -> Unit) {
    val stats = remember(surveys) { SurveyStats(surveys) }
    Column(Modifier.padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SectionHeader("Encuestas", stats.answeredCount, Icons.Filled.Reviews) }
            if (stats.sentCount > 0) TextButton(onClick = onAll) { Text("Ver todas", fontWeight = FontWeight.Bold) }
        }
        when {
            error != null -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Hint(error)
                TextButton(onClick = onRetry) { Text("Reintentar", fontWeight = FontWeight.Bold, color = Girly.DeepRose) }
            }
            stats.sentCount == 0 -> Hint("Finaliza un servicio desde la agenda y envía la encuesta. Aquí verás los resultados.")
            stats.answeredCount == 0 -> Hint("Encuestas creadas: ${stats.sentCount}. Aún no hay respuestas.")
            else -> Charts(stats)
        }
    }
}

@Composable
private fun Hint(text: String) =
    Text(text, Modifier.fillMaxWidth().padding(horizontal = 16.dp), color = Girly.SoftText, textAlign = TextAlign.Center)

@Composable
private fun Charts(stats: SurveyStats) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Metric(Formats.decimal(stats.average), "Atención (de 5)", Modifier.weight(1f))
            Metric("${stats.answeredCount} de ${stats.sentCount}", "Respondidas", Modifier.weight(1f))
            Metric(stats.satisfiedRate?.let { "${(it * 100).roundToInt()}%" } ?: "–", "Satisfechas", Modifier.weight(1f))
        }
        ChartCard("Atención recibida") { Bars(stats.attention, labelsAbove = false) }
        ChartCard("Resultado del servicio") { Bars(stats.results, labelsAbove = true) }
        ChartCard("Durante la cita") { Bars(stats.comfort, labelsAbove = true) }
        if (stats.monthly.size > 1) ChartCard("Atención por mes") { MonthlyLine(stats.monthly) }
        Comments("Lo que más les gustó", stats.liked)
        Comments("Lo que puedo mejorar", stats.toImprove)
    }
}

@Composable
private fun Metric(value: String, label: String, modifier: Modifier) {
    Column(
        modifier.girlyCard(14.dp).padding(vertical = 14.dp, horizontal = 6.dp).semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Girly.DeepRose, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Girly.SoftText, maxLines = 1)
    }
}

@Composable
private fun ChartCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().girlyCard(14.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, color = Girly.DeepRose)
        content()
    }
}

/** Barras con cuántas clientas eligieron cada opción. Un solo tono: son cantidades, no categorías. */
@Composable
private fun Bars(options: List<SurveyStats.OptionCount>, labelsAbove: Boolean) {
    val max = options.maxOf { it.count }.coerceAtLeast(1)
    options.forEach { option ->
        Column(
            Modifier.clearAndSetSemantics { contentDescription = "${option.title}: ${option.count}" },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (labelsAbove) Text(option.title, style = MaterialTheme.typography.bodyMedium, color = Girly.SoftText)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!labelsAbove) Text(option.title)
                Box(Modifier.weight(1f)) {
                    Box(
                        Modifier.fillMaxWidth(option.count / max.toFloat()).height(16.dp)
                            .background(Girly.DeepRose, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)),
                    )
                }
                Text(
                    "${option.count}", Modifier.widthIn(min = 20.dp), textAlign = TextAlign.End,
                    style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Girly.SoftText,
                )
            }
        }
    }
}

/** Promedio de atención de cada mes, de 1 a 5. */
@Composable
private fun MonthlyLine(months: List<SurveyStats.MonthAverage>) {
    val measurer = rememberTextMeasurer()
    val axis = MaterialTheme.typography.bodySmall.copy(color = Girly.SoftText)
    val bold = axis.copy(fontWeight = FontWeight.Bold)
    val summary = months.joinToString { "${Formats.month(it.month)}: ${Formats.decimal(it.average)}" }

    Canvas(Modifier.fillMaxWidth().height(180.dp).semantics { contentDescription = summary }) {
        val left = 24.dp.toPx()
        val top = 28.dp.toPx() // Sitio para el valor de un 5.0
        val bottom = size.height - 24.dp.toPx()
        fun y(value: Double) = (bottom - (value - 1) / 4 * (bottom - top)).toFloat()

        for (step in 1..5) {
            drawLine(Girly.LightPink.copy(alpha = 0.4f), Offset(left, y(step.toDouble())), Offset(size.width, y(step.toDouble())), 1.dp.toPx())
            val text = measurer.measure("$step", axis)
            drawText(text, topLeft = Offset(0f, y(step.toDouble()) - text.size.height / 2))
        }

        val slot = (size.width - left) / months.size
        val points = months.mapIndexed { i, month -> Offset(left + slot * (i + 0.5f), y(month.average)) }
        points.zipWithNext { a, b -> drawLine(Girly.DeepRose, a, b, 2.dp.toPx()) }
        points.zip(months).forEach { (point, month) ->
            drawCircle(Girly.DeepRose, 4.5.dp.toPx(), point)
            val value = measurer.measure(Formats.decimal(month.average), bold)
            drawText(value, topLeft = Offset(point.x - value.size.width / 2, point.y - value.size.height - 7.dp.toPx()))
            val name = measurer.measure(Formats.month(month.month), axis)
            drawText(name, topLeft = Offset(point.x - name.size.width / 2, size.height - name.size.height))
        }
    }
}

@Composable
private fun Comments(title: String, items: List<SurveyStats.Comment>) {
    if (items.isEmpty()) return
    ChartCard(title) {
        items.forEach { comment ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(comment.text, style = MaterialTheme.typography.bodyMedium, color = Girly.DeepRose)
                Text("${comment.firstName} · ${comment.serviceName}", style = MaterialTheme.typography.bodySmall, color = Girly.SoftText)
            }
        }
    }
}
