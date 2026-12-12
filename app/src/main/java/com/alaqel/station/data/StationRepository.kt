package com.alaqel.station.data

import com.alaqel.station.data.local.AlAqelDatabase
import com.alaqel.station.data.local.GeneratorUnitEntity
import com.alaqel.station.data.local.MaintenanceTicketEntity
import com.alaqel.station.data.local.MeterReadingEntity
import com.alaqel.station.data.local.StaffAccountEntity
import com.alaqel.station.data.local.StationSummaryStats
import com.alaqel.station.data.local.SubscriberEntity
import com.alaqel.station.data.local.SupportTicketEntity
import com.alaqel.station.data.local.TransactionEntity
import kotlinx.coroutines.flow.Flow
import kotlin.math.abs

class StationRepository(private val db: AlAqelDatabase) {
    private val subscriberDao = db.subscriberDao()
    private val readingDao = db.meterReadingDao()
    private val transactionDao = db.transactionDao()
    private val maintenanceDao = db.maintenanceDao()
    private val staffDao = db.staffDao()
    private val supportDao = db.supportDao()

    val summaryStats: Flow<StationSummaryStats> = subscriberDao.observeStats()
    val zones: Flow<List<String>> = subscriberDao.observeZones()
    val recentReadings: Flow<List<MeterReadingEntity>> = readingDao.observeRecent()
    val anomalyReadings: Flow<List<MeterReadingEntity>> = readingDao.observeAnomalies()
    val recentTransactions: Flow<List<TransactionEntity>> = transactionDao.observeRecent()
    val totalCollections: Flow<Double> = transactionDao.observeTotalCollections()
    val totalBilled: Flow<Double> = transactionDao.observeTotalBilled()
    val totalExpenses: Flow<Double> = transactionDao.observeTotalExpenses()
    val maintenanceTickets: Flow<List<MaintenanceTicketEntity>> = maintenanceDao.observeTickets()
    val generators: Flow<List<GeneratorUnitEntity>> = maintenanceDao.observeGenerators()
    val staffAccounts: Flow<List<StaffAccountEntity>> = staffDao.observeAll()
    val supportTickets: Flow<List<SupportTicketEntity>> = supportDao.observeAll()

    fun observeSubscribers(query: String, zone: String, status: String): Flow<List<SubscriberEntity>> =
        subscriberDao.observeFiltered(query.trim(), zone, status)

    fun observeCustomerByMeter(meterOrPhone: String): Flow<SubscriberEntity?> =
        subscriberDao.observeByMeterOrPhone(meterOrPhone.trim())

    fun observeCustomerReadings(meterNumber: String): Flow<List<MeterReadingEntity>> =
        readingDao.observeForMeter(meterNumber)

    fun observeCustomerTransactions(meterNumber: String): Flow<List<TransactionEntity>> =
        transactionDao.observeForMeter(meterNumber)

    suspend fun getAllSubscribersForExport(): List<SubscriberEntity> = subscriberDao.getAllForExport()
    suspend fun getAllTransactionsForExport(): List<TransactionEntity> = transactionDao.getAllForExport()

    suspend fun addSubscriber(subscriber: SubscriberEntity): Result<Long> = runCatching {
        subscriberDao.insert(subscriber)
    }

    suspend fun submitMeterReading(
        meterNumber: String,
        newReading: Double,
        recordedBy: String,
        notes: String = ""
    ): Result<MeterReadingEntity> = runCatching {
        val sub = subscriberDao.findByMeterNumber(meterNumber.trim())
            ?: error("لم يتم العثور على مشترك برقم العداد: $meterNumber")
        val prev = sub.currentReading
        require(newReading >= prev) {
            "القراءة الجديدة ($newReading) أقل من القراءة السابقة ($prev)"
        }
        val consumed = newReading - prev
        val totalBill = consumed * sub.tariffPerKwh + sub.fixedMonthlyFee

        val anomaly = when {
            sub.averageKwh > 10.0 && consumed > sub.averageKwh * 1.8 -> "HIGH_SPIKE"
            consumed <= 2.0 && sub.status == "ACTIVE" -> "ZERO_USAGE"
            else -> "NONE"
        }

        val now = System.currentTimeMillis()
        val reading = MeterReadingEntity(
            subscriberId = sub.id,
            meterNumber = sub.meterNumber,
            subscriberName = sub.name,
            previousValue = prev,
            newValue = newReading,
            consumedKwh = consumed,
            unitPrice = sub.tariffPerKwh,
            fixedFee = sub.fixedMonthlyFee,
            totalAmount = totalBill,
            anomalyFlag = anomaly,
            recordedBy = recordedBy,
            notes = notes,
            recordedAt = now
        )
        readingDao.insert(reading)

        val updatedAvg = if (sub.averageKwh <= 0.0) consumed else (sub.averageKwh * 0.7 + consumed * 0.3)
        val newDebt = sub.debtBalance + totalBill
        subscriberDao.update(
            sub.copy(
                previousReading = prev,
                currentReading = newReading,
                averageKwh = updatedAvg,
                debtBalance = newDebt,
                status = if (newDebt > 50000.0) "OVERDUE" else "ACTIVE",
                lastReadingAt = now
            )
        )

        transactionDao.insert(
            TransactionEntity(
                invoiceNumber = "INV-${now % 1000000}",
                subscriberId = sub.id,
                subscriberName = sub.name,
                meterNumber = sub.meterNumber,
                type = "INVOICE",
                amount = totalBill,
                paymentGateway = "INTERNAL",
                gatewayReference = "READ-${now % 100000}",
                description = "فاتورة استهلاك ${consumed.toInt()} ك.و.س",
                recordedBy = recordedBy,
                createdAt = now
            )
        )
        reading
    }

    suspend fun collectPayment(
        meterNumber: String,
        amount: Double,
        gateway: String,
        gatewayRef: String,
        recordedBy: String,
        notes: String = ""
    ): Result<Pair<SubscriberEntity, TransactionEntity>> = runCatching {
        require(amount > 0) { "المبلغ يجب أن يكون أكبر من صفر" }
        val sub = subscriberDao.findByMeterNumber(meterNumber.trim())
            ?: error("رقم العداد غير موجود")
        val now = System.currentTimeMillis()
        val remaining = (sub.debtBalance - amount).coerceAtLeast(0.0)
        val updatedSub = sub.copy(
            debtBalance = remaining,
            status = if (remaining == 0.0) "ACTIVE" else sub.status
        )
        subscriberDao.update(updatedSub)

        val tx = TransactionEntity(
            invoiceNumber = "PAY-${now % 1000000}",
            subscriberId = sub.id,
            subscriberName = sub.name,
            meterNumber = sub.meterNumber,
            type = "PAYMENT",
            amount = amount,
            paymentGateway = gateway,
            gatewayReference = gatewayRef.ifBlank { "REF-${abs(now % 999999)}" },
            description = notes.ifBlank { "سداد اشتراك كهرباء" },
            recordedBy = recordedBy,
            createdAt = now
        )
        val id = transactionDao.insert(tx)
        updatedSub to tx.copy(id = id)
    }

    suspend fun addExpense(
        title: String,
        amount: Double,
        expenseType: String,
        recordedBy: String,
        notes: String
    ): Result<Unit> = runCatching {
        require(amount > 0 && title.isNotBlank())
        val now = System.currentTimeMillis()
        transactionDao.insert(
            TransactionEntity(
                invoiceNumber = "EXP-${now % 1000000}",
                subscriberId = null,
                subscriberName = title,
                type = expenseType,
                amount = amount,
                paymentGateway = "INTERNAL",
                gatewayReference = "EXP-${now % 10000}",
                description = notes,
                recordedBy = recordedBy,
                createdAt = now
            )
        )
    }

    suspend fun addMaintenanceTicket(ticket: MaintenanceTicketEntity): Result<Unit> = runCatching {
        maintenanceDao.insertTicket(ticket)
    }

    suspend fun advanceTicketStatus(ticket: MaintenanceTicketEntity): Result<Unit> = runCatching {
        val next = when (ticket.status) {
            "OPEN" -> "IN_PROGRESS"
            "IN_PROGRESS" -> "RESOLVED"
            else -> "OPEN"
        }
        maintenanceDao.updateTicketStatus(ticket.id, next)
    }

    suspend fun toggleGeneratorStatus(unit: GeneratorUnitEntity): Result<Unit> = runCatching {
        val nextStatus = when (unit.status) {
            "RUNNING" -> "STANDBY"
            "STANDBY" -> "RUNNING"
            else -> "STANDBY"
        }
        val nextLoad = if (nextStatus == "RUNNING") (unit.capacityKw * 0.72).toInt() else 0
        maintenanceDao.updateGenerator(unit.copy(status = nextStatus, currentLoadKw = nextLoad))
    }

    suspend fun updateStaffPermissions(staff: StaffAccountEntity): Result<Unit> = runCatching {
        staffDao.update(staff)
    }

    suspend fun addStaffAccount(staff: StaffAccountEntity): Result<Unit> = runCatching {
        staffDao.insert(staff)
    }

    suspend fun updateTariffByType(type: String, newTariff: Double): Result<Unit> = runCatching {
        require(newTariff > 0)
        subscriberDao.updateTariffForType(type, newTariff)
    }

    suspend fun saveSupportInteraction(
        senderName: String,
        meterNumber: String,
        category: String,
        message: String,
        reply: String
    ): Result<Unit> = runCatching {
        supportDao.insert(
            SupportTicketEntity(
                senderName = senderName,
                meterNumber = meterNumber,
                category = category,
                message = message,
                reply = reply,
                status = "ANSWERED"
            )
        )
    }
}
