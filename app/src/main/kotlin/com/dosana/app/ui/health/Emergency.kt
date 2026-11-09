package com.dosana.app.ui.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.util.Locale

/** Número de emergencias del país del teléfono y accesos para llamar o notificar. */
object Emergency {
    fun number(locale: Locale = Locale.getDefault()): String =
        when (locale.country) {
            "CL" -> "131"
            "AR" -> "107"
            "CO" -> "123"
            "PE" -> "106"
            "BR" -> "192"
            "GB" -> "999"
            "US", "CA", "MX", "UY", "PY", "PA", "CR", "SV", "GT", "HN", "DO", "EC", "VE" -> "911"
            else -> "112"
        }

    /** Plataforma ciudadana de farmacovigilancia; solo la conocemos con certeza para Chile (ISP). */
    fun adverseReactionUrl(locale: Locale = Locale.getDefault()): String? =
        when (locale.country) {
            "CL" -> "https://svi.ispch.gob.cl"
            else -> null
        }

    /** Abre el marcador con el número escrito (no llama solo y no requiere permisos). */
    fun dial(context: Context, number: String = number()) {
        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))) }
    }

    fun open(context: Context, url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }
}
