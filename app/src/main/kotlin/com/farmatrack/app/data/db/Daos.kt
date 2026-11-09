package com.farmatrack.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

@Dao
interface MedicationDao {
    @Query("SELECT * FROM medications ORDER BY active DESC, name COLLATE NOCASE")
    fun observeAll(): Flow<List<Medication>>

    @Query("SELECT * FROM medications WHERE active = 1 ORDER BY name COLLATE NOCASE")
    fun observeActive(): Flow<List<Medication>>

    @Query("SELECT * FROM medications WHERE active = 1 ORDER BY name COLLATE NOCASE")
    suspend fun getActive(): List<Medication>

    @Query("SELECT * FROM medications ORDER BY name COLLATE NOCASE")
    suspend fun getAll(): List<Medication>

    @Query("SELECT * FROM medications WHERE id = :id")
    suspend fun getById(id: Long): Medication?

    @Insert
    suspend fun insert(medication: Medication): Long

    @Update
    suspend fun update(medication: Medication)

    @Query("DELETE FROM medications WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE medications SET stock = :stock WHERE id = :id")
    suspend fun setStock(id: Long, stock: Double)

    @Query("DELETE FROM medications")
    suspend fun deleteAll()
}

@Dao
interface DoseLogDao {
    @Query("SELECT * FROM dose_logs WHERE date BETWEEN :from AND :to")
    fun observeRange(from: LocalDate, to: LocalDate): Flow<List<DoseLog>>

    @Query("SELECT * FROM dose_logs WHERE date BETWEEN :from AND :to")
    suspend fun getRange(from: LocalDate, to: LocalDate): List<DoseLog>

    @Query("SELECT * FROM dose_logs WHERE medicationId = :medicationId AND date = :date AND minuteOfDay = :minuteOfDay")
    suspend fun find(medicationId: Long, date: LocalDate, minuteOfDay: Int): DoseLog?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(log: DoseLog): Long

    @Query("DELETE FROM dose_logs WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface SideEffectDao {
    @Query("SELECT * FROM side_effects ORDER BY occurredAt DESC")
    fun observeAll(): Flow<List<SideEffect>>

    @Query("SELECT * FROM side_effects WHERE occurredAt >= :since ORDER BY occurredAt DESC")
    suspend fun getSince(since: Instant): List<SideEffect>

    @Insert
    suspend fun insert(effect: SideEffect): Long

    @Query("DELETE FROM side_effects WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM side_effects")
    suspend fun deleteAll()
}
