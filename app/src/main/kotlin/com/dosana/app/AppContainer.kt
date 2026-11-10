package com.dosana.app

import android.content.Context
import com.dosana.app.data.BackupService
import com.dosana.app.data.HealthService
import com.dosana.app.data.ProfileService
import com.dosana.app.data.TreatmentService
import com.dosana.app.data.db.AppDatabase
import com.dosana.app.data.prefs.SettingsRepository
import com.dosana.app.notifications.Notifier
import com.dosana.app.notifications.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Clock
import java.time.LocalDate

/** Inyección de dependencias manual: un solo grafo de objetos para toda la app. */
class AppContainer(context: Context) {
    /** Siempre la zona horaria vigente del teléfono (puede cambiar mientras la app corre). */
    val clock: () -> Clock = { Clock.systemDefaultZone() }
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val db: AppDatabase = AppDatabase.create(context)
    val settings = SettingsRepository(context)
    val notifier = Notifier(context)
    val reminders = ReminderScheduler(context, db, settings, clock)
    val treatment = TreatmentService(db, reminders, notifier, clock)
    val profiles = ProfileService(db, settings, reminders)
    val health = HealthService(context, db, settings, reminders, clock)
    val backup = BackupService(context, db, settings, reminders)

    /** Día elegido en el historial para abrirlo en "Hoy" (null = hoy). */
    val selectedDay = MutableStateFlow<LocalDate?>(null)

    /** Pedido de abrir "Registrar síntoma" (acceso directo del ícono). */
    val symptomRequest = MutableStateFlow(false)
}
