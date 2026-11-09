package com.dosana.app.domain

import com.dosana.app.data.db.CheckIn
import com.dosana.app.data.db.DoseLog
import com.dosana.app.data.db.DoseStatus
import com.dosana.app.data.db.MeasureContext
import com.dosana.app.data.db.Measurement
import com.dosana.app.data.db.MeasurementType
import com.dosana.app.data.db.MedForm
import com.dosana.app.data.db.Medication
import com.dosana.app.data.db.ScheduleType
import com.dosana.app.data.db.Severity
import com.dosana.app.data.db.SideEffect
import com.dosana.app.data.db.TaperStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.Locale

/** Pruebas de las funciones de la versión Dosana: horarios flexibles, SOS, re-avisos, salud e idiomas. */
class FeaturesTest {
    private val zone = ZoneOffset.UTC
    private val monday = LocalDate.of(2026, 11, 2)

    @Before
    fun spanish() {
        Locale.setDefault(Locale.forLanguageTag("es-CL"))
    }

    private fun med(
        id: Long = 1,
        type: ScheduleType = ScheduleType.DAILY,
        times: List<LocalTime> = listOf(LocalTime.of(8, 0)),
        start: LocalDate = monday,
        dose: Double = 1.0,
        stock: Double = 30.0,
    ) = Medication(
        id = id,
        name = "Med$id",
        form = MedForm.TABLET,
        doseAmount = dose,
        times = times,
        startDate = start,
        stock = stock,
        scheduleType = type,
        createdAt = start.minusDays(30).atStartOfDay(zone).toInstant(),
    )

    private fun log(medId: Long, date: LocalDate, minute: Int, status: DoseStatus = DoseStatus.TAKEN, amount: Double = 1.0) =
        DoseLog(medicationId = medId, date = date, minuteOfDay = minute, status = status, actionAt = date.atStartOfDay(zone).plusMinutes(minute.toLong()).toInstant(), amount = amount)

    @Test
    fun everyNDaysAndCyclesFollowTheStartDate() {
        val weekly = med(type = ScheduleType.EVERY_N_DAYS).copy(intervalDays = 7)
        assertTrue(Schedule.isScheduledOn(weekly, monday))
        assertFalse(Schedule.isScheduledOn(weekly, monday.plusDays(3)))
        assertTrue(Schedule.isScheduledOn(weekly, monday.plusDays(14)))

        val pill = med(type = ScheduleType.CYCLE).copy(cycleOnDays = 21, cycleOffDays = 7)
        assertTrue(Schedule.isScheduledOn(pill, monday.plusDays(20)))
        assertFalse(Schedule.isScheduledOn(pill, monday.plusDays(21)))
        assertFalse(Schedule.isScheduledOn(pill, monday.plusDays(27)))
        assertTrue(Schedule.isScheduledOn(pill, monday.plusDays(28)))

        val prn = med(type = ScheduleType.AS_NEEDED, times = emptyList())
        assertFalse(Schedule.isScheduledOn(prn, monday))
        assertTrue(Schedule.dosesOn(listOf(prn), monday).isEmpty())
    }

    @Test
    fun perTimeDosesAndTaperingSetTheAmount() {
        val m =
            med(times = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)), dose = 4.0)
                .copy(
                    timeDoses = mapOf(LocalTime.of(20, 0) to 1.0),
                    taperSteps = listOf(TaperStep(monday.plusDays(7), 3.0), TaperStep(monday.plusDays(14), 2.0)),
                )
        assertEquals(4.0, Schedule.amountFor(m, monday, LocalTime.of(8, 0)), 1e-9)
        assertEquals(1.0, Schedule.amountFor(m, monday, LocalTime.of(20, 0)), 1e-9)
        assertEquals(3.0, Schedule.amountFor(m, monday.plusDays(8), LocalTime.of(8, 0)), 1e-9)
        assertEquals(2.0, Schedule.amountFor(m, monday.plusDays(30), LocalTime.of(8, 0)), 1e-9)
        assertEquals(2.0 + 1.0, StockCalculator.dailyUse(m, monday.plusDays(30)), 1e-9)
    }

    @Test
    fun stockForFlexibleSchedulesAndAsNeeded() {
        val weekly = med(type = ScheduleType.EVERY_N_DAYS, stock = 4.0).copy(intervalDays = 7)
        assertEquals(1.0 / 7, StockCalculator.dailyUse(weekly, monday), 1e-9)
        assertEquals(28, StockCalculator.status(weekly, monday).daysLeft)

        val cycle = med(type = ScheduleType.CYCLE).copy(cycleOnDays = 21, cycleOffDays = 7)
        assertEquals(0.75, StockCalculator.dailyUse(cycle, monday), 1e-9)

        val prn = med(id = 9, type = ScheduleType.AS_NEEDED, times = emptyList(), stock = 10.0, dose = 2.0)
        assertEquals(StockLevel.NO_SCHEDULE, StockCalculator.status(prn, monday).level)
        val logs = (0 until 6).map { log(9, monday.minusDays(it * 5L), 600, amount = 2.0) }
        val observed = StockCalculator.observedDailyUse(prn, logs, monday)
        assertEquals(12.0 / 30, observed!!, 1e-9)
        val status = StockCalculator.status(prn, monday, observed)
        assertTrue(status.estimatedFromHistory)
        assertEquals(25, status.daysLeft)
    }

    @Test
    fun asNeededDosesDoNotCountForAdherence() {
        val daily = med(id = 1)
        val prn = med(id = 2, type = ScheduleType.AS_NEEDED, times = emptyList())
        val now = LocalDateTime.of(monday, LocalTime.of(23, 0))
        val logs = listOf(log(1, monday, 480), log(2, monday, 600), log(2, monday, 900))
        val stats = Adherence.forRange(listOf(daily, prn), logs, monday, monday, now, zone)
        assertEquals(1, stats.expected)
        assertEquals(1, stats.taken)
        assertEquals(2, Schedule.asNeededTakenOn(prn, logs, monday).size)
    }

    @Test
    fun remindersRepeatUntilTheDoseIsLogged() {
        val m = med()
        val first = ReminderPlan.next(listOf(m), emptyList(), LocalDateTime.of(monday, LocalTime.of(7, 0)), everyMinutes = 15, count = 2)!!
        assertEquals(LocalTime.of(8, 0), first.at.toLocalTime())
        assertEquals(0, first.repeat)
        val second = ReminderPlan.next(listOf(m), emptyList(), first.at, everyMinutes = 15, count = 2)!!
        assertEquals(LocalTime.of(8, 15), second.at.toLocalTime())
        assertEquals(1, second.repeat)
        val third = ReminderPlan.next(listOf(m), emptyList(), second.at, 15, 2)!!
        assertEquals(LocalTime.of(8, 30), third.at.toLocalTime())
        // Después del último re-aviso, la siguiente alarma es la toma de mañana.
        val after = ReminderPlan.next(listOf(m), emptyList(), third.at, 15, 2)!!
        assertEquals(monday.plusDays(1), after.at.toLocalDate())
        // Registrada la toma, no hay más re-avisos de ese día.
        val logged = ReminderPlan.next(listOf(m), listOf(log(1, monday, 480)), first.at, 15, 2)!!
        assertEquals(monday.plusDays(1), logged.at.toLocalDate())
        // Sin re-avisos configurados.
        assertEquals(monday.plusDays(1), ReminderPlan.next(listOf(m), emptyList(), first.at, 0, 2)!!.at.toLocalDate())

        val due = ReminderPlan.dueBetween(listOf(m), emptyList(), LocalDateTime.of(monday, LocalTime.of(8, 10)), LocalDateTime.of(monday, LocalTime.of(8, 16)), 15, 2)
        assertEquals(1, due.single().second)
    }

    @Test
    fun missedStateOnlyForPastDays() {
        val m = med(times = listOf(LocalTime.of(22, 0)))
        val dose = Schedule.dosesOn(listOf(m), monday).single()
        assertEquals(DoseState.LATE, Schedule.stateOf(dose, null, LocalDateTime.of(monday.plusDays(1), LocalTime.of(1, 0))))
        assertEquals(DoseState.MISSED, Schedule.stateOf(dose, null, LocalDateTime.of(monday.plusDays(1), LocalTime.of(9, 0))))
    }

    @Test
    fun measurementRangesAndUnits() {
        fun m(type: MeasurementType, v: Double, v2: Double? = null, ctx: MeasureContext = MeasureContext.NONE) =
            Measurement(profileId = 1, type = type, value = v, value2 = v2, context = ctx, takenAt = Instant.EPOCH)
        assertEquals(HealthLevel.NORMAL, Health.assess(m(MeasurementType.BLOOD_PRESSURE, 115.0, 75.0)))
        assertEquals(HealthLevel.ELEVATED, Health.assess(m(MeasurementType.BLOOD_PRESSURE, 125.0, 78.0)))
        assertEquals(HealthLevel.HIGH, Health.assess(m(MeasurementType.BLOOD_PRESSURE, 135.0, 85.0)))
        assertEquals(HealthLevel.CRITICAL, Health.assess(m(MeasurementType.BLOOD_PRESSURE, 185.0, 100.0)))
        assertEquals(HealthLevel.ELEVATED, Health.assess(m(MeasurementType.GLUCOSE, 110.0, ctx = MeasureContext.FASTING)))
        assertEquals(HealthLevel.NORMAL, Health.assess(m(MeasurementType.GLUCOSE, 130.0, ctx = MeasureContext.AFTER_MEAL)))
        assertEquals(HealthLevel.LOW, Health.assess(m(MeasurementType.GLUCOSE, 65.0)))
        assertEquals(HealthLevel.HIGH, Health.assess(m(MeasurementType.TEMPERATURE, 38.4)))
        assertEquals(HealthLevel.CRITICAL, Health.assess(m(MeasurementType.OXYGEN, 90.0)))
        assertNull(Health.assess(m(MeasurementType.WEIGHT, 80.0)))

        val mmol = HealthUnits(glucoseMmol = true, imperial = true)
        assertEquals("5,6 mmol/L", Health.format(m(MeasurementType.GLUCOSE, 100.0), mmol, Lang.ES))
        assertEquals("176.4 lb", Health.format(m(MeasurementType.WEIGHT, 80.0), mmol, Lang.EN))
        assertEquals("128/82 mmHg", Health.format(m(MeasurementType.BLOOD_PRESSURE, 128.0, 82.0), HealthUnits(), Lang.ES))
        assertEquals(100.0, Health.fromDisplay(MeasurementType.GLUCOSE, Health.toDisplay(MeasurementType.GLUCOSE, 100.0, mmol), mmol), 1e-6)
        assertEquals(37.0, Health.fromDisplay(MeasurementType.TEMPERATURE, 98.6, mmol), 1e-6)
    }

    @Test
    fun symptomPatternsAfterADose() {
        val losartan = med(id = 1)
        val other = med(id = 2)
        val logs = (0 until 5).map { day -> log(1, monday.plusDays(day.toLong()), 480) } + (0 until 5).map { day -> log(2, monday.plusDays(day.toLong()), 1200) }
        val effects =
            listOf(0, 1, 2, 4).map { day ->
                SideEffect(
                    medicationId = null, medicationName = null, symptom = if (day == 2) " mareos" else "Mareos",
                    severity = Severity.MILD, occurredAt = monday.plusDays(day.toLong()).atTime(9, 30).toInstant(zone),
                )
            }
        val patterns = Patterns.symptomAfterDose(effects, logs, listOf(losartan, other))
        assertEquals(1, patterns.size)
        assertEquals(losartan.id, patterns.first().medication.id)
        assertEquals(4, patterns.first().afterDose)
        assertEquals(4, patterns.first().occurrences)

        // Dos medicamentos tomados a la misma hora explican los mismos episodios: una sola línea.
        val together = med(id = 3)
        val sameTime = logs + (0 until 5).map { day -> log(3, monday.plusDays(day.toLong()), 480) }
        val merged = Patterns.symptomAfterDose(effects, sameTime, listOf(losartan, other, together))
        assertEquals(1, merged.size)
        assertEquals(listOf(1L, 3L), merged.single().medications.map { it.id })
    }

    @Test
    fun checkInSummaryAndTrend() {
        val ci = (0..13).map { d -> CheckIn(profileId = 1, date = monday.minusDays(d.toLong()), mood = if (d < 7) 4 else 2, pain = if (d < 7) 2 else 6) }
        val summary = Patterns.summarizeCheckIns(ci)
        assertEquals(14, summary.days)
        assertEquals(3.0, summary.mood!!, 1e-9)
        assertEquals(Trend.UP, Patterns.trend(ci, monday) { it.mood })
        assertEquals(Trend.DOWN, Patterns.trend(ci, monday) { it.pain })
        assertNull(Patterns.trend(ci.take(3), monday) { it.mood })
    }

    @Test
    fun languagesAndFormats() {
        assertEquals(Lang.ES, Lang.current(Locale.forLanguageTag("es-MX")))
        assertEquals(Lang.PT, Lang.current(Locale.forLanguageTag("pt-BR")))
        assertEquals(Lang.EN, Lang.current(Locale.FRANCE))
        assertEquals("2.3", Quantities.format(2.3, Lang.EN))
        assertEquals("2,3", Quantities.format(2.3, Lang.ES))
        assertEquals("2 tablets", Quantities.withUnit(2.0, MedForm.TABLET, Lang.EN))
        assertEquals("1 cápsula", Quantities.withUnit(1.0, MedForm.CAPSULE, Lang.PT))
        assertEquals("cada 7 días", med(type = ScheduleType.EVERY_N_DAYS).copy(intervalDays = 7).frequencyText(Lang.ES))
        assertEquals("21 days on, 7 days off", med(type = ScheduleType.CYCLE).frequencyText(Lang.EN))
        assertEquals("1 comprimido · según necesidad", med(type = ScheduleType.AS_NEEDED, times = emptyList()).scheduleSummary(Lang.ES))
        Locale.setDefault(Locale.US)
        assertEquals("Monday, November 2", Dates.long(monday))
        assertEquals("11/02/2026", Dates.full(monday))
        Locale.setDefault(Locale.forLanguageTag("pt-BR"))
        assertEquals("Segunda-feira, 2 de novembro", Dates.long(monday))
    }

    @Test
    fun reportIsTranslated() {
        val m = med(times = listOf(LocalTime.of(8, 0)))
        val now = LocalDateTime.of(monday, LocalTime.of(21, 0))
        val report = ReportBuilder.build(listOf(m), listOf(log(1, monday, 480)), emptyList(), PatientProfile(name = "Ana"), monday.minusDays(6), monday, now, zone)
        assertTrue(ReportBuilder.toText(report, zone, Lang.EN).contains("TREATMENT SUMMARY"))
        assertTrue(ReportBuilder.toText(report, zone, Lang.PT).contains("ADESÃO"))
        assertTrue(ReportBuilder.toText(report, zone, Lang.ES).contains("ADHERENCIA"))
        assertNotNull(report.trend)
    }
}
