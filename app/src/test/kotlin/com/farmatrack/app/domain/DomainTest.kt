package com.farmatrack.app.domain

import com.farmatrack.app.data.db.Days
import com.farmatrack.app.data.db.DoseLog
import com.farmatrack.app.data.db.DoseStatus
import com.farmatrack.app.data.db.MedForm
import com.farmatrack.app.data.db.Medication
import com.farmatrack.app.data.db.Severity
import com.farmatrack.app.data.db.SideEffect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

class DomainTest {
    private val zone = ZoneOffset.UTC
    private val monday = LocalDate.of(2026, 11, 2)

    private fun med(
        id: Long = 1,
        times: List<LocalTime> = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)),
        dose: Double = 1.0,
        stock: Double = 30.0,
        mask: Int = Days.ALL,
        start: LocalDate = monday.minusDays(30),
        perBox: Int? = 30,
        price: Long? = 3990_00,
        lowDays: Int = 7,
    ) = Medication(
        id = id,
        name = "Med$id",
        strength = "10 mg",
        form = MedForm.TABLET,
        doseAmount = dose,
        times = times,
        daysMask = mask,
        startDate = start,
        stock = stock,
        unitsPerBox = perBox,
        boxPrice = price,
        lowStockDays = lowDays,
        createdAt = start.atStartOfDay(zone).toInstant(),
    )

    private fun taken(medId: Long, date: LocalDate, hour: Int, minute: Int = 0) =
        DoseLog(
            medicationId = medId,
            date = date,
            minuteOfDay = hour * 60 + minute,
            status = DoseStatus.TAKEN,
            actionAt = date.atTime(hour, minute).toInstant(zone),
            amount = 1.0,
        )

    @Test
    fun dayPeriodsSplitMorningAfternoonNight() {
        assertEquals(DayPeriod.MORNING, DayPeriod.of(LocalTime.of(5, 0)))
        assertEquals(DayPeriod.MORNING, DayPeriod.of(LocalTime.of(11, 59)))
        assertEquals(DayPeriod.AFTERNOON, DayPeriod.of(LocalTime.of(12, 0)))
        assertEquals(DayPeriod.AFTERNOON, DayPeriod.of(LocalTime.of(18, 59)))
        assertEquals(DayPeriod.NIGHT, DayPeriod.of(LocalTime.of(19, 0)))
        assertEquals(DayPeriod.NIGHT, DayPeriod.of(LocalTime.of(2, 0)))
    }

    @Test
    fun scheduleRespectsDaysOfWeekAndDates() {
        val mask = Days.bit(DayOfWeek.MONDAY) or Days.bit(DayOfWeek.FRIDAY)
        val m = med(mask = mask, start = monday)
        assertTrue(Schedule.isScheduledOn(m, monday))
        assertTrue(!Schedule.isScheduledOn(m, monday.plusDays(1)))
        assertTrue(!Schedule.isScheduledOn(m, monday.minusDays(3)))
        val ended = m.copy(endDate = monday.plusDays(2))
        assertTrue(!Schedule.isScheduledOn(ended, monday.plusDays(4)))
    }

    @Test
    fun doseStatesPendingLateTaken() {
        val m = med()
        val now = LocalDateTime.of(monday, LocalTime.of(9, 0))
        val items = Schedule.itemsOn(listOf(m), listOf(), monday, now)
        assertEquals(DoseState.LATE, items[0].state)
        assertEquals(DoseState.PENDING, items[1].state)
        val withLog = Schedule.itemsOn(listOf(m), listOf(taken(1, monday, 8)), monday, now)
        assertEquals(DoseState.TAKEN, withLog[0].state)
    }

    @Test
    fun nextDoseSkipsLoggedAndGroupsSameMinute() {
        val a = med(id = 1)
        val b = med(id = 2, times = listOf(LocalTime.of(20, 0)))
        val now = LocalDateTime.of(monday, LocalTime.of(9, 0))
        val next = Schedule.nextDoses(listOf(a, b), emptyList(), now)
        assertEquals(2, next.size)
        assertEquals(LocalTime.of(20, 0), next.first().time)
        // Si la toma de las 20:00 de "a" ya se registró, solo queda la de "b".
        val logs = listOf(taken(1, monday, 20))
        assertEquals(listOf(2L), Schedule.nextDoses(listOf(a, b), logs, now).map { it.medication.id })
        // Después de las 20:00 pasa al día siguiente.
        val late = LocalDateTime.of(monday, LocalTime.of(21, 0))
        assertEquals(monday.plusDays(1), Schedule.nextDoses(listOf(a, b), logs, late).first().date)
    }

    @Test
    fun stockDaysAndMonthlyCost() {
        // 2 comprimidos al día, 30 en casa → 15 días; 60 al mes = 2 cajas de $3.990.
        val status = StockCalculator.status(med(stock = 30.0), monday)
        assertEquals(2.0, status.dailyUse, 1e-9)
        assertEquals(15, status.daysLeft)
        assertEquals(monday.plusDays(14), status.runOutDate)
        assertEquals(StockLevel.OK, status.level)
        assertEquals(7980_00L, status.monthlyCost)
        assertEquals(2.0, status.boxesPerMonth!!, 1e-9)
    }

    @Test
    fun stockLevelsLowAndOut() {
        assertEquals(StockLevel.LOW, StockCalculator.status(med(stock = 14.0), monday).level)
        assertEquals(StockLevel.OUT, StockCalculator.status(med(stock = 0.5), monday).level)
        assertEquals(StockLevel.NO_SCHEDULE, StockCalculator.status(med(times = emptyList()), monday).level)
        // Medio comprimido una vez al día y 3 días a la semana: 0,5 × 3 / 7 por día.
        val mask = Days.bit(DayOfWeek.MONDAY) or Days.bit(DayOfWeek.WEDNESDAY) or Days.bit(DayOfWeek.FRIDAY)
        val partial = med(times = listOf(LocalTime.of(8, 0)), dose = 0.5, stock = 3.0, mask = mask)
        assertEquals(14, StockCalculator.status(partial, monday).daysLeft)
        assertNull(StockCalculator.status(med(price = null), monday).monthlyCost)
    }

    @Test
    fun afterDoseNeverNegativeAndRounds() {
        assertEquals(0.0, StockCalculator.afterDose(0.5, 1.0), 0.0)
        assertEquals(2.5, StockCalculator.afterDose(3.0, 0.5), 0.0)
        assertEquals(0.7, StockCalculator.afterDose(0.95, 0.25), 0.0)
    }

    @Test
    fun adherenceForDayAndRange() {
        val m = med()
        val logs = listOf(taken(1, monday, 8))
        val today = Adherence.forDay(listOf(m), logs, monday)
        assertEquals(2, today.expected)
        assertEquals(1, today.taken)
        assertEquals(50, today.percent)

        // Rango de 2 días visto el martes a las 10:00: lunes 8 y 20 + martes 8 = 3 esperadas.
        val now = LocalDateTime.of(monday.plusDays(1), LocalTime.of(10, 0))
        val range = Adherence.forRange(listOf(m), logs + taken(1, monday.plusDays(1), 8), monday, monday.plusDays(1), now, zone)
        assertEquals(3, range.expected)
        assertEquals(2, range.taken)
        assertEquals(1, range.missed)
    }

    @Test
    fun adherenceIgnoresDaysBeforeRegistration() {
        val created = monday.atTime(12, 0).toInstant(zone)
        val m = med(start = monday.minusDays(10)).copy(createdAt = created)
        val now = LocalDateTime.of(monday, LocalTime.of(21, 0))
        val stats = Adherence.forRange(listOf(m), emptyList(), monday.minusDays(10), monday, now, zone)
        assertEquals(2, stats.expected)
    }

    @Test
    fun adherenceKeepsLogsAfterScheduleChange() {
        val m = med(times = listOf(LocalTime.of(9, 0)))
        val now = LocalDateTime.of(monday, LocalTime.of(23, 0))
        val stats = Adherence.forRange(listOf(m), listOf(taken(1, monday, 8)), monday, monday, now, zone)
        assertEquals(2, stats.expected)
        assertEquals(1, stats.taken)
    }

    @Test
    fun quantitiesFormatAndParse() {
        assertEquals("½", Quantities.format(0.5))
        assertEquals("1½", Quantities.format(1.5))
        assertEquals("2", Quantities.format(2.0))
        assertEquals("2,3", Quantities.format(2.3))
        assertEquals("1 comprimido", Quantities.withUnit(1.0, MedForm.TABLET))
        assertEquals("½ comprimido", Quantities.withUnit(0.5, MedForm.TABLET))
        assertEquals("3 cápsulas", Quantities.withUnit(3.0, MedForm.CAPSULE))
        assertEquals(1.5, Quantities.parse("1,5")!!, 0.0)
        assertEquals(0.5, Quantities.parse("1/2")!!, 0.0)
        assertEquals(1.5, Quantities.parse("1½")!!, 0.0)
        assertNull(Quantities.parse("abc"))
    }

    @Test
    fun moneyFormatChileanPesosAndCents() {
        val clp = MoneyFormat("CLP")
        assertTrue(clp.format(24990_00).contains("24.990"))
        assertEquals(24990_00L, clp.parse("$24.990"))
        assertEquals(24990_00L, clp.parse("24990"))
        assertEquals("24990", clp.toInput(24990_00))
        // Cambiar de moneda no reinterpreta el número guardado.
        assertTrue(MoneyFormat("USD").format(24990_00).contains("24,990.00"))
        assertEquals("12,5", MoneyFormat("USD").toInput(1250))
        val usd = MoneyFormat("USD")
        assertEquals(1250L, usd.parse("12,50"))
        assertEquals(1250L, usd.parse("12.5"))
        assertEquals(1200L, usd.parse("12"))
        assertEquals(123456L, usd.parse("1.234,56"))
        assertNull(usd.parse(""))
    }

    @Test
    fun reportTextContainsAllSections() {
        val m = med()
        val now = LocalDateTime.of(monday, LocalTime.of(21, 0))
        val effect =
            SideEffect(
                id = 1,
                medicationId = 1,
                medicationName = "Med1 10 mg",
                symptom = "Náuseas",
                severity = Severity.MODERATE,
                notes = "tras la cena",
                occurredAt = monday.atTime(20, 30).toInstant(zone),
            )
        val profile = PatientProfile(name = "Ana Pérez", birthDate = LocalDate.of(1960, 5, 1), allergies = "Penicilina")
        val report = ReportBuilder.build(listOf(m), listOf(taken(1, monday, 8)), listOf(effect), profile, 2, now, zone)
        val text = ReportBuilder.toText(report, zone)
        assertTrue(text.contains("FICHA CLÍNICA"))
        assertTrue(text.contains("Ana Pérez · 66 años"))
        assertTrue(text.contains("Penicilina"))
        assertTrue(text.contains("Med1 10 mg"))
        assertTrue(text.contains("ADHERENCIA"))
        assertTrue(text.contains("Náuseas (Moderado)"))
        assertEquals(2, report.weekly.size)
    }
}
