package com.dosana.app.ui.doctor

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.dosana.app.R
import com.dosana.app.data.db.Measurement
import com.dosana.app.data.db.MeasurementType
import com.dosana.app.domain.ClinicalReport
import com.dosana.app.domain.Dates
import com.dosana.app.domain.Health
import com.dosana.app.domain.HealthUnits
import com.dosana.app.domain.TrendUnit
import com.dosana.app.domain.label
import java.io.File
import java.time.LocalDate

/** Genera un PDF A4 a partir del texto del reporte (los *asteriscos* marcan títulos) y, opcionalmente, gráficos. */
object ReportPdf {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 48f
    private const val BRAND = 0xFF0B6E5F.toInt()
    private const val SUCCESS = 0xFF2E7D32.toInt()
    private const val WARNING = 0xFFB26A00.toInt()
    private const val ERROR = 0xFFC62828.toInt()
    private const val SECOND = 0xFF3F6278.toInt()

    fun create(
        context: Context,
        report: ClinicalReport,
        reportText: String,
        measurements: List<Measurement>,
        units: HealthUnits,
        withCharts: Boolean,
        fileStem: String,
    ): File {
        val document = PdfDocument()
        val body = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1B1F1E.toInt(); textSize = 10.5f }
        val heading = TextPaint(body).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 12f; color = BRAND }
        val muted = TextPaint(body).apply { color = 0xFF5C6663.toInt(); textSize = 9f }
        val width = (PAGE_WIDTH - 2 * MARGIN).toInt()

        var pageNumber = 0
        var page: PdfDocument.Page? = null
        var y = 0f

        fun finishPage() {
            page?.let { p ->
                p.canvas.drawText(context.getString(R.string.pdf_page, pageNumber), MARGIN, PAGE_HEIGHT - 24f, muted)
                document.finishPage(p)
            }
        }

        fun newPage() {
            finishPage()
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            val canvas = page!!.canvas
            if (pageNumber == 1) {
                canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 86f, Paint().apply { color = BRAND })
                val title = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 20f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
                canvas.drawText(context.getString(R.string.report_subject), MARGIN, 46f, title)
                val sub = TextPaint(title).apply { textSize = 10f; typeface = Typeface.DEFAULT }
                canvas.drawText(context.getString(R.string.pdf_subtitle), MARGIN, 66f, sub)
                y = 116f
            } else {
                y = MARGIN
            }
        }

        fun ensure(space: Float) {
            if (page == null || y + space > PAGE_HEIGHT - 56f) newPage()
        }

        fun draw(text: String, paint: TextPaint, spacingAfter: Float) {
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(2f, 1f).build()
            ensure(layout.height.toFloat())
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
                line.startsWith("*") && line.endsWith("*") && line.length > 2 && !line.startsWith("* ") -> draw(line.trim('*'), heading, 4f)
                line.startsWith("_") && line.endsWith("_") -> draw(line.trim('_'), muted, 2f)
                else -> draw(line.replace("*", ""), body, 1f)
            }
        }

        if (withCharts) {
            newPage()
            draw(context.getString(R.string.pdf_charts), heading.apply { textSize = 14f }, 10f)
            heading.textSize = 12f
            if (report.trend.periods.isNotEmpty() && report.overall.expected > 0) {
                draw(context.getString(R.string.pdf_charts_adherence), heading, 6f)
                ensure(CHART_HEIGHT + 30f)
                drawBars(page!!.canvas, report, RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + CHART_HEIGHT), muted)
                y += CHART_HEIGHT + 30f
            }
            measurements.groupBy { it.type }.filter { it.value.size >= 2 }.toSortedMap(compareBy { it.ordinal }).forEach { (type, list) ->
                draw("${type.label()} (${Health.unit(type, units)})", heading, 6f)
                ensure(CHART_HEIGHT + 30f)
                drawLine(page!!.canvas, type, list.sortedBy { it.takenAt }, units, RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + CHART_HEIGHT), muted)
                y += CHART_HEIGHT + 30f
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

    private const val CHART_HEIGHT = 150f

    private fun colorFor(percent: Int?): Int =
        when {
            percent == null -> 0xFFB0B8B5.toInt()
            percent >= 80 -> SUCCESS
            percent >= 50 -> WARNING
            else -> ERROR
        }

    private fun drawBars(canvas: Canvas, report: ClinicalReport, area: RectF, label: TextPaint) {
        val periods = report.trend.periods
        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE6ECEA.toInt() }
        val chartBottom = area.bottom - 16f
        val chartTop = area.top + 14f
        val slot = area.width() / periods.size
        val barWidth = slot * 0.6f
        val small = TextPaint(label).apply { textSize = 7.5f; textAlign = Paint.Align.CENTER }
        periods.forEachIndexed { i, period ->
            val cx = area.left + slot * i + slot / 2
            canvas.drawRoundRect(RectF(cx - barWidth / 2, chartTop, cx + barWidth / 2, chartBottom), 4f, 4f, track)
            val pct = period.stats.percent
            if (pct != null && pct > 0) {
                val top = chartBottom - (chartBottom - chartTop) * pct / 100f
                canvas.drawRoundRect(RectF(cx - barWidth / 2, top, cx + barWidth / 2, chartBottom), 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorFor(pct) })
            }
            canvas.drawText(pct?.let { "$it%" } ?: "—", cx, area.top + 8f, small)
            val text = if (report.trend.unit == TrendUnit.WEEK) Dates.dayMonth(period.from) else Dates.monthShort(period.from)
            canvas.drawText(text, cx, area.bottom - 4f, small)
        }
    }

    private fun drawLine(canvas: Canvas, type: MeasurementType, list: List<Measurement>, units: HealthUnits, area: RectF, label: TextPaint) {
        val main = list.map { Health.toDisplay(type, it.value, units).toFloat() }
        val second = list.mapNotNull { it.value2?.toFloat() }.takeIf { it.size == list.size }
        val all = main + second.orEmpty()
        val low = all.min()
        val high = all.max().let { if (it - low < 1e-3f) low + 1f else it }
        val chartTop = area.top + 8f
        val chartBottom = area.bottom - 16f
        val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD5DBD9.toInt(); strokeWidth = 0.8f; pathEffect = DashPathEffect(floatArrayOf(4f, 4f), 0f) }
        listOf(0f, 0.5f, 1f).forEach { f -> canvas.drawLine(area.left, chartTop + (chartBottom - chartTop) * f, area.right, chartTop + (chartBottom - chartTop) * f, grid) }
        val small = TextPaint(label).apply { textSize = 7.5f }
        canvas.drawText(Health.formatValue(type, Health.fromDisplay(type, high.toDouble(), units), units), area.left, chartTop - 1f, small)
        canvas.drawText(Health.formatValue(type, Health.fromDisplay(type, low.toDouble(), units), units), area.left, chartBottom + 9f, small)
        fun series(values: List<Float>, color: Int) {
            val step = if (values.size == 1) 0f else area.width() / (values.size - 1)
            val path = Path()
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = 1.8f }
            val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
            values.forEachIndexed { i, v ->
                val x = area.left + i * step
                val yy = chartBottom - (v - low) / (high - low) * (chartBottom - chartTop)
                if (i == 0) path.moveTo(x, yy) else path.lineTo(x, yy)
                canvas.drawCircle(x, yy, 2f, dot)
            }
            canvas.drawPath(path, stroke)
        }
        series(main, BRAND)
        second?.let { series(it, SECOND) }
        val dates = TextPaint(small).apply { textAlign = Paint.Align.RIGHT }
        val first = list.first().takenAt.atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        val last = list.last().takenAt.atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        canvas.drawText("${Dates.dayMonth(first)} – ${Dates.dayMonth(last)}", area.right, area.bottom - 2f, dates)
    }

    fun share(context: Context, file: File, subject: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.pdf_share)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    fun fileStem(name: String, date: LocalDate): String {
        val safe = name.trim().ifBlank { "dosana" }.lowercase().replace(Regex("[^a-z0-9áéíóúñãõç]+"), "_").trim('_')
        return "dosana_${safe}_${Dates.full(date).replace('/', '-')}"
    }
}
