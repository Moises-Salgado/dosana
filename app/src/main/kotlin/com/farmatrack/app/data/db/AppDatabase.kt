package com.farmatrack.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Medication::class, DoseLog::class, SideEffect::class],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun medicationDao(): MedicationDao

    abstract fun doseLogDao(): DoseLogDao

    abstract fun sideEffectDao(): SideEffectDao

    companion object {
        /** La versión 1 tenía el historial del chat con IA, que se eliminó de la app. */
        val MIGRATION_1_2 =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("DROP TABLE IF EXISTS chat_messages")
                }
            }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "farmatrack.db")
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
