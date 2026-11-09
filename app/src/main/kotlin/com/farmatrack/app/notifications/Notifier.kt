package com.farmatrack.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.farmatrack.app.MainActivity
import com.farmatrack.app.R
import com.farmatrack.app.data.db.Medication
import com.farmatrack.app.domain.Dates
import com.farmatrack.app.domain.DoseKey
import com.farmatrack.app.domain.PlannedDose
import com.farmatrack.app.domain.Quantities
import com.farmatrack.app.domain.StockLevel
import com.farmatrack.app.domain.StockStatus
import com.farmatrack.app.domain.displayName
import java.time.LocalDate
import java.util.Objects

class Notifier(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)
    private val prefs = context.getSharedPreferences("notifier", Context.MODE_PRIVATE)

    fun createChannels() {
        val system = context.getSystemService(NotificationManager::class.java)
        val doses =
            NotificationChannel(CHANNEL_DOSES, "Recordatorios de tomas", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Avisos a la hora exacta de cada medicamento"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 250, 400, 250, 600)
                enableLights(true)
                setShowBadge(true)
            }
        val stock =
            NotificationChannel(CHANNEL_STOCK, "Stock por agotarse", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Avisos cuando un medicamento está por acabarse"
            }
        system.createNotificationChannels(listOf(doses, stock))
    }

    fun canPost(): Boolean {
        val granted =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        return granted && manager.areNotificationsEnabled()
    }

    fun showDose(dose: PlannedDose) {
        if (!canPost()) return
        val med = dose.medication
        val key = dose.key
        val id = notificationId(key)
        val detail =
            buildString {
                append(Quantities.withUnit(med.doseAmount, med.form))
                if (med.instructions.isNotBlank()) append(" · ${med.instructions}")
            }
        val notification =
            NotificationCompat.Builder(context, CHANNEL_DOSES)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(BRAND_COLOR)
                .setContentTitle("${Dates.time(dose.time)} · ${med.displayName()}")
                .setContentText(detail)
                .setStyle(NotificationCompat.BigTextStyle().bigText("Es hora de tomar ${med.displayName()}.\n$detail"))
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setContentIntent(openAppIntent())
                .addAction(0, "Tomada", actionIntent(DoseActionReceiver.ACTION_TAKE, key, id))
                .addAction(0, "Posponer 10 min", actionIntent(DoseActionReceiver.ACTION_SNOOZE, key, id))
                .addAction(0, "Omitir", actionIntent(DoseActionReceiver.ACTION_SKIP, key, id))
                .build()
        notify(id, notification)
    }

    fun cancelDose(key: DoseKey) = manager.cancel(notificationId(key))

    fun showLowStockOncePerDay(medication: Medication, status: StockStatus, today: LocalDate) {
        val flag = "low_${medication.id}"
        if (prefs.getLong(flag, Long.MIN_VALUE) == today.toEpochDay()) return
        if (!canPost()) return
        val text =
            if (status.level == StockLevel.OUT) {
                "Ya no te quedan dosis completas. Repón tu stock para no interrumpir el tratamiento."
            } else {
                val left = Quantities.withUnit(medication.stock, medication.form)
                "Te quedan $left: alcanza para ${status.daysLeft} día(s). Considera comprar pronto."
            }
        val notification =
            NotificationCompat.Builder(context, CHANNEL_STOCK)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(BRAND_COLOR)
                .setContentTitle("${medication.displayName()} está por agotarse")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setContentIntent(openAppIntent(MainActivity.DESTINATION_PILLS))
                .build()
        notify(LOW_STOCK_BASE + medication.id.toInt(), notification)
        prefs.edit { putLong(flag, today.toEpochDay()) }
    }

    fun clearLowStockFlag(medicationId: Long) {
        prefs.edit { remove("low_$medicationId") }
        manager.cancel(LOW_STOCK_BASE + medicationId.toInt())
    }

    fun showTest() {
        if (!canPost()) return
        val notification =
            NotificationCompat.Builder(context, CHANNEL_DOSES)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(BRAND_COLOR)
                .setContentTitle("Así se verán tus recordatorios")
                .setContentText("FarmaTrack te avisará a la hora exacta de cada toma.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openAppIntent())
                .build()
        notify(TEST_ID, notification)
    }

    @Suppress("MissingPermission")
    private fun notify(id: Int, notification: android.app.Notification) {
        if (canPost()) manager.notify(id, notification)
    }

    private fun openAppIntent(destination: String? = null): PendingIntent {
        val intent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                destination?.let { putExtra(MainActivity.EXTRA_DESTINATION, it) }
            }
        return PendingIntent.getActivity(
            context,
            destination?.hashCode() ?: 0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun actionIntent(action: String, key: DoseKey, notificationId: Int): PendingIntent {
        val intent =
            Intent(context, DoseActionReceiver::class.java)
                .setAction(action)
                .putDoseKey(key)
        return PendingIntent.getBroadcast(
            context,
            Objects.hash(action, notificationId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_DOSES = "dose_reminders"
        const val CHANNEL_STOCK = "low_stock"
        private const val TEST_ID = 1
        private const val LOW_STOCK_BASE = 500_000
        private const val BRAND_COLOR = 0xFF0B6E5F.toInt()

        fun notificationId(key: DoseKey): Int = Objects.hash(key.medicationId, key.date.toEpochDay(), key.minuteOfDay)
    }
}

private const val EXTRA_MED = "medicationId"
private const val EXTRA_DATE = "epochDay"
private const val EXTRA_MINUTE = "minuteOfDay"

fun Intent.putDoseKey(key: DoseKey): Intent =
    putExtra(EXTRA_MED, key.medicationId)
        .putExtra(EXTRA_DATE, key.date.toEpochDay())
        .putExtra(EXTRA_MINUTE, key.minuteOfDay)

fun Intent.doseKey(): DoseKey? {
    val med = getLongExtra(EXTRA_MED, -1)
    val day = getLongExtra(EXTRA_DATE, Long.MIN_VALUE)
    val minute = getIntExtra(EXTRA_MINUTE, -1)
    if (med < 0 || day == Long.MIN_VALUE || minute < 0) return null
    return DoseKey(med, LocalDate.ofEpochDay(day), minute)
}
