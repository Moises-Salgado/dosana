package com.farmatrack.app.ui.doctor

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.farmatrack.app.domain.Dates
import java.io.File

/** Genera un PDF A4 a partir del texto del reporte (los *asteriscos* marcan títulos). */
object ReportPdf {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 48f
    private const val BRAND = 0xFF0B6E5F.toInt()

    fun create(context: Context, reportText: String, fileStem: String): File {
        val document = PdfDocument()
        val body =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF1B1F1E.toInt()
                textSize = 10.5f
            }
        val heading =
            TextPaint(body).apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 12f
                color = BRAND
            }
        val muted = TextPaint(body).apply { color = 0xFF5C6663.toInt(); textSize = 9f }
        val width = (PAGE_WIDTH - 2 * MARGIN).toInt()

        var pageNumber = 0
        var page: PdfDocument.Page? = null
        var y = 0f

        fun finishPage() {
            page?.let { p ->
                p.canvas.drawText("FarmaTrack · página $pageNumber", MARGIN, PAGE_HEIGHT - 24f, muted)
                document.finishPage(p)
            }
        }

        fun newPage() {
            finishPage()
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            val canvas = page!!.canvas
            if (pageNumber == 1) {
                val band = Paint().apply { color = BRAND }
                canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 86f, band)
                val title =
                    TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        textSize = 20f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                canvas.drawText("Ficha clínica de tratamiento", MARGIN, 46f, title)
                val sub = TextPaint(title).apply { textSize = 10f; typeface = Typeface.DEFAULT }
                canvas.drawText("Tratamiento activo · adherencia · efectos secundarios", MARGIN, 66f, sub)
                y = 116f
            } else {
                y = MARGIN
            }
        }

        fun draw(text: String, paint: TextPaint, spacingAfter: Float) {
            val layout =
                StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2f, 1f)
                    .build()
            if (page == null || y + layout.height > PAGE_HEIGHT - 56f) newPage()
            val canvas = page!!.canvas
            canvas.save()
            canvas.translate(MARGIN, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + spacingAfter
        }

        newPage()
        reportText.lines().drop(1).forEach { raw ->
            val line = raw.trimEnd()
            when {
                line.isBlank() -> y += 6f
                line.startsWith("*") && line.endsWith("*") && line.length > 2 && !line.startsWith("* ") ->
                    draw(line.trim('*'), heading, 4f)
                line.startsWith("_") && line.endsWith("_") -> draw(line.trim('_'), muted, 2f)
                else -> draw(line.replace("*", ""), body, 1f)
            }
        }
        finishPage()

        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "$fileStem.pdf")
        file.outputStream().use(document::writeTo)
        document.close()
        return file
    }

    fun share(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Ficha clínica de tratamiento")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        context.startActivity(Intent.createChooser(send, "Compartir PDF").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    fun fileStem(name: String, date: java.time.LocalDate): String {
        val safe = name.trim().ifBlank { "paciente" }.lowercase().replace(Regex("[^a-z0-9áéíóúñ]+"), "_").trim('_')
        return "ficha_${safe}_${Dates.full(date).replace('/', '-')}"
    }
}
