package com.dosana.app.ui.reminders

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.edit
import com.dosana.app.AppContainer
import java.util.Locale

/** Estado de todo lo que puede impedir que un aviso llegue a tiempo. */
data class ReliabilityStatus(
    val notifications: Boolean,
    val exactAlarms: Boolean,
    /** La app no está sujeta a la optimización de batería. */
    val batteryUnrestricted: Boolean,
    /** Android no restringe la app en segundo plano. */
    val backgroundAllowed: Boolean,
    val brand: String,
    /** Marcas conocidas por cerrar apps en segundo plano. */
    val aggressiveBrand: Boolean,
) {
    val allGood: Boolean get() = notifications && exactAlarms && batteryUnrestricted && backgroundAllowed
}

object Reliability {
    private val aggressive = setOf("huawei", "honor", "xiaomi", "redmi", "poco", "oppo", "realme", "oneplus", "vivo", "iqoo", "samsung", "meizu", "asus", "tecno", "infinix", "itel")

    fun manufacturer(): String = Build.MANUFACTURER.orEmpty().lowercase(Locale.ROOT)

    fun brand(): String = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.titlecase(Locale.ROOT) }.ifBlank { "Android" }

    fun check(context: Context, container: AppContainer): ReliabilityStatus {
        val power = context.getSystemService(PowerManager::class.java)
        val activity = context.getSystemService(ActivityManager::class.java)
        return ReliabilityStatus(
            notifications = container.notifier.canPost(),
            exactAlarms = container.reminders.canScheduleExact(),
            batteryUnrestricted = power?.isIgnoringBatteryOptimizations(context.packageName) ?: true,
            backgroundAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.P || activity?.isBackgroundRestricted != true,
            brand = brand(),
            aggressiveBrand = manufacturer() in aggressive,
        )
    }

    private fun prefs(context: Context) = context.getSharedPreferences("ui", Context.MODE_PRIVATE)

    /** El usuario ya revisó la guía (no volver a mostrar el aviso en "Hoy"). */
    fun acknowledged(context: Context): Boolean = prefs(context).getBoolean("reliability_ack", false)

    fun acknowledge(context: Context) = prefs(context).edit { putBoolean("reliability_ack", true) }

    // ---- Accesos directos a los ajustes del sistema (con alternativas si el fabricante no los tiene) ----

    fun openNotificationSettings(context: Context) =
        start(context, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            start(context, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
        }
    }

    /** Lista de optimización de batería (no requiere permisos especiales de Play). */
    fun openBatterySettings(context: Context) {
        if (!start(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))) openAppDetails(context)
    }

    fun openAppDetails(context: Context) =
        start(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))

    /** Pantallas propias de algunos fabricantes para el inicio automático; si no existen, abre la ficha de la app. */
    fun openAutoStart(context: Context) {
        val candidates =
            listOf(
                "com.hihonor.systemmanager" to "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
                "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
                "com.oplus.safecenter" to "com.oplus.safecenter.permission.startup.StartupAppListActivity",
                "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
                "com.samsung.android.lool" to "com.samsung.android.sm.battery.ui.BatteryActivity",
            )
        val opened = candidates.any { (pkg, cls) -> start(context, Intent().setClassName(pkg, cls)) }
        if (!opened) openAppDetails(context)
    }

    private fun start(context: Context, intent: Intent): Boolean =
        try {
            if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
}
