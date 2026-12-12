package com.alaqel.station.data.insights

import com.alaqel.station.data.local.GeneratorUnitEntity
import com.alaqel.station.data.local.MeterReadingEntity
import com.alaqel.station.data.local.SubscriberEntity
import java.text.NumberFormat
import java.util.Locale

data class SmartAlertInsight(
    val title: String,
    val detail: String,
    val severity: String, // CRITICAL, WARNING, INFO
    val meterNumber: String = ""
)

/**
 * Local analytics engine: consumption anomalies, generator/solar status, collection priorities
 * and the built-in help assistant. Everything is computed on-device from the station database.
 */
interface InsightsRepository {
    suspend fun analyzeConsumptionAndGrid(
        subscribers: List<SubscriberEntity>,
        anomalies: List<MeterReadingEntity>,
        generators: List<GeneratorUnitEntity>
    ): List<SmartAlertInsight>

    suspend fun askSupportAssistant(
        question: String,
        languageCode: String
    ): String
}

class LocalInsightsRepository : InsightsRepository {
    private val nf = NumberFormat.getNumberInstance(Locale.US).apply { maximumFractionDigits = 0 }

    override suspend fun analyzeConsumptionAndGrid(
        subscribers: List<SubscriberEntity>,
        anomalies: List<MeterReadingEntity>,
        generators: List<GeneratorUnitEntity>
    ): List<SmartAlertInsight> {
        val insights = mutableListOf<SmartAlertInsight>()

        anomalies.take(4).forEach { reading ->
            when (reading.anomalyFlag) {
                "HIGH_SPIKE" -> insights.add(
                    SmartAlertInsight(
                        title = "ارتفاع غير معتاد في الاستهلاك (${reading.meterNumber})",
                        detail = "استهلاك ${reading.subscriberName} بلغ ${nf.format(reading.consumedKwh)} ك.و.س — يتجاوز المتوسط بأكثر من 180%. يُنصح بإرسال تنبيه واتساب للمشترك وفحص العداد.",
                        severity = "WARNING",
                        meterNumber = reading.meterNumber
                    )
                )
                "ZERO_USAGE" -> insights.add(
                    SmartAlertInsight(
                        title = "اشتباه توقف أو تلاعب بالعداد (${reading.meterNumber})",
                        detail = "العداد سجل ${nf.format(reading.consumedKwh)} ك.و.س فقط رغم كونه نشطاً. يُوصى بفتح بلاغ فحص ميداني فوري.",
                        severity = "CRITICAL",
                        meterNumber = reading.meterNumber
                    )
                )
            }
        }

        generators.filter { it.sourceType == "SOLAR_PV" && it.fuelLevelPercent < 90 }.forEach { solar ->
            insights.add(
                SmartAlertInsight(
                    title = "انخفاض كفاءة الألواح الشمسية: ${solar.name}",
                    detail = "الكفاءة الحالية ${solar.fuelLevelPercent}% بسبب تراكم الغبار. يُوصى بجدولة غسيل الألواح لرفع الإنتاج المجاني وتقليل استهلاك الديزل.",
                    severity = "WARNING"
                )
            )
        }

        generators.filter { it.sourceType == "DIESEL_GEN" && it.nextServiceHours - it.runningHours < 150 }.forEach { gen ->
            val rem = (gen.nextServiceHours - gen.runningHours).coerceAtLeast(0.0)
            insights.add(
                SmartAlertInsight(
                    title = "موعد صيانة قريب: ${gen.name}",
                    detail = "متبقي ${nf.format(rem)} ساعة تشغيل فقط قبل موعد تغيير الفلاتر والزيت.",
                    severity = "WARNING"
                )
            )
        }

        val topDebtor = subscribers.maxByOrNull { it.debtBalance }
        if (topDebtor != null && topDebtor.debtBalance > 0) {
            insights.add(
                SmartAlertInsight(
                    title = "أولوية التحصيل",
                    detail = "أعلى مديونية حالياً لدى ${topDebtor.name} (${topDebtor.meterNumber}) بمبلغ ${nf.format(topDebtor.debtBalance)} ر.ي. إرسال تذكير كريمي إم فلوس قد يسرّع التحصيل.",
                    severity = "INFO",
                    meterNumber = topDebtor.meterNumber
                )
            )
        }

        return insights
    }

    override suspend fun askSupportAssistant(question: String, languageCode: String): String {
        val q = question.lowercase()
        val isAr = languageCode == "ar"
        val body = when {
            q.contains("كريمي") || q.contains("جوالي") || q.contains("دفع") || q.contains("pay") || q.contains("kuraimi") -> {
                if (isAr) {
                    "للسداد الإلكتروني في اليمن: اختر المحفظة (الكريمي إم فلوس، جوالي، ون كاش، فلوسك، أو كاش تمكين)، أدخل رقم المرجع، وسيُخصم المبلغ فوراً من مديونية العداد مع إصدار سند قبض حراري."
                } else {
                    "For Yemen e-payments: select Kuraimi Mfloos, Jawali, OneCash, Floosak, or Cash Tamkeen, enter the transfer reference, and the subscriber debt is updated immediately with a printable thermal receipt."
                }
            }
            q.contains("طابعة") || q.contains("بلوتوث") || q.contains("print") || q.contains("bluetooth") -> {
                if (isAr) {
                    "للطباعة الحرارية عبر البلوتوث: تأكد من اقتران الطابعة الحرارية (58mm/80mm) من إعدادات البلوتوث في الهاتف، ثم اضغط (طباعة حرارية) من أي فاتورة. يتم تحويل النص العربي إلى صورة نقطية عالية الدقة لتفادي تقطع الحروف."
                } else {
                    "To print via Bluetooth thermal printer: pair your 58mm/80mm ESC/POS printer in Android Bluetooth settings, then tap Thermal Print on any invoice. Arabic text is rendered as a crisp raster bitmap for universal printer compatibility."
                }
            }
            q.contains("استيراد") || q.contains("اكسل") || q.contains("10000") || q.contains("import") || q.contains("excel") -> {
                if (isAr) {
                    "لرفع كشوفات +10,000 مشترك: صدّر الكشف من النظام السابق بصيغة CSV (UTF-8 أو Arabic Windows-1256)، ثم افتح تبويب (المشتركين > استيراد كشف CSV/Excel). يقوم التطبيق باستيراد 500 سجل في كل معاملة خلال ثوانٍ."
                } else {
                    "To import 10,000+ subscribers: export your legacy table as CSV (UTF-8 or Windows-1256), then open Subscribers > Bulk Import CSV/Excel. Records are committed in 500-row SQLite transactions in seconds."
                }
            }
            else -> {
                if (isAr) {
                    "أهلاً بك في مركز الدعم الفني لمحطة العاقل (متاح 24/7): يمكنك الاستفسار عن قراءة العدادات، بوابات الدفع اليمنية، الطباعة الحرارية، أو رفع كشوفات الـ 10,000 مشترك، أو فتح بلاغ عطل فني فوري."
                } else {
                    "Welcome to Al-Aqel Power 24/7 Support: ask about meter readings, Yemen e-payment gateways, Bluetooth thermal printing, bulk 10,000+ subscriber import, or submit a technical fault ticket."
                }
            }
        }
        return body
    }
}
