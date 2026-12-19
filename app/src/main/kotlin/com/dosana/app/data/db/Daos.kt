package com.dosana.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY id")
    fun observeAll(): Flow<List<Profile>>

    @Query("SELECT * FROM profiles ORDER BY id")
    suspend fun getAll(): List<Profile>

    @Query("SELECT * FROM profiles WHERE id = :id")
    suspend fun getById(id: Long): Profile?

    @Insert
    suspend fun insert(profile: Profile): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(profiles: List<Profile>)

    @Update
    suspend fun update(profile: Profile)

    @Query("DELETE FROM profiles WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM profiles")
    suspend fun deleteAll()
}

@Dao
interface MedicationDao {
    @Query("SELECT * FROM medications WHERE profileId = :profileId ORDER BY active DESC, name COLLATE NOCASE")
    fun observeForProfile(profileId: Long): Flow<List<Medication>>

    @Query("SELECT * FROM medications WHERE profileId = :profileId AND active = 1 ORDER BY name COLLATE NOCASE")
    fun observeActiveForProfile(profileId: Long): Flow<List<Medication>>

    /** Activos de todos los perfiles: los recordatorios suenan para todos. */
    @Query("SELECT * FROM medications WHERE active = 1 ORDER BY name COLLATE NOCASE")
    suspend fun getActive(): List<Medication>

    @Query("SELECT * FROM medications WHERE profileId = :profileId AND active = 1 ORDER BY name COLLATE NOCASE")
    suspend fun getActiveForProfile(profileId: Long): List<Medication>

    @Query("SELECT * FROM medications ORDER BY name COLLATE NOCASE")
    suspend fun getAll(): List<Medication>

    @Query("SELECT COUNT(*) FROM medications")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM medications WHERE id = :id")
    suspend fun getById(id: Long): Medication?

    @Insert
    suspend fun insert(medication: Medication): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(medications: List<Medication>)

    @Update
    suspend fun update(medication: Medication)

    @Query("DELETE FROM medications WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE medications SET stock = :stock WHERE id = :id")
    suspend fun setStock(id: Long, stock: Double)

    @Query("DELETE FROM medications WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)

    @Query("UPDATE medications SET planId = NULL WHERE planId = :planId")
    suspend fun detachFromPlan(planId: Long)

    @Query("UPDATE medications SET planId = :planId WHERE id IN (:ids)")
    suspend fun attachToPlan(planId: Long, ids: List<Long>)

    @Query("DELETE FROM medications")
    suspend fun deleteAll()
}

@Dao
interface DoseLogDao {
    @Query("SELECT * FROM dose_logs WHERE date BETWEEN :from AND :to")
    fun observeRange(from: LocalDate, to: LocalDate): Flow<List<DoseLog>>

    @Query("SELECT * FROM dose_logs WHERE date BETWEEN :from AND :to")
    suspend fun getRange(from: LocalDate, to: LocalDate): List<DoseLog>

    @Query("SELECT * FROM dose_logs")
    suspend fun getAll(): List<DoseLog>

    @Query("SELECT * FROM dose_logs WHERE medicationId = :medicationId AND date = :date AND minuteOfDay = :minuteOfDay")
    suspend fun find(medicationId: Long, date: LocalDate, minuteOfDay: Int): DoseLog?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(log: DoseLog): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(logs: List<DoseLog>)

    @Query("DELETE FROM dose_logs WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface SideEffectDao {
    @Query("SELECT * FROM side_effects WHERE profileId = :profileId ORDER BY occurredAt DESC")
    fun observeForProfile(profileId: Long): Flow<List<SideEffect>>

    @Query("SELECT * FROM side_effects WHERE profileId = :profileId AND occurredAt >= :since ORDER BY occurredAt DESC")
    suspend fun getSince(profileId: Long, since: Instant): List<SideEffect>

    @Query("SELECT * FROM side_effects")
    suspend fun getAll(): List<SideEffect>

    @Query("SELECT * FROM side_effects WHERE id = :id")
    suspend fun getById(id: Long): SideEffect?

    /** Seguimientos pendientes de todos los perfiles (para programar la próxima pregunta). */
    @Query("SELECT * FROM side_effects WHERE followUpAt IS NOT NULL ORDER BY followUpAt")
    suspend fun getPendingFollowUps(): List<SideEffect>

    @Insert
    suspend fun insert(effect: SideEffect): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(effects: List<SideEffect>)

    @Update
    suspend fun update(effect: SideEffect)

    @Query("UPDATE side_effects SET followUpAt = :at WHERE id = :id")
    suspend fun setFollowUp(id: Long, at: Instant?)

    @Query("UPDATE side_effects SET endedAt = :at, followUpAt = NULL WHERE id = :id")
    suspend fun setEnded(id: Long, at: Instant)

    @Query("DELETE FROM side_effects WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM side_effects WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)

    @Query("DELETE FROM side_effects")
    suspend fun deleteAll()
}

@Dao
interface CheckInDao {
    @Query("SELECT * FROM check_ins WHERE profileId = :profileId AND date BETWEEN :from AND :to ORDER BY date")
    fun observeRange(profileId: Long, from: LocalDate, to: LocalDate): Flow<List<CheckIn>>

    @Query("SELECT * FROM check_ins WHERE profileId = :profileId AND date BETWEEN :from AND :to ORDER BY date")
    suspend fun getRange(profileId: Long, from: LocalDate, to: LocalDate): List<CheckIn>

    @Query("SELECT * FROM check_ins")
    suspend fun getAll(): List<CheckIn>

    @Upsert
    suspend fun upsert(checkIn: CheckIn)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(checkIns: List<CheckIn>)

    @Query("DELETE FROM check_ins WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)

    @Query("DELETE FROM check_ins")
    suspend fun deleteAll()
}

@Dao
interface MeasurementDao {
    @Query("SELECT * FROM measurements WHERE profileId = :profileId ORDER BY takenAt DESC")
    fun observeForProfile(profileId: Long): Flow<List<Measurement>>

    @Query("SELECT * FROM measurements WHERE profileId = :profileId AND takenAt >= :from AND takenAt < :to ORDER BY takenAt")
    suspend fun getRange(profileId: Long, from: Instant, to: Instant): List<Measurement>

    @Query("SELECT * FROM measurements")
    suspend fun getAll(): List<Measurement>

    @Insert
    suspend fun insert(measurement: Measurement): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(measurements: List<Measurement>)

    @Query("DELETE FROM measurements WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM measurements WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)

    @Query("DELETE FROM measurements")
    suspend fun deleteAll()
}

@Dao
interface TreatmentPlanDao {
    @Query("SELECT * FROM treatment_plans WHERE profileId = :profileId ORDER BY startDate DESC, id DESC")
    fun observeForProfile(profileId: Long): Flow<List<TreatmentPlan>>

    @Query("SELECT * FROM treatment_plans")
    suspend fun getAll(): List<TreatmentPlan>

    @Query("SELECT * FROM treatment_plans WHERE id = :id")
    suspend fun getById(id: Long): TreatmentPlan?

    @Insert
    suspend fun insert(plan: TreatmentPlan): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(plans: List<TreatmentPlan>)

    @Update
    suspend fun update(plan: TreatmentPlan)

    @Query("DELETE FROM treatment_plans WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM treatment_plans WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)

    @Query("DELETE FROM treatment_plans")
    suspend fun deleteAll()
}
