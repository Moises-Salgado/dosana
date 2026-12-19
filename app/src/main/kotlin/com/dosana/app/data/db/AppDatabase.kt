package com.dosana.app.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Medication::class, DoseLog::class, SideEffect::class, Profile::class, CheckIn::class, Measurement::class, TreatmentPlan::class],
    version = 5,
    exportSchema = true,
    autoMigrations = [
        // 2→3: columna `icon` en medications.
        AutoMigration(from = 2, to = 3),
        // 3→4: horarios flexibles, perfiles, síntomas 2.0, diario y mediciones.
        AutoMigration(from = 3, to = 4, spec = AppDatabase.Migration3To4::class),
        // 4→5: tratamientos (recetas) y columna `planId` en medications.
        AutoMigration(from = 4, to = 5),
    ],
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao

    abstract fun medicationDao(): MedicationDao

    abstract fun doseLogDao(): DoseLogDao

    abstract fun sideEffectDao(): SideEffectDao

    abstract fun checkInDao(): CheckInDao

    abstract fun measurementDao(): MeasurementDao

    abstract fun planDao(): TreatmentPlanDao

    /** Los datos existentes pasan al perfil 1, que se crea aquí. */
    class Migration3To4 : AutoMigrationSpec {
        override fun onPostMigrate(db: SupportSQLiteDatabase) = insertDefaultProfile(db)
    }

    companion object {
        const val DEFAULT_PROFILE_ID = 1L

        /** La versión 1 tenía el historial del chat con IA, que se eliminó de la app. */
        val MIGRATION_1_2 =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("DROP TABLE IF EXISTS chat_messages")
                }
            }

        internal fun insertDefaultProfile(db: SupportSQLiteDatabase) {
            db.execSQL(
                "INSERT OR IGNORE INTO profiles (id, name, colorIndex, conditions, allergies, doctorName, doctorEmail, doctorPhone, createdAt) " +
                    "VALUES ($DEFAULT_PROFILE_ID, '', 0, '', '', '', '', '', ${System.currentTimeMillis()})",
            )
        }

        fun create(context: Context, name: String = "dosana.db"): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(MIGRATION_1_2)
                .addCallback(
                    object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) = insertDefaultProfile(db)
                    },
                )
                .build()
    }
}
