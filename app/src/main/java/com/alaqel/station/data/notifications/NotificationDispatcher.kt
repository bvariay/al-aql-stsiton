package com.alaqel.station.data.notifications

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.alaqel.station.data.local.SubscriberEntity
import java.text.NumberFormat
import java.util.Locale

class NotificationDispatcher(private val context: Context) {
    private val numFormat = NumberFormat.getNumberInstance(Locale.US).apply { maximumFractionDigits = 0 }

    fun normalizeYemenPhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.startsWith("967") -> digits
            digits.startsWith("00967") -> digits.removePrefix("00")
            digits.startsWith("0") && digits.length >= 9 -> "967${digits.drop(1)}"
            digits.length == 9 -> "967$digits"
            else -> digits
        }
    }

    fun buildInvoiceMessage(
        subscriber: SubscriberEntity,
        consumedKwh: Double? = null,
        invoiceAmount: Double? = null
    ): String = buildString {
        appendLine("⚡ *محطة العاقل لتوليد وتوزيع الكهرباء*")
        appendLine("الأخ/ت: ${subscriber.name}")
        appendLine("رقم العداد: ${subscriber.meterNumber}")
        if (consumedKwh != null && invoiceAmount != null) {
            appendLine("الاستهلاك الحالي: ${numFormat.format(consumedKwh)} ك.و.س")
            appendLine("قيمة الفاتورة: ${numFormat.format(invoiceAmount)} ر.ي")
        }
        appendLine("إجمالي الرصيد المستحق: ${numFormat.format(subscriber.debtBalance)} ر.ي")
        appendLine("يمكنكم السداد عبر: الكريمي (إم فلوس) • جوالي • ون كاش • فلوسك • كاش")
        append("للدعم الفني على مدار الساعة تواصلوا معنا في أي وقت.")
    }

    fun openWhatsApp(phone: String, message: String): Result<Unit> = runCatching {
        val intlPhone = normalizeYemenPhone(phone)
        val encoded = Uri.encode(message)
        val url = "https://wa.me/$intlPhone?text=$encoded"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openSms(phone: String, message: String): Result<Unit> = runCatching {
        val cleanPhone = phone.filter { it.isDigit() || it == '+' }
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$cleanPhone")).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
