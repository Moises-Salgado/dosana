package com.dosana.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import com.dosana.app.MainActivity
import com.dosana.app.R
import com.dosana.app.data.db.Medication
import com.dosana.app.data.db.SideEffect
import com.dosana.app.domain.Dates
import com.dosana.app.domain.DoseKey
import com.dosana.app.domain.PlannedDose
import com.dosana.app.domain.Quantities
import com.dosana.app.domain.StockLevel
import com.dosana.app.domain.StockStatus
import com.dosana.app.domain.displayName
import com.dosana.app.ui.components.PillArt
import com.dosana.app.ui.components.resolve
import com.dosana.app.ui.theme.pillColorOf
import java.time.LocalDate
import java.util.Objects

class Notifier(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)
    private val prefs = context.getSharedPreferences("notifier", Context.MODE_PRIVATE)

    fun createChannels() {
        val system = context.getSystemService(NotificationManager::class.java)
        val doses =
            NotificationChannel(doseChannel, context.getString(R.string.notif_channel_doses), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.notif_channel_doses_desc)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 250, 400, 250, 600)
                enableLights(true)
                setShowBadge(true)
                when (val sound = doseSound()) {
                    null -> Unit
                    Uri.EMPTY -> setSound(null, null)
                    else -> setSound(sound, SOUND_ATTRIBUTES)
                }
            }
        val stock =
            NotificationChannel(CHANNEL_STOCK, context.getString(R.string.notif_channel_stock), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = context.getString(R.string.notif_channel_stock_desc)
            }
        val followUp =
            NotificationChannel(CHANNEL_FOLLOW_UP, context.getString(R.string.notif_channel_followup), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = context.getString(R.string.notif_channel_followup_desc)
            }
        system.createNotificationChannels(listOf(doses, stock, followUp))
        // Canales de tomas de un sonido anterior.
        system.notificationChannels.filter { it.id.startsWith(CHANNEL_DOSES) && it.id != doseChannel }.forEach { system.deleteNotificationChannel(it.id) }
    }

    /**
     * Canal de las tomas. Android no deja cambiar el sonido de un canal ya creado: al elegir otro
     * sonido se crea un canal nuevo (con un número de versión) y se borra el anterior.
     */
    val doseChannel: String
        get() = prefs.getInt(KEY_SOUND_VERSION, 0).let { if (it == 0) CHANNEL_DOSES else "${CHANNEL_DOSES}_$it" }

    /** Sonido de las tomas: null = el predeterminado del teléfono, [Uri.EMPTY] = silencio (solo vibra). */
    fun doseSound(): Uri? = prefs.getString(KEY_SOUND, null)?.let { if (it.isEmpty()) Uri.EMPTY else it.toUri() }

    /** Guarda el sonido elegido en el selector de Android (null = silencio) y recrea el canal. */
    fun setDoseSound(picked: Uri?) {
        val value =
            when {
                picked == null -> ""
                picked == Settings.System.DEFAULT_NOTIFICATION_URI -> null
                else -> picked.toString()
            }
        prefs.edit {
            if (value == null) remove(KEY_SOUND) else putString(KEY_SOUND, value)
            putInt(KEY_SOUND_VERSION, prefs.getInt(KEY_SOUND_VERSION, 0) + 1)
        }
        createChannels()
    }

    fun canPost(): Boolean {
        val granted =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        return granted && manager.areNotificationsEnabled()
    }

    /**
     * Aviso de una toma. [repeat] > 0 indica un re-aviso (misma notificación, vuelve a sonar).
     * [profileName] se muestra cuando hay varios perfiles (modo cuidador).
     */
    fun showDose(dose: PlannedDose, repeat: Int = 0, profileName: String? = null) {
        if (!canPost()) return
        val med = dose.medication
        val key = dose.key
        val id = notificationId(key)
        // El aviso lleva el ícono y el color de la pastilla, como en la app.
        val color = pillColorOf(med.colorIndex)
        val detail =
            buildString {
                append(Quantities.withUnit(dose.amount, med.form))
                if (med.instructions.isNotBlank()) append(" · ${med.instructions}")
            }
        val who = profileName?.takeIf { it.isNotBlank() }?.let { context.getString(R.string.notif_for_profile, it) }
        val title = listOfNotNull(Dates.time(dose.time), who, med.displayName()).joinToString(" · ")
        val body =
            buildString {
                if (repeat > 0) appendLine(context.getString(R.string.notif_dose_repeat))
                appendLine(context.getString(R.string.notif_dose_body, med.displayName()))
                append(detail)
            }
        val notification =
            NotificationCompat.Builder(context, doseChannel)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(color.toArgb())
                .setLargeIcon(PillArt.bitmap(context, med.icon.resolve(med.form), color))
                .setContentTitle(title)
                .setContentText(if (repeat > 0) context.getString(R.string.notif_dose_repeat) else detail)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOnlyAlertOnce(false)
                .setAutoCancel(true)
                .setContentIntent(openAppIntent())
                .addAction(0, context.getString(R.string.action_taken), doseAction(DoseActionReceiver.ACTION_TAKE, key, id))
                .addAction(0, context.getString(R.string.action_snooze), doseAction(DoseActionReceiver.ACTION_SNOOZE, key, id))
                .addAction(0, context.getString(R.string.action_skip), doseAction(DoseActionReceiver.ACTION_SKIP, key, id))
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
                context.getString(R.string.notif_stock_out)
            } else {
                (status.daysLeft ?: 0).let { days -> context.resources.getQuantityString(R.plurals.notif_stock_low, days, Quantities.withUnit(medication.stock, medication.form), days) }
            }
        val notification =
            NotificationCompat.Builder(context, CHANNEL_STOCK)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(BRAND_COLOR)
                .setContentTitle(context.getString(R.string.notif_stock_title, medication.displayName()))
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

    /** Pregunta si un síntoma sigue, con botones "Ya pasó" y "Sigue". */
    fun showFollowUp(effect: SideEffect) {
        if (!canPost()) return
        val id = FOLLOW_UP_BASE + effect.id.toInt()
        val notification =
            NotificationCompat.Builder(context, CHANNEL_FOLLOW_UP)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(BRAND_COLOR)
                .setContentTitle(context.getString(R.string.notif_followup_title, effect.symptom))
                .setContentText(context.getString(R.string.notif_followup_body))
                .setAutoCancel(true)
                .setContentIntent(openAppIntent(MainActivity.DESTINATION_HEALTH))
                .addAction(0, context.getString(R.string.action_followup_ended), followUpAction(SymptomFollowUpReceiver.ACTION_ENDED, effect.id))
                .addAction(0, context.getString(R.string.action_followup_ongoing), followUpAction(SymptomFollowUpReceiver.ACTION_ONGOING, effect.id))
                .build()
        notify(id, notification)
    }

    fun cancelFollowUp(effectId: Long) = manager.cancel(FOLLOW_UP_BASE + effectId.toInt())

    fun showTest(medication: Medication? = null) = simple(TEST_ID, R.string.notif_test_title, R.string.notif_test_body, medication)

    fun showAlarmTest() = simple(TEST_ID, R.string.notif_alarm_test_title, R.string.notif_alarm_test_body)

    private fun simple(id: Int, title: Int, body: Int, medication: Medication? = null) {
        if (!canPost()) return
        val builder =
            NotificationCompat.Builder(context, doseChannel)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(BRAND_COLOR)
                .setContentTitle(context.getString(title))
                .setContentText(context.getString(body))
                .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(body)))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openAppIntent())
        medication?.let { med ->
            val color = pillColorOf(med.colorIndex)
            builder.setColor(color.toArgb()).setLargeIcon(PillArt.bitmap(context, med.icon.resolve(med.form), color))
        }
        val notification = builder.build()
        notify(id, notification)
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

    private fun doseAction(action: String, key: DoseKey, notificationId: Int): PendingIntent {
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

    private fun followUpAction(action: String, effectId: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            Objects.hash(action, effectId),
            Intent(context, SymptomFollowUpReceiver::class.java).setAction(action).putExtra(SymptomFollowUpReceiver.EXTRA_EFFECT, effectId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    companion object {
        const val CHANNEL_DOSES = "dose_reminders"
        const val CHANNEL_STOCK = "low_stock"
        const val CHANNEL_FOLLOW_UP = "symptom_follow_up"
        private const val TEST_ID = 1
        private const val LOW_STOCK_BASE = 500_000
        private const val FOLLOW_UP_BASE = 600_000
        private const val BRAND_COLOR = 0xFF0B6E5F.toInt()
        private const val KEY_SOUND = "dose_sound"
        private const val KEY_SOUND_VERSION = "dose_sound_version"
        private val SOUND_ATTRIBUTES =
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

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
