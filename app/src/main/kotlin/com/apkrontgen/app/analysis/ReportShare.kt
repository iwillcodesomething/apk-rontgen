package com.apkrontgen.app.analysis

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.apkrontgen.app.BuildConfig
import com.apkrontgen.core.i18n.t
import com.apkrontgen.rules.Report
import com.apkrontgen.rules.ReportText
import com.apkrontgen.rules.VersionDiff
import java.io.File
import java.text.DateFormat
import java.util.Date

/**
 * V9: raporu PDF veya düz metin olarak, kullanıcının seçtiği uygulamaya paylaşma (ACTION_SEND).
 * Dosya uygulamanın önbelleğinde oluşur; internet izni gerekmez, APK Röntgen hiçbir şeyi kendisi göndermez.
 */
object ReportShare {
    private const val PAGE_W = 595 // A4, 1/72 inç
    private const val PAGE_H = 842
    private const val MARGIN = 40

    private fun dir(ctx: Context) = File(ctx.cacheDir, "paylas").apply { mkdirs(); listFiles()?.forEach { it.delete() } }

    private fun baseName(report: Report) =
        "apk-rontgen-" + (report.facts.manifest.packageName.ifBlank { "rapor" }).replace(Regex("[^A-Za-z0-9._-]"), "_")

    private fun now() = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date())

    fun shareText(ctx: Context, report: Report, diff: VersionDiff?): Intent {
        val text = ReportText.plain(report, now(), BuildConfig.VERSION_NAME, diff)
        val f = File(dir(ctx), baseName(report) + ".txt").apply { writeText(text) }
        return chooser(ctx, f, "text/plain", text.take(2000))
    }

    fun sharePdf(ctx: Context, report: Report, diff: VersionDiff?): Intent {
        val f = File(dir(ctx), baseName(report) + ".pdf")
        writePdf(report, diff, f)
        return chooser(ctx, f, "application/pdf", null)
    }

    private fun chooser(ctx: Context, file: File, mime: String, preview: String?): Intent {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.yalitim", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        preview?.let { send.putExtra(Intent.EXTRA_TEXT, it) }
        return Intent.createChooser(send, t("Raporu paylaş", "Share report")).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    private fun writePdf(report: Report, diff: VersionDiff?, out: File) {
        val doc = PdfDocument()
        val width = PAGE_W - 2 * MARGIN
        var pageNo = 0
        var page: PdfDocument.Page? = null
        var y = 0f

        fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
            y = MARGIN.toFloat()
            // Alt bilgi: sayfa numarası.
            val foot = TextPaint().apply { textSize = 8f; isAntiAlias = true; color = 0xFF666666.toInt() }
            page!!.canvas.drawText("APK Röntgen · $pageNo", MARGIN.toFloat(), (PAGE_H - 20).toFloat(), foot)
        }

        fun draw(text: String, size: Float, bold: Boolean, indent: Int, spaceBefore: Float) {
            val paint = TextPaint().apply {
                textSize = size; isAntiAlias = true; color = 0xFF000000.toInt()
                typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
            val w = width - indent
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, w).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
            var line = 0
            y += spaceBefore
            while (line < layout.lineCount) {
                if (page == null || y + paint.textSize * 1.4f > PAGE_H - MARGIN) newPage()
                // Sayfaya sığan satırları çiz.
                val available = PAGE_H - MARGIN - y
                var end = line
                while (end < layout.lineCount && layout.getLineBottom(end) - layout.getLineTop(line) <= available) end++
                if (end == line) end = line + 1
                val top = layout.getLineTop(line).toFloat()
                val bottom = layout.getLineBottom(end - 1).toFloat()
                val c = page!!.canvas
                c.save()
                c.translate((MARGIN + indent).toFloat(), y - top)
                c.clipRect(0f, top, w.toFloat(), bottom)
                layout.draw(c)
                c.restore()
                y += bottom - top
                line = end
                if (line < layout.lineCount) newPage()
            }
        }

        try {
        newPage()
        ReportText.blocks(report, now(), BuildConfig.VERSION_NAME, diff).forEach { b ->
            when (b) {
                is ReportText.Block.Title -> draw(b.text, 16f, true, 0, 0f)
                is ReportText.Block.Heading -> draw(b.text, 12f, true, 0, 10f)
                is ReportText.Block.Paragraph -> draw(b.text, 9.5f, false, 0, 3f)
                is ReportText.Block.Bullet -> draw("• " + b.text, 9f, false, 12 * (b.level + 1), 2f)
            }
        }
        page?.let { doc.finishPage(it) }
        out.outputStream().use { doc.writeTo(it) }
        } finally {
            // Hata olsa da yerel PDF belleği bırakılır.
            doc.close()
        }
    }
}
