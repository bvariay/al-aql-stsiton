package com.alaqel.station.data.importexport

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.alaqel.station.data.local.MeterReadingEntity
import com.alaqel.station.data.local.SubscriberEntity
import com.alaqel.station.data.local.TransactionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ReportExporter(private val context: Context) {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    private val numFormat = NumberFormat.getNumberInstance(Locale.US).apply {
        maximumFractionDigits = 0
    }

    private fun exportDir(): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getShareIntent(uri: Uri, mimeType: String, title: String): Intent {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(intent, title)
    }

    suspend fun exportFinancialPdf(
        subscribers: List<SubscriberEntity>,
        transactions: List<TransactionEntity>,
        totalCollections: Double,
        totalExpenses: Double,
        totalDebt: Double,
        targetUri: Uri? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val document = PdfDocument()
            val pageWidth = 595 // A4
            val pageHeight = 842
            var pageNum = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas = page.canvas

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(11, 29, 58)
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(71, 85, 105)
                textSize = 11f
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 11f
            }
            val headerBgPaint = Paint().apply { color = Color.rgb(11, 29, 58) }
            val accentPaint = Paint().apply { color = Color.rgb(245, 158, 11) }
            val dividerPaint = Paint().apply {
                color = Color.rgb(203, 213, 225)
                strokeWidth = 1f
            }

            // Top Banner
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 76f, headerBgPaint)
            canvas.drawRect(0f, 76f, pageWidth.toFloat(), 80f, accentPaint)

            val whiteTitle = TextPaint(titlePaint).apply { color = Color.WHITE }
            drawTextBlock(canvas, "محطة العاقل لتوليد وتوزيع الكهرباء — التقرير المالي الشامل", whiteTitle, 28f, 18f, pageWidth - 56)
            val whiteSub = TextPaint(subPaint).apply { color = Color.rgb(203, 213, 225) }
            drawTextBlock(canvas, "تاريخ التقرير: ${dateFormat.format(Date())} | إجمالي المشتركين: ${subscribers.size}", whiteSub, 28f, 46f, pageWidth - 56)

            var y = 98f
            val netProfit = totalCollections - totalExpenses
            val summaryText = buildString {
                appendLine("ملخص الأداء المالي (بالريال اليمني YER):")
                appendLine("• إجمالي التحصيل النقدي والإلكتروني: ${numFormat.format(totalCollections)} ر.ي")
                appendLine("• إجمالي المصروفات (الوقود والصيانة): ${numFormat.format(totalExpenses)} ر.ي")
                appendLine("• صافي التدفق النقدي: ${numFormat.format(netProfit)} ر.ي")
                appendLine("• إجمالي المديونيات المستحقة لدى المشتركين: ${numFormat.format(totalDebt)} ر.ي")
            }
            y += drawTextBlock(canvas, summaryText, bodyPaint, 28f, y, pageWidth - 56) + 12f
            canvas.drawLine(28f, y, pageWidth - 28f, y, dividerPaint)
            y += 14f

            y += drawTextBlock(canvas, "أحدث الحركات المالية وبوابات الدفع:", titlePaint.apply { textSize = 14f }, 28f, y, pageWidth - 56) + 8f

            for (tx in transactions.take(45)) {
                if (y > pageHeight - 60f) {
                    document.finishPage(page)
                    pageNum++
                    page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    y = 36f
                }
                val row = "${tx.invoiceNumber} | ${tx.subscriberName} | ${gatewayLabel(tx.paymentGateway)} | ${numFormat.format(tx.amount)} ر.ي | ${dateFormat.format(Date(tx.createdAt))}"
                y += drawTextBlock(canvas, row, bodyPaint, 28f, y, pageWidth - 56) + 4f
                canvas.drawLine(28f, y, pageWidth - 28f, y, dividerPaint)
                y += 6f
            }

            document.finishPage(page)

            if (targetUri != null) {
                context.contentResolver.openOutputStream(targetUri)?.use { document.writeTo(it) }
                    ?: error("تعذر الحفظ في المسار المحدد")
                document.close()
                targetUri
            } else {
                val file = File(exportDir(), "AlAqel_Financial_Report_${System.currentTimeMillis()}.pdf")
                FileOutputStream(file).use { document.writeTo(it) }
                document.close()
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
        }
    }

    suspend fun exportInvoicePdf(
        subscriber: SubscriberEntity,
        reading: MeterReadingEntity?
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val document = PdfDocument()
            val pageWidth = 420
            val pageHeight = 600
            val page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
            val canvas = page.canvas

            val headerBg = Paint().apply { color = Color.rgb(11, 29, 58) }
            val amberPaint = Paint().apply { color = Color.rgb(245, 158, 11) }
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 68f, headerBg)
            canvas.drawRect(0f, 68f, pageWidth.toFloat(), 72f, amberPaint)

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 15f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 12f
            }

            drawTextBlock(canvas, "محطة العاقل لتوليد وتوزيع الكهرباء", titlePaint, 20f, 16f, pageWidth - 40)
            drawTextBlock(canvas, "إشعار فاتورة استهلاك كهرباء", titlePaint.apply { textSize = 12f }, 20f, 40f, pageWidth - 40)

            val prev = reading?.previousValue ?: subscriber.previousReading
            val curr = reading?.newValue ?: subscriber.currentReading
            val kwh = reading?.consumedKwh ?: (curr - prev).coerceAtLeast(0.0)
            val energyCost = kwh * subscriber.tariffPerKwh
            val invoiceTotal = energyCost + subscriber.fixedMonthlyFee

            val body = buildString {
                appendLine("رقم العداد: ${subscriber.meterNumber}")
                appendLine("اسم المشترك: ${subscriber.name}")
                appendLine("المنطقة / المغذي: ${subscriber.zone}")
                appendLine("الهاتف: ${subscriber.phone}")
                appendLine("----------------------------------------")
                appendLine("القراءة السابقة: ${numFormat.format(prev)} ك.و.س")
                appendLine("القراءة الحالية: ${numFormat.format(curr)} ك.و.س")
                appendLine("الاستهلاك الشهري: ${numFormat.format(kwh)} ك.و.س")
                appendLine("التعرفة: ${numFormat.format(subscriber.tariffPerKwh)} ر.ي / ك.و.س")
                appendLine("قيمة الاستهلاك: ${numFormat.format(energyCost)} ر.ي")
                appendLine("الرسوم الثابتة: ${numFormat.format(subscriber.fixedMonthlyFee)} ر.ي")
                appendLine("قيمة الفاتورة الحالية: ${numFormat.format(invoiceTotal)} ر.ي")
                appendLine("----------------------------------------")
                appendLine("الرصيد / المديونية المتبقية: ${numFormat.format(subscriber.debtBalance)} ر.ي")
                appendLine("تاريخ الإصدار: ${dateFormat.format(Date())}")
                appendLine("")
                appendLine("طرق السداد الإلكتروني المتاحة:")
                appendLine("بنك الكريمي (إم فلوس) • جوالي • ون كاش • فلوسك • كاش تمكين")
            }

            drawTextBlock(canvas, body, bodyPaint, 20f, 90f, pageWidth - 40)
            document.finishPage(page)

            val file = File(exportDir(), "Invoice_${subscriber.meterNumber}_${System.currentTimeMillis()}.pdf")
            FileOutputStream(file).use { document.writeTo(it) }
            document.close()
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
    }

    /**
     * Exports a real Microsoft Excel SpreadsheetML (.xls) XML workbook with styled Arabic sheets
     * for Subscribers and Financial Transactions, or writes to SAF CreateDocument URI.
     */
    suspend fun exportExcelWorkbook(
        subscribers: List<SubscriberEntity>,
        transactions: List<TransactionEntity>,
        targetUri: Uri? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val xml = buildSpreadsheetMl(subscribers, transactions)
            if (targetUri != null) {
                context.contentResolver.openOutputStream(targetUri)?.use { out ->
                    out.write(xml.toByteArray(Charsets.UTF_8))
                } ?: error("تعذر الحفظ في المسار المحدد")
                targetUri
            } else {
                val file = File(exportDir(), "AlAqel_Station_Workbook_${System.currentTimeMillis()}.xls")
                file.writeText(xml, Charsets.UTF_8)
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
        }
    }

    suspend fun exportImportCsvTemplate(targetUri: Uri? = null): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val sb = StringBuilder("\uFEFF")
            sb.appendLine("رقم العداد,اسم المشترك,الهاتف,المغذي,النوع,القراءة السابقة,القراءة الحالية,المديونية,التعرفة")
            sb.appendLine("AQ-15001,أحمد,,المغذي الأول - شارع تعز,منزلي,1200,1360,15000,280")
            sb.appendLine("AQ-15002,علي,,المغذي الثاني - حدة,تجاري,8400,9120,45000,320")
            sb.appendLine("AQ-15003,زيد,,المغذي الرابع - المنطقة الصناعية,صناعي,21000,23500,120000,350")
            if (targetUri != null) {
                context.contentResolver.openOutputStream(targetUri)?.use { it.write(sb.toString().toByteArray(Charsets.UTF_8)) }
                targetUri
            } else {
                val file = File(exportDir(), "AlAqel_Import_Template.csv")
                file.writeText(sb.toString(), Charsets.UTF_8)
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
        }
    }

    private fun buildSpreadsheetMl(
        subscribers: List<SubscriberEntity>,
        transactions: List<TransactionEntity>
    ): String {
        fun esc(v: String) = v.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine("""<?mso-application progid="Excel.Sheet"?>""")
        sb.appendLine("""<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet" xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">""")
        sb.appendLine("""<Styles><Style ss:ID="Header"><Font ss:Bold="1" ss:Color="#FFFFFF"/><Interior ss:Color="#0B1D3A" ss:Pattern="Solid"/></Style></Styles>""")

        // Sheet 1: Subscribers
        sb.appendLine("""<Worksheet ss:Name="المشتركين"><Table>""")
        sb.appendLine("""<Row>""")
        listOf("رقم العداد", "الاسم", "الهاتف", "المغذي", "النوع", "القراءة السابقة", "القراءة الحالية", "المديونية (ر.ي)", "الحالة").forEach {
            sb.append("""<Cell ss:StyleID="Header"><Data ss:Type="String">${esc(it)}</Data></Cell>""")
        }
        sb.appendLine("""</Row>""")
        for (s in subscribers) {
            sb.append("""<Row>""")
            sb.append("""<Cell><Data ss:Type="String">${esc(s.meterNumber)}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="String">${esc(s.name)}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="String">${esc(s.phone)}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="String">${esc(s.zone)}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="String">${esc(s.subscriptionType)}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="Number">${s.previousReading}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="Number">${s.currentReading}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="Number">${s.debtBalance}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="String">${esc(s.status)}</Data></Cell>""")
            sb.appendLine("""</Row>""")
        }
        sb.appendLine("""</Table></Worksheet>""")

        // Sheet 2: Transactions
        sb.appendLine("""<Worksheet ss:Name="الحسابات والمعاملات"><Table>""")
        sb.appendLine("""<Row>""")
        listOf("رقم السند", "المشترك / البيان", "رقم العداد", "النوع", "المبلغ (ر.ي)", "بوابة الدفع", "المرجع", "التاريخ").forEach {
            sb.append("""<Cell ss:StyleID="Header"><Data ss:Type="String">${esc(it)}</Data></Cell>""")
        }
        sb.appendLine("""</Row>""")
        for (tx in transactions) {
            sb.append("""<Row>""")
            sb.append("""<Cell><Data ss:Type="String">${esc(tx.invoiceNumber)}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="String">${esc(tx.subscriberName)}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="String">${esc(tx.meterNumber)}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="String">${esc(tx.type)}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="Number">${tx.amount}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="String">${esc(gatewayLabel(tx.paymentGateway))}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="String">${esc(tx.gatewayReference)}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="String">${esc(dateFormat.format(Date(tx.createdAt)))}</Data></Cell>""")
            sb.appendLine("""</Row>""")
        }
        sb.appendLine("""</Table></Worksheet>""")
        sb.appendLine("""</Workbook>""")
        return sb.toString()
    }

    private fun drawTextBlock(
        canvas: android.graphics.Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int
    ): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.15f)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    private fun gatewayLabel(gateway: String): String = when (gateway) {
        "KURAIMI_MFLOOS" -> "بنك الكريمي (إم فلوس)"
        "JAWALI" -> "محفظة جوالي"
        "ONECASH" -> "ون كاش"
        "FLOOSAK" -> "فلوسك"
        "CASH_TAMKEEN" -> "كاش تمكين"
        "CASH" -> "نقدي"
        else -> "داخلي"
    }
}
