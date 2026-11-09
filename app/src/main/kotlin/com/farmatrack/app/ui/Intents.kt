package com.farmatrack.app.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.farmatrack.app.AppContainer
import com.farmatrack.app.FarmaTrackApp

@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as FarmaTrackApp).container

/** Acciones que abren otras apps (WhatsApp, correo, compartir) con manejo de errores. */
object ExternalActions {
    fun shareText(context: Context, text: String, subject: String? = null) {
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                subject?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
            }
        tryStart(context, Intent.createChooser(send, "Compartir reporte"))
    }

    /** Envía por WhatsApp: directo al chat del médico si hay número, o eligiendo el contacto. */
    fun whatsApp(context: Context, text: String, phone: String?) {
        val digits = phone?.filter { it.isDigit() }.orEmpty()
        if (digits.length >= 8) {
            val url = "https://wa.me/$digits?text=" + Uri.encode(text)
            if (tryStart(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))) return
        }
        listOf("com.whatsapp", "com.whatsapp.w4b").forEach { pkg ->
            val intent =
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    setPackage(pkg)
                    putExtra(Intent.EXTRA_TEXT, text)
                }
            if (tryStart(context, intent)) return
        }
        toast(context, "WhatsApp no está instalado. Usa \"Compartir\".")
    }

    fun email(context: Context, to: String?, subject: String, body: String) {
        val uri =
            Uri.parse(
                "mailto:" + Uri.encode(to.orEmpty()) +
                    "?subject=" + Uri.encode(subject) + "&body=" + Uri.encode(body),
            )
        if (!tryStart(context, Intent(Intent.ACTION_SENDTO, uri))) toast(context, "No hay una app de correo configurada.")
    }

    fun copy(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        toast(context, "Copiado al portapapeles")
    }

    fun toast(context: Context, message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

    private fun tryStart(context: Context, intent: Intent): Boolean =
        try {
            if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
}
