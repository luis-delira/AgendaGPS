package com.luisdevlandez.agendagps.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luisdevlandez.agendagps.data.Client
import com.luisdevlandez.agendagps.data.HairCondition
import com.luisdevlandez.agendagps.data.HairDiagnosis
import com.luisdevlandez.agendagps.data.HairLength
import com.luisdevlandez.agendagps.data.HairOption
import com.luisdevlandez.agendagps.data.HairThickness
import com.luisdevlandez.agendagps.data.HairType
import com.luisdevlandez.agendagps.data.SalonViewModel
import com.luisdevlandez.agendagps.data.trimmedOrNull
import com.luisdevlandez.agendagps.ui.SalonRoutes
import com.luisdevlandez.agendagps.ui.components.FormBar
import com.luisdevlandez.agendagps.ui.components.FormDivider
import com.luisdevlandez.agendagps.ui.components.FormField
import com.luisdevlandez.agendagps.ui.components.FormRow
import com.luisdevlandez.agendagps.ui.components.FormScreen
import com.luisdevlandez.agendagps.ui.components.FormSection
import com.luisdevlandez.agendagps.ui.components.ToggleRow
import com.luisdevlandez.agendagps.ui.theme.Girly

/** Formulario del historial y diagnóstico capilar. */
@Composable
fun DiagnosisScreen(salon: SalonViewModel, go: SalonRoutes, clientId: String) {
    val clients by salon.clients.collectAsStateWithLifecycle()
    clients?.firstOrNull { it.id == clientId }?.let { DiagnosisForm(salon, go, it) }
}

@Composable
private fun DiagnosisForm(salon: SalonViewModel, go: SalonRoutes, client: Client) {
    var diagnosis by remember { mutableStateOf(client.hairDiagnosis ?: HairDiagnosis()) }
    var newProcess by remember { mutableStateOf("") }

    fun addProcess() {
        val process = newProcess.trimmedOrNull() ?: return
        if (diagnosis.chemicalProcesses.none { it.equals(process, ignoreCase = true) }) {
            diagnosis = diagnosis.copy(chemicalProcesses = diagnosis.chemicalProcesses + process)
        }
        newProcess = ""
    }

    FormScreen(bar = {
        FormBar("Diagnóstico capilar", onCancel = go::back) {
            addProcess() // Por si dejó un químico escrito sin agregar
            salon.updateDiagnosis(
                client.id,
                diagnosis.copy(recommendations = diagnosis.recommendations.trimmedOrNull(), homeProducts = diagnosis.homeProducts.trimmedOrNull()),
            )
            go.back()
        }
    }) {
        FormSection("Tipo de cabello") { OptionPicker(HairType.entries, diagnosis.hairType) { diagnosis = diagnosis.copy(hairType = it) } }
        FormSection("Largo") { OptionPicker(HairLength.entries, diagnosis.length) { diagnosis = diagnosis.copy(length = it) } }
        FormSection("Grosor") { OptionPicker(HairThickness.entries, diagnosis.thickness) { diagnosis = diagnosis.copy(thickness = it) } }
        FormSection("Condición", "Puedes elegir varias.") {
            HairCondition.entries.forEachIndexed { i, option ->
                if (i > 0) FormDivider()
                val checked = option in diagnosis.conditions
                FormRow(Modifier.toggleable(checked, role = Role.Checkbox) {
                    diagnosis = diagnosis.copy(conditions = HairCondition.entries.filter { c -> if (c == option) it else c in diagnosis.conditions })
                }) {
                    Text(option.label, Modifier.weight(1f))
                    Checkbox(checked, onCheckedChange = null)
                }
            }
        }

        FormSection("Tratamientos anteriores") {
            TreatmentRows("Tinte", diagnosis.hasDye, diagnosis.dyeNotes, { diagnosis = diagnosis.copy(hasDye = it) }) { diagnosis = diagnosis.copy(dyeNotes = it) }
            FormDivider()
            TreatmentRows("Decoloración", diagnosis.hasBleach, diagnosis.bleachNotes, { diagnosis = diagnosis.copy(hasBleach = it) }) { diagnosis = diagnosis.copy(bleachNotes = it) }
            FormDivider()
            TreatmentRows("Alisado", diagnosis.hasStraightening, diagnosis.straighteningNotes, { diagnosis = diagnosis.copy(hasStraightening = it) }) { diagnosis = diagnosis.copy(straighteningNotes = it) }
        }

        FormSection("Procesos químicos anteriores", "Por ejemplo: keratina, permanente, botox capilar.") {
            diagnosis.chemicalProcesses.forEach { process ->
                FormRow {
                    Box(Modifier.weight(1f)) { ProcessLabel(process) }
                    IconButton(onClick = { diagnosis = diagnosis.copy(chemicalProcesses = diagnosis.chemicalProcesses - process) }) {
                        Icon(Icons.Filled.Close, "Quitar $process", tint = Girly.SoftText)
                    }
                }
                FormDivider()
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                FormField(newProcess, { newProcess = it }, "Agregar químico o proceso", onDone = ::addProcess, modifier = Modifier.weight(1f))
                IconButton(onClick = ::addProcess, enabled = newProcess.isNotBlank()) {
                    Icon(Icons.Filled.AddCircle, "Agregar", tint = if (newProcess.isBlank()) Girly.LightPink else Girly.Pink)
                }
            }
        }

        FormSection("Recomendaciones realizadas") {
            FormField(
                diagnosis.recommendations.orEmpty(), { diagnosis = diagnosis.copy(recommendations = it) },
                "Cuidados, tratamientos o servicios recomendados", minLines = 3, maxLines = 8,
            )
        }
        FormSection("Productos que utiliza en casa") {
            FormField(
                diagnosis.homeProducts.orEmpty(), { diagnosis = diagnosis.copy(homeProducts = it) },
                "Shampoo, acondicionador, mascarillas, aceites...", minLines = 3, maxLines = 8,
            )
        }
    }
}

/** Interruptor que, al activarse, muestra un campo para sus notas. */
@Composable
private fun TreatmentRows(title: String, checked: Boolean, notes: String?, onCheck: (Boolean) -> Unit, onNotes: (String) -> Unit) {
    ToggleRow(title, checked, onCheck)
    if (checked) FormField(notes.orEmpty(), onNotes, "Notas de ${title.lowercase()}", maxLines = 4)
}

/** Opciones en una fila; tocar la elegida la deja sin registrar. */
@Composable
private fun <T : HairOption> OptionPicker(options: List<T>, selected: T?, onSelect: (T?) -> Unit) {
    Row(Modifier.padding(12.dp, 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            val isSelected = option == selected
            val shape = RoundedCornerShape(10.dp)
            Box(
                Modifier.weight(1f).clip(shape)
                    .then(if (isSelected) Modifier.background(Girly.PinkGradient) else Modifier.background(Girly.Blush))
                    .selectable(isSelected, role = Role.RadioButton) { onSelect(if (isSelected) null else option) }
                    .fillMaxWidth().padding(vertical = 12.dp),
                Alignment.Center,
            ) {
                Text(
                    option.label, maxLines = 1, style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold, color = if (isSelected) Color.White else Girly.DeepRose,
                )
            }
        }
    }
}
