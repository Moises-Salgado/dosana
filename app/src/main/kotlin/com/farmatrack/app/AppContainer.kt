package com.farmatrack.app

import android.content.Context
import com.farmatrack.app.data.TreatmentService
import com.farmatrack.app.data.db.AppDatabase
import com.farmatrack.app.data.prefs.SettingsRepository
import com.farmatrack.app.notifications.Notifier
import com.farmatrack.app.notifications.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.time.Clock

/** Inyección de dependencias manual: un solo grafo de objetos para toda la app. */
class AppContainer(context: Context) {
    /** Siempre la zona horaria vigente del teléfono (puede cambiar mientras la app corre). */
    val clock: () -> Clock = { Clock.systemDefaultZone() }
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val db: AppDatabase = AppDatabase.create(context)
    val settings = SettingsRepository(context)
    val notifier = Notifier(context)
    val reminders = ReminderScheduler(context, db, clock)
    val treatment = TreatmentService(db, reminders, notifier, clock)
}
