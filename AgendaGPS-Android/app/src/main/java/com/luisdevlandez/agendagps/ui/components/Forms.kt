package com.luisdevlandez.agendagps.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luisdevlandez.agendagps.data.Client
import com.luisdevlandez.agendagps.data.matchingNameOrPhone
import com.luisdevlandez.agendagps.data.toLocalDate
import com.luisdevlandez.agendagps.ui.theme.Girly
import com.luisdevlandez.agendagps.util.Formats
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Barra con Cancelar, título y Guardar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormBar(title: String, onCancel: () -> Unit, subtitle: String? = null, saveLabel: String = "Guardar", saveEnabled: Boolean = true, onSave: (() -> Unit)? = null) {
    CenterAlignedTopAppBar(
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Girly.DeepRose, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Girly.SoftText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        },
        navigationIcon = { TextButton(onClick = onCancel) { Text("Cancelar") } },
        actions = {
            if (onSave != null) {
                TextButton(onClick = onSave, enabled = saveEnabled) { Text(saveLabel, fontWeight = FontWeight.Bold) }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
    )
}

/** Formulario con secciones que se desplaza y deja sitio al teclado. */
@Composable
fun FormScreen(bar: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    GirlyBackground {
        Column(Modifier.imePadding()) {
            bar()
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(20.dp), content = content,
            )
        }
    }
}

/** Sección de formulario: título, filas sobre blanco y una nota opcional. */
@Composable
fun FormSection(title: String? = null, footer: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (title != null) {
            Text(title, Modifier.padding(start = 16.dp), style = MaterialTheme.typography.titleSmall, color = Girly.SoftText)
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White)
                .border(1.dp, Girly.LightPink.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
            content = content,
        )
        if (footer != null) {
            Text(footer, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall, color = Girly.SoftText)
        }
    }
}

@Composable
fun FormDivider() = HorizontalDivider(Modifier.padding(start = 16.dp), color = Girly.LightPink.copy(alpha = 0.5f))

@Composable
fun FormRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically, content = content,
    )
}

/** Fila con un dato y su valor. */
@Composable
fun ValueRow(title: String, value: String, valueColor: Color = Girly.SoftText, onClick: (() -> Unit)? = null) {
    FormRow(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier) {
        Text(title)
        Text(value, Modifier.weight(1f), color = valueColor, textAlign = TextAlign.End)
    }
}

@Composable
fun ToggleRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    FormRow(Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange)) {
        Text(title, Modifier.weight(1f))
        Switch(checked, onCheckedChange = null)
    }
}

/** Campo de texto sin bordes, como los de los formularios de iOS. */
@Composable
fun FormField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    label: String? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    minLines: Int = 1,
    maxLines: Int = 1,
    prefix: String? = null,
    onDone: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label != null) {
            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Girly.DeepRose)
        }
        BasicTextField(
            value, onChange,
            Modifier.fillMaxWidth().semantics { contentDescription = label ?: placeholder },
            textStyle = LocalTextStyle.current.merge(MaterialTheme.typography.bodyLarge).copy(color = MaterialTheme.colorScheme.onSurface),
            singleLine = maxLines == 1, minLines = minLines, maxLines = maxLines,
            cursorBrush = SolidColor(Girly.Pink),
            keyboardOptions = KeyboardOptions(
                capitalization = capitalization, keyboardType = keyboard,
                imeAction = if (onDone != null) ImeAction.Done else ImeAction.Default,
            ),
            keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
            decorationBox = { field ->
                Row {
                    if (prefix != null && value.isNotEmpty()) Text(prefix, style = MaterialTheme.typography.bodyLarge)
                    Box {
                        if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = Girly.SoftText.copy(alpha = 0.65f))
                        field()
                    }
                }
            },
        )
    }
}

/** Selector de clienta en una lista desplazable. */
@Composable
fun ClientRow(clients: List<Client>, selectedId: String, onSelect: (String) -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    ValueRow(
        "Seleccionar clienta", clients.firstOrNull { it.id == selectedId }?.name ?: "Selecciona...",
        valueColor = Girly.Pink, onClick = { choosing = true },
    )
    if (choosing) {
        ListDialog("Seleccionar clienta", clients, { it.name }, clients.firstOrNull { it.id == selectedId }, { choosing = false }, List<Client>::matchingNameOrPhone) { onSelect(it.id) }
    }
}

@Composable
fun <T> ListDialog(
    title: String, items: List<T>, label: (T) -> String, selected: T?, onDismiss: () -> Unit,
    search: ((List<T>, String) -> List<T>)? = null, onSelect: (T) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val shown = search?.invoke(items, query) ?: items
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (search != null) {
                    OutlinedTextField(
                        query, { query = it }, Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        placeholder = { Text("Nombre o teléfono") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                    )
                    if (shown.isEmpty()) Text("Sin resultados", color = Girly.SoftText)
                }
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(shown) { item ->
                        Row(
                            Modifier.fillMaxWidth()
                                .selectable(item == selected, role = Role.RadioButton) { onDismiss(); onSelect(item) }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RadioButton(item == selected, onClick = null)
                            Text(label(item))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Fila de fecha y, opcionalmente, hora. */
@Composable
fun DateRow(title: String, millis: Long, withTime: Boolean, onChange: (Long) -> Unit) {
    var pickingDate by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }
    FormRow {
        Text(title, Modifier.weight(1f))
        DateChip(Formats.date(millis)) { pickingDate = true }
        if (withTime) DateChip(Formats.time(millis)) { pickingTime = true }
    }
    if (pickingDate) DateDialog(millis, { pickingDate = false }, onChange)
    if (pickingTime) TimeDialog(millis, { pickingTime = false }, onChange)
}

/**
 * Fecha, hora de inicio y hora de término de una cita. Al mover el inicio, el término se mueve
 * igual, para conservar la duración.
 */
@Composable
fun ScheduleRows(start: Long, end: Long, onChange: (start: Long, end: Long) -> Unit) {
    var pickingEnd by remember { mutableStateOf(false) }
    DateRow("Fecha e inicio", start, withTime = true) { onChange(it, end + (it - start)) }
    FormDivider()
    FormRow {
        Text("Término", Modifier.weight(1f))
        DateChip(Formats.time(end)) { pickingEnd = true }
    }
    if (end <= start) {
        Text(
            "La hora de término debe ser posterior a la de inicio.", Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            style = MaterialTheme.typography.bodySmall, color = Girly.Danger,
        )
    }
    if (pickingEnd) {
        // Solo se elige la hora: el día es el de la cita
        TimeDialog(end, { pickingEnd = false }) { onChange(start, it.atLocal().with(start.toLocalDate()).toInstant().toEpochMilli()) }
    }
}

@Composable
private fun DateChip(text: String, onClick: () -> Unit) {
    Text(
        text,
        Modifier.clip(RoundedCornerShape(10.dp)).background(Girly.Blush)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        color = Girly.DeepRose, maxLines = 1,
    )
}

private fun Long.atLocal() = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(millis: Long, onDismiss: () -> Unit, onChange: (Long) -> Unit) {
    // El selector trabaja con días en UTC
    val state = rememberDatePickerState(millis.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let {
                    val day = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    onChange(millis.atLocal().with(day).toInstant().toEpochMilli())
                }
                onDismiss()
            }) { Text("Aceptar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    ) { DatePicker(state) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(millis: Long, onDismiss: () -> Unit, onChange: (Long) -> Unit) {
    val time = millis.atLocal().toLocalTime()
    val state = rememberTimePickerState(time.hour, time.minute, is24Hour = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hora") },
        text = { Box(Modifier.fillMaxWidth(), Alignment.Center) { TimePicker(state) } },
        confirmButton = {
            TextButton(onClick = {
                onChange(millis.atLocal().with(LocalTime.of(state.hour, state.minute)).toInstant().toEpochMilli())
                onDismiss()
            }) { Text("Aceptar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
