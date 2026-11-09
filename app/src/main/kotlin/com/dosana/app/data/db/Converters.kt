package com.dosana.app.data.db

import androidx.room.TypeConverter
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

class Converters {
    @TypeConverter
    fun localDateToLong(value: LocalDate?): Long? = value?.toEpochDay()

    @TypeConverter
    fun longToLocalDate(value: Long?): LocalDate? = value?.let(LocalDate::ofEpochDay)

    @TypeConverter
    fun instantToLong(value: Instant?): Long? = value?.toEpochMilli()

    @TypeConverter
    fun longToInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)

    /** Horarios como "08:00,20:00" (minutos del día ordenados). */
    @TypeConverter
    fun timesToString(value: List<LocalTime>): String = value.sorted().joinToString(",") { hhmm(it) }

    @TypeConverter
    fun stringToTimes(value: String): List<LocalTime> =
        value.split(',').filter { it.isNotBlank() }.mapNotNull { runCatching { LocalTime.parse(it.trim()) }.getOrNull() }

    /** Dosis por horario como "08:00=1.0;20:00=2.0". */
    @TypeConverter
    fun timeDosesToString(value: Map<LocalTime, Double>): String =
        value.entries.sortedBy { it.key }.joinToString(";") { "${hhmm(it.key)}=${it.value}" }

    @TypeConverter
    fun stringToTimeDoses(value: String): Map<LocalTime, Double> =
        value.split(';').filter { it.contains('=') }.mapNotNull { part ->
            val (time, amount) = part.split('=', limit = 2)
            runCatching { LocalTime.parse(time.trim()) to amount.trim().toDouble() }.getOrNull()
        }.toMap()

    /** Dosis escalonada como "2026-11-01=4.0;2026-11-08=3.0". */
    @TypeConverter
    fun taperToString(value: List<TaperStep>): String =
        value.sortedBy { it.from }.joinToString(";") { "${it.from}=${it.amount}" }

    @TypeConverter
    fun stringToTaper(value: String): List<TaperStep> =
        value.split(';').filter { it.contains('=') }.mapNotNull { part ->
            val (date, amount) = part.split('=', limit = 2)
            runCatching { TaperStep(LocalDate.parse(date.trim()), amount.trim().toDouble()) }.getOrNull()
        }.sortedBy { it.from }

    private fun hhmm(time: LocalTime) = "%02d:%02d".format(time.hour, time.minute)
}
