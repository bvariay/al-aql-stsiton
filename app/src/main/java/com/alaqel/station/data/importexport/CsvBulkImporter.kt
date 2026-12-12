package com.alaqel.station.data.importexport

import android.content.Context
import android.net.Uri
import com.alaqel.station.data.local.SubscriberDao
import com.alaqel.station.data.local.SubscriberEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.charset.Charset

data class BulkImportResult(
    val totalRows: Int,
    val importedCount: Int,
    val skippedCount: Int,
    val durationMs: Long
)

class CsvBulkImporter(
    private val context: Context,
    private val subscriberDao: SubscriberDao
) {
    /**
     * High-speed streaming CSV/Excel-CSV importer optimized for 10,000+ subscribers.
     * Supports UTF-8 (with BOM) and Windows-1256 (Arabic Excel ANSI CSV),
     * auto-detects delimiters (comma, semicolon, tab), and commits in 500-row SQLite transactions.
     */
    suspend fun importFromUri(
        uri: Uri,
        onProgress: (processed: Int, imported: Int) -> Unit
    ): Result<BulkImportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val start = System.currentTimeMillis()
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("تعذر قراءة الملف المحدد")

            val charset = detectCharset(bytes)
            val text = String(bytes, charset).removePrefix("\uFEFF")
            val reader = BufferedReader(text.reader())

            val headerLine = reader.readLine() ?: error("الملف فارغ")
            val delimiter = detectDelimiter(headerLine)
            val headers = parseCsvLine(headerLine, delimiter).map { normalizeHeader(it) }

            val colMap = mapColumns(headers)
            val batch = ArrayList<SubscriberEntity>(500)
            var processed = 0
            var imported = 0
            var skipped = 0
            val now = System.currentTimeMillis()

            var line: String? = reader.readLine()
            while (line != null) {
                if (line.isNotBlank()) {
                    processed++
                    val cols = parseCsvLine(line, delimiter)
                    val entity = rowToSubscriber(cols, colMap, processed, now)
                    if (entity != null) {
                        batch.add(entity)
                        imported++
                    } else {
                        skipped++
                    }

                    if (batch.size >= 500) {
                        subscriberDao.upsertBatch(batch.toList())
                        batch.clear()
                        onProgress(processed, imported)
                    }
                }
                line = reader.readLine()
            }

            if (batch.isNotEmpty()) {
                subscriberDao.upsertBatch(batch.toList())
                batch.clear()
            }
            onProgress(processed, imported)

            BulkImportResult(
                totalRows = processed,
                importedCount = imported,
                skippedCount = skipped,
                durationMs = System.currentTimeMillis() - start
            )
        }
    }

    /**
     * Generates a realistic batch of subscribers (e.g., 10,000 rows) directly into Room
     * in chunked transactions so the station owner can benchmark and test 10,000+ record speed immediately.
     */
    suspend fun generateStressDataset(
        count: Int,
        onProgress: (processed: Int, total: Int) -> Unit
    ): BulkImportResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val singleNames = listOf("أحمد", "علي", "زيد", "سالم", "خالد", "طارق", "سمير", "ناصر", "فهد", "وليد", "عمر", "حسن", "يحيى", "صالح", "منصور", "مراد")
        val zones = listOf(
            "المغذي الأول - شارع تعز",
            "المغذي الثاني - حدة",
            "المغذي الثالث - السبعين",
            "المغذي الرابع - المنطقة الصناعية",
            "المغذي الخامس - المطار"
        )
        val types = listOf("RESIDENTIAL", "RESIDENTIAL", "RESIDENTIAL", "COMMERCIAL", "INDUSTRIAL")

        val batch = ArrayList<SubscriberEntity>(500)
        val now = System.currentTimeMillis()
        val baseNum = 20000

        for (i in 1..count) {
            val singleName = singleNames[i % singleNames.size]
            val type = types[i % types.size]
            val tariff = when (type) {
                "COMMERCIAL" -> 320.0
                "INDUSTRIAL" -> 350.0
                else -> 280.0
            }
            val prev = (1000 + (i % 9000)).toDouble()
            val usage = (45 + (i % 320)).toDouble()
            val debt = if (i % 3 == 0) ((i % 25) * 3500.0) else 0.0
            val status = when {
                debt > 50000 -> "OVERDUE"
                i % 37 == 0 -> "DISCONNECTED"
                else -> "ACTIVE"
            }

            batch.add(
                SubscriberEntity(
                    meterNumber = "AQ-${baseNum + i}",
                    name = singleName,
                    phone = "",
                    zone = zones[i % zones.size],
                    subscriptionType = type,
                    ampereLimit = if (type == "RESIDENTIAL") 20 else 60,
                    tariffPerKwh = tariff,
                    fixedMonthlyFee = if (type == "RESIDENTIAL") 1500.0 else 3500.0,
                    previousReading = prev,
                    currentReading = prev + usage,
                    averageKwh = usage,
                    debtBalance = debt,
                    status = status,
                    lastReadingAt = now - ((i % 15) * 86_400_000L),
                    createdAt = now
                )
            )

            if (batch.size >= 500) {
                subscriberDao.upsertBatch(batch.toList())
                batch.clear()
                onProgress(i, count)
            }
        }
        if (batch.isNotEmpty()) {
            subscriberDao.upsertBatch(batch.toList())
        }
        onProgress(count, count)

        BulkImportResult(
            totalRows = count,
            importedCount = count,
            skippedCount = 0,
            durationMs = System.currentTimeMillis() - start
        )
    }

    private fun detectCharset(bytes: ByteArray): Charset {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return Charsets.UTF_8
        }
        val utf8Check = String(bytes.take(4096).toByteArray(), Charsets.UTF_8)
        return if (utf8Check.contains('\uFFFD')) {
            runCatching { Charset.forName("windows-1256") }.getOrDefault(Charsets.UTF_8)
        } else {
            Charsets.UTF_8
        }
    }

    private fun detectDelimiter(header: String): Char {
        val commas = header.count { it == ',' }
        val semis = header.count { it == ';' }
        val tabs = header.count { it == '\t' }
        return when {
            tabs >= commas && tabs >= semis && tabs > 0 -> '\t'
            semis > commas -> ';'
            else -> ','
        }
    }

    private fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == delimiter && !inQuotes -> {
                    result.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
        }
        result.add(sb.toString().trim())
        return result
    }

    private fun normalizeHeader(raw: String): String =
        raw.trim().lowercase()
            .replace("أ", "ا").replace("إ", "ا").replace("آ", "ا")
            .replace("ة", "ه").replace("_", " ")

    private data class ColumnMap(
        val meterIdx: Int,
        val nameIdx: Int,
        val phoneIdx: Int,
        val zoneIdx: Int,
        val typeIdx: Int,
        val prevIdx: Int,
        val currIdx: Int,
        val debtIdx: Int,
        val tariffIdx: Int
    )

    private fun mapColumns(headers: List<String>): ColumnMap {
        fun findIdx(vararg keywords: String, fallback: Int): Int {
            val found = headers.indexOfFirst { h -> keywords.any { kw -> h.contains(kw) } }
            return if (found >= 0) found else fallback
        }
        return ColumnMap(
            meterIdx = findIdx("meter", "عداد", "رقم العداد", "code", "id", fallback = 0),
            nameIdx = findIdx("name", "اسم", "المشترك", "customer", fallback = 1),
            phoneIdx = findIdx("phone", "mobile", "هاتف", "جوال", "تلفون", fallback = 2),
            zoneIdx = findIdx("zone", "area", "feeder", "منطقه", "مغذي", "مربع", fallback = 3),
            typeIdx = findIdx("type", "نوع", "تصنيف", fallback = 4),
            prevIdx = findIdx("prev", "سابقه", "القراءه السابقه", fallback = 5),
            currIdx = findIdx("curr", "حاليه", "القراءه الحاليه", "reading", fallback = 6),
            debtIdx = findIdx("debt", "balance", "مديونيه", "رصيد", "متاخرات", fallback = 7),
            tariffIdx = findIdx("tariff", "price", "تعرفه", "سعر", fallback = 8)
        )
    }

    private fun rowToSubscriber(
        cols: List<String>,
        map: ColumnMap,
        rowNum: Int,
        now: Long
    ): SubscriberEntity? {
        val name = cols.getOrNull(map.nameIdx)?.trim().orEmpty()
        val meterRaw = cols.getOrNull(map.meterIdx)?.trim().orEmpty()
        if (name.isBlank() && meterRaw.isBlank()) return null

        val meter = meterRaw.ifBlank { "IMP-${100000 + rowNum}" }
        val finalName = name.ifBlank { "مشترك $meter" }
        val phone = cols.getOrNull(map.phoneIdx)?.trim().orEmpty()
        val zone = cols.getOrNull(map.zoneIdx)?.trim().orEmpty().ifBlank { "المغذي العام" }
        val rawType = cols.getOrNull(map.typeIdx)?.trim()?.lowercase().orEmpty()
        val type = when {
            rawType.contains("تجار") || rawType.contains("comm") -> "COMMERCIAL"
            rawType.contains("صناع") || rawType.contains("ind") -> "INDUSTRIAL"
            rawType.contains("حكوم") || rawType.contains("gov") -> "GOVERNMENT"
            else -> "RESIDENTIAL"
        }
        val prev = cols.getOrNull(map.prevIdx)?.toDoubleOrNull() ?: 0.0
        val curr = cols.getOrNull(map.currIdx)?.toDoubleOrNull() ?: prev
        val debt = cols.getOrNull(map.debtIdx)?.toDoubleOrNull() ?: 0.0
        val tariff = cols.getOrNull(map.tariffIdx)?.toDoubleOrNull()
            ?: when (type) {
                "COMMERCIAL" -> 320.0
                "INDUSTRIAL" -> 350.0
                "GOVERNMENT" -> 260.0
                else -> 280.0
            }

        return SubscriberEntity(
            meterNumber = meter,
            name = finalName,
            phone = phone,
            zone = zone,
            subscriptionType = type,
            ampereLimit = if (type == "RESIDENTIAL") 20 else 60,
            tariffPerKwh = tariff,
            fixedMonthlyFee = if (type == "RESIDENTIAL") 1500.0 else 3500.0,
            previousReading = prev,
            currentReading = curr.coerceAtLeast(prev),
            averageKwh = (curr - prev).coerceAtLeast(80.0),
            debtBalance = debt.coerceAtLeast(0.0),
            status = if (debt > 30000.0) "OVERDUE" else "ACTIVE",
            lastReadingAt = now,
            createdAt = now
        )
    }
}
