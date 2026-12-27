package com.luisdevlandez.agendagps.util

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.edit
import com.luisdevlandez.agendagps.MainActivity
import com.luisdevlandez.agendagps.R
import com.luisdevlandez.agendagps.data.Appointment
import com.luisdevlandez.agendagps.data.Client
import com.luisdevlandez.agendagps.data.MessageGroup
import com.luisdevlandez.agendagps.data.toLocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.MonthDay
import java.time.YearMonth
import java.time.ZoneId

/**
 * Recordatorios programados en este teléfono: 24 h y 30 min antes de cada cita, y los
 * cumpleaños a las 9:00. Se guardan en el teléfono porque Android borra las alarmas al reiniciar.
 */
object Reminders {
    private const val CHANNEL = "recordatorios"
    private const val HOUR = 60 * 60 * 1000L
    private const val MINUTE = 60 * 1000L

    data class Pending(val before24h: Boolean, val before30m: Boolean)

    /** `until`: después de esa hora ya no tiene sentido avisar. `birthday`: día y mes, se repite cada año. */
    private data class Reminder(
        val title: String, val body: String, val at: Long, val until: Long, val birthday: MonthDay? = null,
    ) {
        fun toJson(): String = JSONObject()
            .put("title", title).put("body", body).put("at", at).put("until", until)
            .apply { birthday?.let { put("birthday", it.toString()) } }.toString()

        companion object {
            fun from(json: String): Reminder? = runCatching {
                val o = JSONObject(json)
                Reminder(
                    o.getString("title"), o.getString("body"), o.getLong("at"), o.getLong("until"),
                    o.optString("birthday").takeIf { it.isNotEmpty() }?.let(MonthDay::parse),
                )
            }.getOrNull()
        }
    }

    private fun store(context: Context): SharedPreferences =
        context.getSharedPreferences("recordatorios", Context.MODE_PRIVATE)

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, "Recordatorios", NotificationManager.IMPORTANCE_HIGH)
        channel.description = "Citas próximas y cumpleaños de clientas"
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    // MARK: Citas

    fun schedule(context: Context, appointment: Appointment, before24h: Boolean, before30m: Boolean) {
        cancel(context, appointment.id)
        val now = System.currentTimeMillis()
        val time = Formats.time(appointment.date)

        val at24h = appointment.date - 24 * HOUR
        if (before24h && at24h > now) {
            save(context, "${appointment.id}-24h", Reminder(
                title = "¡Cita de mañana con: ${appointment.clientName}!",
                body = "Recuerda: Mañana a las $time tienes un servicio de ${appointment.serviceName}.",
                // Si el teléfono estuvo apagado, "mañana" deja de ser cierto al cambiar el día
                at = at24h, until = startOfDay(appointment.date.toLocalDate()),
            ))
        }
        val at30m = appointment.date - 30 * MINUTE
        if (before30m && at30m > now) {
            save(context, "${appointment.id}-30m", Reminder(
                title = "Cita en seguida: ${appointment.clientName}",
                body = Formats.sentence("Tienes un servicio de ${appointment.serviceName} a las $time"),
                at = at30m, until = appointment.date,
            ))
        }
    }

    fun pending(context: Context, appointmentId: String): Pending {
        val store = store(context)
        return Pending(store.contains("$appointmentId-24h"), store.contains("$appointmentId-30m"))
    }

    fun cancel(context: Context, appointmentId: String) {
        remove(context, "$appointmentId-24h")
        remove(context, "$appointmentId-30m")
    }

    // MARK: Cumpleaños

    fun scheduleBirthday(context: Context, client: Client) {
        val key = "${client.id}-birthday"
        remove(context, key)
        val day = client.birthday?.toLocalDate() ?: return
        val birthday = MonthDay.of(day.month, day.dayOfMonth)
        val at = nextBirthday(birthday)
        save(context, key, Reminder(
            title = "¡Cumpleaños de clienta! 🎂",
            body = "Es el cumpleaños de ${client.name}. Envíale un bonito mensaje.",
            at = at, until = at + 15 * HOUR, birthday = birthday,
        ))
    }

    fun cancelBirthday(context: Context, clientId: String) = remove(context, "$clientId-birthday")

    /** Próximo cumpleaños a las 9:00. Quien nació un 29 de febrero se avisa el 28 si el año no es bisiesto. */
    fun nextBirthday(birthday: MonthDay, now: Long = System.currentTimeMillis()): Long {
        val zone = ZoneId.systemDefault()
        val year = now.toLocalDate().year
        return generateSequence(year) { it + 1 }
            .map { birthday.atYear(it).atTime(LocalTime.of(9, 0)).atZone(zone).toInstant().toEpochMilli() }
            .first { it > now }
    }

    // MARK: Cumpleañeras del mes

    private const val MONTHLY = "cumpleaneras"

    private fun monthlyStore(context: Context): SharedPreferences =
        context.getSharedPreferences("cumpleaneras", Context.MODE_PRIVATE)

    /**
     * Aviso el día 1 de cada mes a las 9:00 con las cumpleañeras. Guarda el texto de cada mes,
     * porque al sonar la alarma la app puede estar cerrada y sin conexión.
     */
    fun updateMonthlyBirthdays(context: Context, clients: List<Client>) {
        val summaries = (1..12).mapNotNull { month -> MessageGroup.birthdaySummary(month, clients)?.let { "$month" to it } }.toMap()
        val store = monthlyStore(context)
        if (summaries == store.all.filterKeys { it != "at" }) return
        val at = store.getLong("at", 0).takeIf { it > 0 } ?: nextFirstOfMonth()
        store.edit {
            clear()
            summaries.forEach { (month, text) -> putString(month, text) }
            if (summaries.isNotEmpty()) putLong("at", at)
        }
        if (summaries.isEmpty()) {
            context.getSystemService(AlarmManager::class.java).cancel(alarmIntent(context, MONTHLY))
        } else {
            setAlarm(context, MONTHLY, at)
        }
    }

    /** Si el teléfono estuvo apagado el día 1, avisa al encenderlo, siempre que siga siendo ese mes. */
    private fun checkMonthly(context: Context) {
        val store = monthlyStore(context)
        val at = store.getLong("at", 0).takeIf { it > 0 } ?: return
        val now = System.currentTimeMillis()
        if (at > now) return setAlarm(context, MONTHLY, at)

        val month = at.toLocalDate()
        val summary = store.getString("${month.monthValue}", null)
        if (summary != null && YearMonth.from(month) == YearMonth.now()) {
            val title = "🎂 Cumpleañeras de ${Formats.monthName(month.monthValue)}"
            val body = "$summary. Toca para felicitarlas."
            DeliveredNotifications.add(context, MONTHLY, title, body)
            show(context, MONTHLY, title, body, Intent(context, MainActivity::class.java).putExtra(MainActivity.OPEN_BIRTHDAYS, true))
        }
        val next = nextFirstOfMonth()
        store.edit { putLong("at", next) }
        setAlarm(context, MONTHLY, next)
    }

    fun nextFirstOfMonth(now: Long = System.currentTimeMillis()): Long =
        generateSequence(YearMonth.from(now.toLocalDate())) { it.plusMonths(1) }
            .map { it.atDay(1).atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }
            .first { it > now }

    // MARK: Alarmas

    private fun startOfDay(day: LocalDate): Long = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun save(context: Context, key: String, reminder: Reminder) {
        store(context).edit { putString(key, reminder.toJson()) }
        setAlarm(context, key, reminder.at)
    }

    private fun remove(context: Context, key: String) {
        store(context).edit { remove(key) }
        context.getSystemService(AlarmManager::class.java).cancel(alarmIntent(context, key))
    }

    private fun setAlarm(context: Context, key: String, at: Long) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = alarmIntent(context, key)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        }
    }

    // La dirección distingue cada alarma: sin ella, todas compartirían el mismo PendingIntent
    private fun alarmIntent(context: Context, key: String): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, ReminderReceiver::class.java).setData(Uri.fromParts("recordatorio", key, null)),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Suena un recordatorio: se muestra y se quita; los cumpleaños se programan para el año siguiente. */
    fun fire(context: Context, key: String) {
        if (key == MONTHLY) return checkMonthly(context)
        val reminder = store(context).getString(key, null)?.let(Reminder::from) ?: return
        // Ya se mostró al restaurar y quedó programado para más adelante
        if (reminder.at > System.currentTimeMillis() + MINUTE) return
        // Los cumpleaños no se guardan en la pestaña de notificaciones, igual que en iOS
        if (reminder.birthday == null) DeliveredNotifications.add(context, key, reminder.title, reminder.body)
        show(context, key, reminder.title, reminder.body, Intent(context, MainActivity::class.java))
        finish(context, key, reminder)
    }

    private fun finish(context: Context, key: String, reminder: Reminder) {
        val birthday = reminder.birthday
        if (birthday == null) {
            remove(context, key)
        } else {
            val at = nextBirthday(birthday)
            save(context, key, reminder.copy(at = at, until = at + 15 * HOUR))
        }
    }

    /** Android olvida las alarmas al reiniciar, al actualizar la app o al detenerla a la fuerza. */
    fun restoreAll(context: Context) {
        checkMonthly(context)
        val now = System.currentTimeMillis()
        for ((key, value) in store(context).all) {
            val reminder = (value as? String)?.let(Reminder::from) ?: continue
            when {
                reminder.at > now -> setAlarm(context, key, reminder.at)
                reminder.until > now -> fire(context, key)
                else -> finish(context, key, reminder)
            }
        }
    }

    /** Aviso inmediato, que también queda en la pestaña "Notificaciones". */
    fun showNow(context: Context, key: String, title: String, body: String) {
        DeliveredNotifications.add(context, key, title, body)
        show(context, key, title, body, Intent(context, MainActivity::class.java))
    }

    private fun show(context: Context, key: String, title: String, body: String, target: Intent) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val open = PendingIntent.getActivity(
            // Cada destino necesita su propio número, o compartirían el mismo PendingIntent
            context, if (key == MONTHLY) 1 else 0, target, PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.rosa))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(key, 1, notification)
    }
}

/** Recordatorios ya mostrados, para la pestaña "Notificaciones". */
object DeliveredNotifications {
    data class Item(val id: String, val title: String, val body: String, val date: Long)

    private const val MAX = 50
    private val state = MutableStateFlow<List<Item>?>(null)

    private fun store(context: Context) = context.getSharedPreferences("notificaciones", Context.MODE_PRIVATE)

    fun items(context: Context): StateFlow<List<Item>?> {
        if (state.value == null) state.value = load(context)
        return state
    }

    fun add(context: Context, key: String, title: String, body: String) {
        val now = System.currentTimeMillis()
        save(context, (listOf(Item("$key-$now", title, body, now)) + load(context)).take(MAX))
    }

    fun delete(context: Context, id: String) = save(context, load(context).filter { it.id != id })

    private fun load(context: Context): List<Item> = runCatching {
        val array = JSONArray(store(context).getString("lista", "[]"))
        List(array.length()) { i ->
            array.getJSONObject(i).run { Item(getString("id"), getString("title"), getString("body"), getLong("date")) }
        }
    }.getOrDefault(emptyList())

    private fun save(context: Context, items: List<Item>) {
        val array = JSONArray()
        items.forEach { array.put(JSONObject().put("id", it.id).put("title", it.title).put("body", it.body).put("date", it.date)) }
        store(context).edit { putString("lista", array.toString()) }
        state.value = items
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        intent.data?.schemeSpecificPart?.let { Reminders.fire(context, it) }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            Reminders.restoreAll(context)
        }
    }
}
