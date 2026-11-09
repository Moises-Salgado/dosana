package com.farmatrack.app.data.db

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
    fun timesToString(value: List<LocalTime>): String =
        value.sorted().joinToString(",") { "%02d:%02d".format(it.hour, it.minute) }

    @TypeConverter
    fun stringToTimes(value: String): List<LocalTime> =
        value.split(',').filter { it.isNotBlank() }.map { LocalTime.parse(it.trim()) }
}
