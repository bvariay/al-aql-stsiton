package com.alaqel.station.data.printer

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.alaqel.station.data.local.MeterReadingEntity
import com.alaqel.station.data.local.SubscriberEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class PairedPrinter(
    val name: String,
    val address: String
)

class BluetoothThermalPrinter(private val context: Context) {

    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private val numFormat = NumberFormat.getNumberInstance(Locale.US).apply { maximumFractionDigits = 0 }
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

    private val bluetoothAdapter: BluetoothAdapter?
        get() = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    fun isBluetoothSupported(): Boolean = bluetoothAdapter != null
    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun getPairedPrinters(): List<PairedPrinter> {
        val adapter = bluetoothAdapter ?: return emptyList()
        return runCatching {
            adapter.bondedDevices.orEmpty().map { device: BluetoothDevice ->
                PairedPrinter(
                    name = device.name ?: "Bluetooth Printer",
                    address = device.address
                )
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Renders a crisp 384px-wide (58mm thermal paper) Arabic+English receipt Bitmap.
     * Rendering as a raster bitmap ensures Arabic shaping prints flawlessly on all ESC/POS printers.
     */
    fun buildReceiptBitmap(
        subscriber: SubscriberEntity,
        reading: MeterReadingEntity? = null,
        paidAmount: Double? = null,
        gatewayLabel: String? = null,
        receiptNo: String? = null
    ): Bitmap {
        val width = 384
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 17f
        }

        val prev = reading?.previousValue ?: subscriber.previousReading
        val curr = reading?.newValue ?: subscriber.currentReading
        val kwh = reading?.consumedKwh ?: (curr - prev).coerceAtLeast(0.0)
        val invoiceTotal = kwh * subscriber.tariffPerKwh + subscriber.fixedMonthlyFee

        val content = buildString {
            appendLine("رقم العداد: ${subscriber.meterNumber}")
            appendLine("المشترك: ${subscriber.name}")
            appendLine("المنطقة: ${subscriber.zone}")
            if (!receiptNo.isNullOrBlank()) appendLine("رقم السند: $receiptNo")
            appendLine("التاريخ: ${dateFormat.format(Date())}")
            appendLine("--------------------------------")
            if (paidAmount != null) {
                appendLine("إيصال سداد دفعة مالية")
                appendLine("المبلغ المسدد: ${numFormat.format(paidAmount)} ر.ي")
                if (!gatewayLabel.isNullOrBlank()) appendLine("طريقة الدفع: $gatewayLabel")
            } else {
                appendLine("القراءة السابقة: ${numFormat.format(prev)} ك.و.س")
                appendLine("القراءة الحالية: ${numFormat.format(curr)} ك.و.س")
                appendLine("الاستهلاك: ${numFormat.format(kwh)} ك.و.س")
                appendLine("التعرفة: ${numFormat.format(subscriber.tariffPerKwh)} ر.ي")
                appendLine("رسوم ثابتة: ${numFormat.format(subscriber.fixedMonthlyFee)} ر.ي")
                appendLine("فاتورة الفترة: ${numFormat.format(invoiceTotal)} ر.ي")
            }
            appendLine("--------------------------------")
            appendLine("الرصيد المتبقي: ${numFormat.format(subscriber.debtBalance)} ر.ي")
            appendLine("")
            appendLine("شكراً لاشتراككم — خدمة 24 ساعة")
        }

        val headerLayout = StaticLayout.Builder.obtain(
            "محطة العاقل للكهرباء", 0, 21, titlePaint, width - 24
        ).setAlignment(Layout.Alignment.ALIGN_CENTER).build()

        val subHeader = if (paidAmount != null) "سند قبض إلكتروني / نقدي" else "فاتورة استهلاك طاقة كهربائية"
        val subLayout = StaticLayout.Builder.obtain(
            subHeader, 0, subHeader.length, boldPaint, width - 24
        ).setAlignment(Layout.Alignment.ALIGN_CENTER).build()

        val bodyLayout = StaticLayout.Builder.obtain(
            content, 0, content.length, bodyPaint, width - 24
        ).setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.15f)
            .build()

        val totalHeight = 20 + headerLayout.height + 6 + subLayout.height + 16 + bodyLayout.height + 28
        val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        var y = 16f
        canvas.save(); canvas.translate(12f, y); headerLayout.draw(canvas); canvas.restore()
        y += headerLayout.height + 6f
        canvas.save(); canvas.translate(12f, y); subLayout.draw(canvas); canvas.restore()
        y += subLayout.height + 8f

        val linePaint = Paint().apply { color = Color.BLACK; strokeWidth = 2f }
        canvas.drawLine(12f, y, (width - 12).toFloat(), y, linePaint)
        y += 10f

        canvas.save(); canvas.translate(12f, y); bodyLayout.draw(canvas); canvas.restore()
        return bitmap
    }

    @SuppressLint("MissingPermission")
    suspend fun printBitmapOverBluetooth(
        printerAddress: String,
        bitmap: Bitmap
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val adapter = bluetoothAdapter ?: error("البلوتوث غير متوفر على هذا الجهاز")
            if (!adapter.isEnabled) error("يرجى تفعيل البلوتوث أولاً")
            val device = adapter.getRemoteDevice(printerAddress)
            val socket = device.createRfcommSocketToServiceRecord(sppUuid)
            socket.use { s ->
                adapter.cancelDiscovery()
                s.connect()
                val out = s.outputStream
                out.write(byteArrayOf(0x1B, 0x40)) // ESC @ initialize
                out.write(encodeEscPosRasterBitmap(bitmap))
                out.write(byteArrayOf(0x1B, 0x64, 0x04)) // Feed 4 lines
                out.write(byteArrayOf(0x1D, 0x56, 0x42, 0x00)) // Partial cut
                out.flush()
            }
        }
    }

    private fun encodeEscPosRasterBitmap(bitmap: Bitmap): ByteArray {
        val width = bitmap.width
        val height = bitmap.height
        val widthBytes = (width + 7) / 8
        val result = ArrayList<Byte>(8 + widthBytes * height)
        // GS v 0 m xL xH yL yH
        result.add(0x1D)
        result.add(0x76)
        result.add(0x30)
        result.add(0x00)
        result.add((widthBytes and 0xFF).toByte())
        result.add(((widthBytes shr 8) and 0xFF).toByte())
        result.add((height and 0xFF).toByte())
        result.add(((height shr 8) and 0xFF).toByte())

        for (y in 0 until height) {
            for (xb in 0 until widthBytes) {
                var byteVal = 0
                for (bit in 0 until 8) {
                    val x = xb * 8 + bit
                    if (x < width) {
                        val pixel = bitmap.getPixel(x, y)
                        val lum = (Color.red(pixel) * 0.299 + Color.green(pixel) * 0.587 + Color.blue(pixel) * 0.114)
                        if (lum < 150) {
                            byteVal = byteVal or (1 shl (7 - bit))
                        }
                    }
                }
                result.add(byteVal.toByte())
            }
        }
        return result.toByteArray()
    }
}
