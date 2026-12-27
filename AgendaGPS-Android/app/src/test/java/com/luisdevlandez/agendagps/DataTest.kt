package com.luisdevlandez.agendagps

import com.google.firebase.Timestamp
import com.luisdevlandez.agendagps.data.*
import com.luisdevlandez.agendagps.util.Reminders
import com.luisdevlandez.agendagps.util.WhatsApp
import com.luisdevlandez.agendagps.util.toPriceOrNull
import org.junit.Assert.*
import org.junit.Test
import java.time.*
import java.util.Date

/** Los mismos casos que se comprobaron en iOS: las dos apps comparten los datos. */
class DataTest {
    private fun client(name: String, stamps: Int = 0) = Client("1", name, "4490000000", stamps = stamps)

    @Test fun ordenYBusqueda() {
        val all = listOf("Óscar", "nora", "Ñandú", "beatriz", " Carla", "Álvaro", "ana López", "Zoe", "Ana Beltrán").map(::client)
        val sorted = all.sortedByName()
        assertEquals(listOf("Álvaro", "Ana Beltrán", "ana López", "beatriz", " Carla", "nora", "Ñandú", "Óscar", "Zoe"), sorted.map { it.name })
        fun search(q: String) = sorted.matching(q).map { it.name }
        assertEquals(9, search("  ").size)
        assertEquals(listOf("Álvaro"), search("alvaro"))
        assertEquals(listOf("ana López"), search("LOPEZ ana"))
        assertEquals(listOf("Ñandú"), search("nandu"))
        assertTrue(search("xyz").isEmpty())
        val two = listOf(client("Ana 2").copy(phone = "(449) 123-4567"), client("Eva").copy(id = "2", phone = "5550001"))
        fun both(q: String) = two.matchingNameOrPhone(q).map { it.name }
        assertEquals(listOf("Ana 2"), both("449 123")); assertEquals(listOf("Eva"), both("eva")); assertEquals(2, both("").size)
        assertTrue(both("999").isEmpty())
        listOf("4567", "(449) 123-45", "+52 449 123 4567", "1234567").forEach { assertEquals(it, listOf("Ana 2"), both(it)) }
        assertEquals(listOf("Ana 2"), both("ana 2")); assertTrue(both("eva 5").isEmpty()) // Con letras no busca en el teléfono
    }

    @Test fun leeClientaDeIosYDeAndroidAnterior() {
        val ios = Client.from("12", mapOf(
            "id" to 12L, "name" to "Ana", "phone" to "449", "stamps" to 3L, "birthday" to Timestamp(Date(1_000_000_000_000)),
            "iosLocalImage" to "x.jpg",
            "hairDiagnosis" to mapOf("hairType" to "rizado", "condition" to "danado", "length" to "otro", "chemicalProcesses" to listOf("Keratina"), "hasDye" to true),
        ))
        assertEquals(1_000_000_000_000, ios.birthday)
        assertEquals(listOf(HairCondition.DANADO), ios.hairDiagnosis?.conditions) // Formato anterior: una sola
        assertNull(ios.hairDiagnosis?.length) // Un valor desconocido no impide cargar
        assertEquals(listOf("Tinte"), ios.hairDiagnosis?.previousTreatments)

        val old = Client.from("3", mapOf("id" to 3L, "name" to "Eva", "phone" to "1", "email" to "", "notes" to "", "stamps" to 0L, "imageUri" to null))
        assertNull(old.email)
        assertNull(old.notes)
    }

    @Test fun diagnosticoIdaYVuelta() {
        val d = HairDiagnosis(HairType.LACIO, HairLength.BRA, HairThickness.FINO, listOf(HairCondition.RESECO, HairCondition.POROSO), listOf("Botox"), hasBleach = true, bleachNotes = "Polvo azul", recommendations = "Mascarilla", updatedAt = 1_700_000_000_000)
        assertEquals(d, HairDiagnosis.from(d.toFields()))
        assertFalse("homeProducts" in d.toFields())
        assertEquals("reseco", d.toFields()["condition"]) // Para versiones sin actualizar
        assertEquals(listOf("Decoloración: Polvo azul"), d.previousTreatments)
        assertFalse("bleachNotes" in d.copy(hasBleach = false).toFields())
        assertTrue(HairDiagnosis.from(mapOf("conditions" to emptyList<String>(), "condition" to "reseco")).conditions.isEmpty())
    }

    @Test fun gruposDeMensajes() {
        val zone = ZoneId.systemDefault(); val today = LocalDate.of(2026, 12, 26)
        fun ms(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        fun c(id: String, name: String, birthday: Long?) = Client(id, name, "4490000000", birthday = birthday)
        val clients = listOf(c("1", "Ana López", ms(1990, 12, 20)), c("2", "Eva Ruiz", ms(1985, 12, 3)), c("3", "Luz", ms(1999, 1, 5)), c("4", "Mar", null))
        fun a(client: String, date: Long, status: String? = null) = Appointment("x$date", client, serviceName = "C", price = 1.0, date = date, status = status)
        val appointments = listOf(a("1", ms(2026, 12, 1)), a("2", ms(2026, 8, 1)), a("3", ms(2027, 1, 9)), a("4", ms(2026, 12, 20), "Cancelled"))
        fun ids(g: MessageGroup) = g.members(clients, appointments, today).map { it.id }
        assertEquals(listOf("1", "2", "3", "4"), ids(MessageGroup.ALL))
        assertEquals(listOf("2", "1"), ids(MessageGroup.BIRTHDAYS)) // Por día
        assertEquals(listOf("2", "4"), ids(MessageGroup.INACTIVE))  // Sin contar canceladas ni a quien tiene cita próxima
        assertEquals("Eva (día 3), Ana (día 20)", MessageGroup.birthdaySummary(12, clients))
        assertNull(MessageGroup.birthdaySummary(5, clients))
        assertTrue(MessageGroup.birthdaySummary(12, List(6) { clients[0] })!!.endsWith(" y 3 más"))
        fun h(m: Int, d: Int, h: Int, y: Int = 2026) = LocalDateTime.of(y, m, d, h, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(h(1, 1, 9, 2027), Reminders.nextFirstOfMonth(h(12, 26, 10)))
        assertEquals(h(12, 1, 9), Reminders.nextFirstOfMonth(h(12, 1, 8)))
    }

    @Test fun edad() {
        assertEquals(33, ageOn(LocalDate.of(1992, 12, 27), LocalDate.of(2026, 12, 26)))
        assertEquals(34, ageOn(LocalDate.of(1992, 12, 27), LocalDate.of(2026, 12, 27)))
        assertNull(client("Ana").copy(birthday = System.currentTimeMillis()).ageText)
    }

    @Test fun leeCitas() {
        val a = Appointment.from("7", mapOf(
            "id" to 7L, "clientId" to 3L, "serviceType" to "Color", "cost" to 500L, "date" to 1_800_000_000_000L, "endDate" to 0L,
            "status" to "Completed", "notes" to "", "stampClientId" to "3", "treatments" to mapOf("bleach" to "Polvo azul"),
            "colorFormula" to mapOf("brand" to "Marca X", "shades" to "7.1 + 8.0"),
        ))!!
        assertEquals("3", a.clientId)
        assertEquals(500.0, a.price, 0.0)
        assertTrue(a.isCompleted)
        assertNull(a.endDate)
        assertEquals(listOf("Decoloración" to "Polvo azul"), a.treatments?.entries)
        assertEquals("Marca X · 7.1 + 8.0", a.colorFormula?.summary)
        assertNull(Appointment.from("8", mapOf("clientId" to 1L)))
        assertNull(Appointment.from("9", mapOf("date" to 1L, "treatments" to "raro"))!!.treatments)
    }

    @Test fun tratamientosVaciosNoSeGuardan() {
        assertNull(Treatments(" ", "", "\n").cleaned())
        assertEquals(mapOf("dye" to "7.1 + 20 vol"), Treatments("  7.1 + 20 vol \n", " ").cleaned()?.toFields())
        assertNull(ColorFormula(brand = "  ").cleaned())
        assertNull(ColorFormula(grams = "5").summary)
    }

    @Test fun sellos() {
        val cards = mutableMapOf("3" to 4, "9" to 6)
        fun Appointment.set(done: Boolean): Appointment {
            val change = stampChange(done) { cards[it] }
            change?.let { (id, delta) -> cards[id] = cards.getValue(id) + delta }
            return copy(stampClientId = if (done) change?.first ?: stampClientId else null)
        }
        var a = Appointment("1", "3", serviceName = "C", price = 1.0, date = 1)
        a = a.set(true); assertEquals(5, cards["3"])
        a = a.set(true); assertEquals(5, cards["3"])                  // No se duplica
        a = a.set(false); assertEquals(4, cards["3"])                 // Se devuelve
        a = a.set(true).copy(clientId = "9").set(false)
        assertEquals(4, cards["3"]); assertEquals(6, cards["9"])      // Se quita a quien lo recibió
        val full = Appointment("2", "9", serviceName = "C", price = 1.0, date = 1).set(true)
        assertNull(full.stampClientId); assertEquals(6, cards["9"])   // Tarjeta completa
        assertNull(Appointment("3", "borrada", serviceName = "C", price = 1.0, date = 1).set(true).stampClientId)
    }

    @Test fun estadisticas() {
        val zone = ZoneId.of("America/Mexico_City")
        fun at(month: Int) = LocalDate.of(2026, month, 10).atStartOfDay(zone).toInstant().toEpochMilli()
        fun s(id: String, r: Int, result: String?, comfort: String?, month: Int, liked: String? = null) = Survey.from(id, mapOf(
            "status" to "answered", "firstName" to "María", "serviceName" to "Corte", "answeredAt" to Timestamp(Date(at(month))),
            "answers" to mapOf("atencion" to r.toLong(), "servicio" to result, "cita" to comfort, "gusto" to liked),
        ))
        val stats = SurveyStats(listOf(
            s("a", 5, "encanto", "consentida", 12, "El color"), s("b", 4, "satisfecha", "comoda", 12), s("c", 5, "encanto", "consentida", 11, "El masaje"),
            s("d", 3, "puedeMejorar", "podriaMejorar", 10), s("e", 5, null, null, 9), Survey.from("p", mapOf("status" to "pending")),
        ), zone)
        assertEquals(6, stats.sentCount); assertEquals(5, stats.answeredCount)
        assertEquals(4.4, stats.average, 0.001); assertEquals(0.75, stats.satisfiedRate!!, 0.001)
        assertEquals(listOf(3, 1, 1, 0, 0), stats.attention.map { it.count })
        assertEquals(listOf(2, 1, 1, 0), stats.results.map { it.count })
        assertEquals(listOf(2, 1, 1), stats.comfort.map { it.count })
        assertEquals((9..12).map { YearMonth.of(2026, it) }, stats.monthly.map { it.month })
        assertEquals(4.5, stats.monthly.last().average, 0.001)
        assertEquals(listOf("El color", "El masaje"), stats.liked.map { it.text })
        assertNull(SurveyStats(emptyList()).satisfiedRate)
    }

    @Test fun whatsapp() {
        assertEquals("524491234567", WhatsApp.normalizedPhone("(449) 123-4567"))
        assertEquals("15551234567", WhatsApp.normalizedPhone("+1 555 123 4567"))
        assertFalse(WhatsApp.canSend("—")); assertFalse(WhatsApp.canSend(null))
        assertEquals("https://wa.me/52?text=a%20%26%20b%3F%C3%B1%0A", WhatsApp.link("a & b?ñ\n", "52"))
        val message = WhatsApp.loyaltyCardMessage(client("Ana López", 5))
        assertTrue(message.startsWith("¡Hola Ana! ✨\n\nAsí va")); assertTrue("💖💖💖💖💖🤍" in message); assertTrue("falta 1 sello" in message)
    }

    @Test fun empalmes() {
        fun h(x: Double) = (x * 3_600_000).toLong()
        fun c(id: String, start: Double, end: Double?, status: String? = null) =
            Appointment(id, "1", serviceName = "C", price = 1.0, date = h(start), endDate = end?.let(::h), status = status)
        val all = listOf(c("a", 10.0, 12.0), c("b", 14.0, null), c("c", 16.0, 16.0), c("d", 18.0, 20.0, "Cancelled"))
        fun o(start: Double, end: Double, id: String? = null) = all.overlapping(h(start), h(end), id)?.id
        listOf(11.0 to 13.0, 9.0 to 10.5, 10.5 to 11.0, 9.0 to 13.0, 10.0 to 12.0).forEach { (s, e) -> assertEquals("a", o(s, e)) }
        assertNull(o(12.0, 13.0)); assertNull(o(9.0, 10.0)) // Contiguas: no se empalman
        assertNull(o(11.0, 13.0, "a"))                     // No choca consigo misma
        assertEquals("b", o(13.5, 14.5)); assertNull(o(14.5, 15.0)) // Sin término: cuenta su inicio
        assertEquals("c", o(15.5, 16.5)); assertNull(o(18.0, 19.0)) // Término mal guardado; cancelada
        assertNull(all.overlapping(h(9.0) + 45_000, h(10.0) + 45_000, null)) // Los segundos no cuentan
        assertNull(c("x", 10.0, 10.0).validEndDate)
    }

    @Test fun precios() {
        assertEquals(1500.0, "1500".toPriceOrNull()!!, 0.0)
        assertEquals(1500.0, "1,500".toPriceOrNull()!!, 0.0)
        assertEquals(1500.5, "$1,500.50".toPriceOrNull()!!, 0.0)
        assertEquals(80.5, "80,5".toPriceOrNull()!!, 0.0)
        listOf("", "abc", "-5", "NaN", "1.2.3").forEach { assertNull(it, it.toPriceOrNull()) }
    }

    @Test fun proximoCumpleanos() {
        val zone = ZoneId.systemDefault()
        fun ms(y: Int, m: Int, d: Int, h: Int) = LocalDateTime.of(y, m, d, h, 0).atZone(zone).toInstant().toEpochMilli()
        val day = MonthDay.of(3, 10)
        assertEquals(ms(2026, 3, 10, 9), Reminders.nextBirthday(day, ms(2026, 3, 10, 8)))
        assertEquals(ms(2027, 3, 10, 9), Reminders.nextBirthday(day, ms(2026, 3, 10, 9)))
        assertEquals(ms(2027, 2, 28, 9), Reminders.nextBirthday(MonthDay.of(2, 29), ms(2026, 5, 1, 0)))
    }
}
