package com.dosana.app.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.dosana.app.AppContainer
import com.dosana.app.DosanaApp
import com.dosana.app.R

@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as DosanaApp).container

/** Acciones que abren otras apps (WhatsApp, correo, compartir) con manejo de errores. */
object ExternalActions {
    fun shareText(context: Context, text: String, subject: String? = null) {
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                subject?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
            }
        tryStart(context, Intent.createChooser(send, context.getString(R.string.share_report)))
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
        toast(context, context.getString(R.string.intent_no_whatsapp))
    }

    fun email(context: Context, to: String?, subject: String, body: String) {
        val uri =
            Uri.parse(
                "mailto:" + Uri.encode(to.orEmpty()) +
                    "?subject=" + Uri.encode(subject) + "&body=" + Uri.encode(body),
            )
        if (!tryStart(context, Intent(Intent.ACTION_SENDTO, uri))) toast(context, context.getString(R.string.intent_no_email))
    }

    fun copy(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        toast(context, context.getString(R.string.intent_copied))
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
