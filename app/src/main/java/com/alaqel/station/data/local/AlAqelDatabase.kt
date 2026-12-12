package com.alaqel.station.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        SubscriberEntity::class,
        MeterReadingEntity::class,
        TransactionEntity::class,
        MaintenanceTicketEntity::class,
        GeneratorUnitEntity::class,
        StaffAccountEntity::class,
        SupportTicketEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AlAqelDatabase : RoomDatabase() {
    abstract fun subscriberDao(): SubscriberDao
    abstract fun meterReadingDao(): MeterReadingDao
    abstract fun transactionDao(): TransactionDao
    abstract fun maintenanceDao(): MaintenanceDao
    abstract fun staffDao(): StaffDao
    abstract fun supportDao(): SupportDao

    /** Wipes demo/business records while keeping staff accounts and generator units. */
    suspend fun clearBusinessData() {
        subscriberDao().deleteAll()
        meterReadingDao().deleteAll()
        transactionDao().deleteAll()
        maintenanceDao().deleteAllTickets()
        supportDao().deleteAll()
    }

    companion object {
        const val DB_NAME = "alaqel_power_station.db"
        const val DB_VERSION = 2

        @Volatile
        private var INSTANCE: AlAqelDatabase? = null

        fun closeInstance() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }

        fun getInstance(context: Context): AlAqelDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AlAqelDatabase::class.java,
                    DB_NAME
                )
                    .addCallback(SeedDatabaseCallback())
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }

    private class SeedDatabaseCallback : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            INSTANCE?.let { database ->
                CoroutineScope(Dispatchers.IO).launch {
                    seedInitialData(database)
                }
            }
        }
    }
}

private suspend fun seedInitialData(db: AlAqelDatabase) {
    val now = System.currentTimeMillis()
    val dayMs = 86_400_000L

    // 1. Staff Roles & Granular Permissions (single names only, no fake phone numbers)
    db.staffDao().insert(
        StaffAccountEntity(
            fullName = "أحمد",
            roleTitle = "OWNER",
            pinCode = "1001",
            phone = "",
            canReadMeters = true,
            canCollectPayments = true,
            canManageSubscribers = true,
            canBulkImport = true,
            canViewFinancials = true,
            canExportReports = true,
            canManageMaintenance = true,
            canManageStaff = true,
            canEditTariffs = true
        )
    )
    db.staffDao().insert(
        StaffAccountEntity(
            fullName = "سالم",
            roleTitle = "ACCOUNTANT",
            pinCode = "2002",
            phone = "",
            canReadMeters = false,
            canCollectPayments = true,
            canManageSubscribers = true,
            canBulkImport = true,
            canViewFinancials = true,
            canExportReports = true,
            canManageMaintenance = false,
            canManageStaff = false,
            canEditTariffs = false
        )
    )
    db.staffDao().insert(
        StaffAccountEntity(
            fullName = "مراد",
            roleTitle = "COLLECTOR",
            pinCode = "3003",
            phone = "",
            canReadMeters = true,
            canCollectPayments = true,
            canManageSubscribers = false,
            canBulkImport = false,
            canViewFinancials = false,
            canExportReports = false,
            canManageMaintenance = false,
            canManageStaff = false,
            canEditTariffs = false
        )
    )
    db.staffDao().insert(
        StaffAccountEntity(
            fullName = "طارق",
            roleTitle = "TECHNICIAN",
            pinCode = "4004",
            phone = "",
            canReadMeters = true,
            canCollectPayments = false,
            canManageSubscribers = false,
            canBulkImport = false,
            canViewFinancials = false,
            canExportReports = false,
            canManageMaintenance = true,
            canManageStaff = false,
            canEditTariffs = false
        )
    )

    // 2. Hybrid Generation Units (Solar PV Arrays + Battery Storage + Diesel Generators)
    db.maintenanceDao().insertGenerator(
        GeneratorUnitEntity(
            name = "مصفوفة الألواح الشمسية - القطاع أ",
            sourceType = "SOLAR_PV",
            capacityKw = 650,
            currentLoadKw = 540,
            fuelLevelPercent = 94, // Panel efficiency %
            runningHours = 7420.0,
            nextServiceHours = 7600.0,
            status = "RUNNING",
            fuelConsumptionLph = 0.0,
            inverterOrPanelInfo = "1,180 لوح شمسي 550W • عاكس هجين 100%"
        )
    )
    db.maintenanceDao().insertGenerator(
        GeneratorUnitEntity(
            name = "مصفوفة الألواح الشمسية - القطاع ب",
            sourceType = "SOLAR_PV",
            capacityKw = 450,
            currentLoadKw = 370,
            fuelLevelPercent = 88,
            runningHours = 5180.0,
            nextServiceHours = 5300.0,
            status = "RUNNING",
            fuelConsumptionLph = 0.0,
            inverterOrPanelInfo = "820 لوح شمسي • بحاجة لغسيل دوري قريباً"
        )
    )
    db.maintenanceDao().insertGenerator(
        GeneratorUnitEntity(
            name = "بنك بطاريات الليثيوم والتخزين",
            sourceType = "BATTERY_BANK",
            capacityKw = 400,
            currentLoadKw = 220,
            fuelLevelPercent = 86, // State of Charge (SOC %)
            runningHours = 3200.0,
            nextServiceHours = 4500.0,
            status = "RUNNING",
            fuelConsumptionLph = 0.0,
            inverterOrPanelInfo = "شحن شمسي نشط • جهد النظام 51.2V"
        )
    )
    db.maintenanceDao().insertGenerator(
        GeneratorUnitEntity(
            name = "مولد كاتربيلر C32 - وحدة 1",
            sourceType = "DIESEL_GEN",
            capacityKw = 1000,
            currentLoadKw = 580,
            fuelLevelPercent = 74,
            runningHours = 4215.5,
            nextServiceHours = 4500.0,
            status = "RUNNING",
            fuelConsumptionLph = 142.0,
            inverterOrPanelInfo = "تزامن هجين مع المنظومة الشمسية"
        )
    )
    db.maintenanceDao().insertGenerator(
        GeneratorUnitEntity(
            name = "مولد بيركنز 4012 - وحدة 2",
            sourceType = "DIESEL_GEN",
            capacityKw = 850,
            currentLoadKw = 0,
            fuelLevelPercent = 68,
            runningHours = 3890.0,
            nextServiceHours = 4000.0,
            status = "STANDBY",
            fuelConsumptionLph = 128.0,
            inverterOrPanelInfo = "وضع الاستعداد الليلي التلقائي"
        )
    )

    // 3. Initial Subscribers (single-word names only, no fake phone numbers)
    val sampleSubscribers = listOf(
        SubscriberEntity(meterNumber = "AQ-10001", name = "أحمد", phone = "", zone = "المغذي الأول - شارع تعز", subscriptionType = "RESIDENTIAL", ampereLimit = 20, tariffPerKwh = 280.0, fixedMonthlyFee = 1500.0, previousReading = 2410.0, currentReading = 2585.0, averageKwh = 165.0, debtBalance = 18500.0, status = "ACTIVE", lastReadingAt = now - 2 * dayMs),
        SubscriberEntity(meterNumber = "AQ-10002", name = "علي", phone = "", zone = "المغذي الأول - شارع تعز", subscriptionType = "COMMERCIAL", ampereLimit = 60, tariffPerKwh = 320.0, fixedMonthlyFee = 3500.0, previousReading = 14820.0, currentReading = 15640.0, averageKwh = 780.0, debtBalance = 84500.0, status = "OVERDUE", lastReadingAt = now - 3 * dayMs),
        SubscriberEntity(meterNumber = "AQ-10003", name = "زيد", phone = "", zone = "المغذي الثاني - حدة", subscriptionType = "RESIDENTIAL", ampereLimit = 20, tariffPerKwh = 280.0, fixedMonthlyFee = 1500.0, previousReading = 4120.0, currentReading = 4260.0, averageKwh = 140.0, debtBalance = 0.0, status = "ACTIVE", lastReadingAt = now - 1 * dayMs),
        SubscriberEntity(meterNumber = "AQ-10004", name = "خالد", phone = "", zone = "المغذي الثاني - حدة", subscriptionType = "COMMERCIAL", ampereLimit = 40, tariffPerKwh = 320.0, fixedMonthlyFee = 3000.0, previousReading = 9100.0, currentReading = 9780.0, averageKwh = 610.0, debtBalance = 42000.0, status = "ACTIVE", lastReadingAt = now - 4 * dayMs),
        SubscriberEntity(meterNumber = "AQ-10005", name = "صلاح", phone = "", zone = "المغذي الثالث - السبعين", subscriptionType = "RESIDENTIAL", ampereLimit = 10, tariffPerKwh = 280.0, fixedMonthlyFee = 1500.0, previousReading = 1120.0, currentReading = 1122.0, averageKwh = 110.0, debtBalance = 63400.0, status = "OVERDUE", lastReadingAt = now - 5 * dayMs),
        SubscriberEntity(meterNumber = "AQ-10006", name = "ناصر", phone = "", zone = "المغذي الرابع - المنطقة الصناعية", subscriptionType = "INDUSTRIAL", ampereLimit = 100, tariffPerKwh = 350.0, fixedMonthlyFee = 8000.0, previousReading = 42300.0, currentReading = 45120.0, averageKwh = 2600.0, debtBalance = 215000.0, status = "OVERDUE", lastReadingAt = now - 2 * dayMs),
        SubscriberEntity(meterNumber = "AQ-10007", name = "يحيى", phone = "", zone = "المغذي الثاني - حدة", subscriptionType = "COMMERCIAL", ampereLimit = 40, tariffPerKwh = 320.0, fixedMonthlyFee = 3000.0, previousReading = 7400.0, currentReading = 7950.0, averageKwh = 520.0, debtBalance = 0.0, status = "ACTIVE", lastReadingAt = now - 1 * dayMs),
        SubscriberEntity(meterNumber = "AQ-10008", name = "أمين", phone = "", zone = "المغذي الثالث - السبعين", subscriptionType = "RESIDENTIAL", ampereLimit = 20, tariffPerKwh = 280.0, fixedMonthlyFee = 1500.0, previousReading = 3200.0, currentReading = 3350.0, averageKwh = 145.0, debtBalance = 12000.0, status = "ACTIVE", lastReadingAt = now - 3 * dayMs),
        SubscriberEntity(meterNumber = "AQ-10009", name = "فهد", phone = "", zone = "المغذي الأول - شارع تعز", subscriptionType = "GOVERNMENT", ampereLimit = 60, tariffPerKwh = 260.0, fixedMonthlyFee = 4000.0, previousReading = 11500.0, currentReading = 12190.0, averageKwh = 640.0, debtBalance = 56000.0, status = "ACTIVE", lastReadingAt = now - 4 * dayMs),
        SubscriberEntity(meterNumber = "AQ-10010", name = "عمر", phone = "", zone = "المغذي الثالث - السبعين", subscriptionType = "RESIDENTIAL", ampereLimit = 10, tariffPerKwh = 280.0, fixedMonthlyFee = 1500.0, previousReading = 890.0, currentReading = 945.0, averageKwh = 70.0, debtBalance = 94000.0, status = "DISCONNECTED", lastReadingAt = now - 18 * dayMs),
        SubscriberEntity(meterNumber = "AQ-10011", name = "سعيد", phone = "", zone = "المغذي الأول - شارع تعز", subscriptionType = "COMMERCIAL", ampereLimit = 60, tariffPerKwh = 320.0, fixedMonthlyFee = 3500.0, previousReading = 18900.0, currentReading = 19780.0, averageKwh = 850.0, debtBalance = 35000.0, status = "ACTIVE", lastReadingAt = now - 1 * dayMs),
        SubscriberEntity(meterNumber = "AQ-10012", name = "سمير", phone = "", zone = "المغذي الرابع - المنطقة الصناعية", subscriptionType = "RESIDENTIAL", ampereLimit = 20, tariffPerKwh = 280.0, fixedMonthlyFee = 1500.0, previousReading = 5400.0, currentReading = 5610.0, averageKwh = 190.0, debtBalance = 0.0, status = "ACTIVE", lastReadingAt = now - 2 * dayMs)
    )
    sampleSubscribers.forEach { sub ->
        val subId = db.subscriberDao().insert(sub)
        val kwh = (sub.currentReading - sub.previousReading).coerceAtLeast(0.0)
        val total = kwh * sub.tariffPerKwh + sub.fixedMonthlyFee
        val flag = when {
            kwh > sub.averageKwh * 1.8 && sub.averageKwh > 0 -> "HIGH_SPIKE"
            kwh <= 5.0 && sub.status == "ACTIVE" -> "ZERO_USAGE"
            else -> "NONE"
        }
        db.meterReadingDao().insert(
            MeterReadingEntity(
                subscriberId = subId,
                meterNumber = sub.meterNumber,
                subscriberName = sub.name,
                previousValue = sub.previousReading,
                newValue = sub.currentReading,
                consumedKwh = kwh,
                unitPrice = sub.tariffPerKwh,
                fixedFee = sub.fixedMonthlyFee,
                totalAmount = total,
                anomalyFlag = flag,
                recordedBy = "مراد",
                recordedAt = sub.lastReadingAt
            )
        )
    }

    // 4. Financial Transactions
    val txList = listOf(
        TransactionEntity(invoiceNumber = "PAY-2026-0101", subscriberId = 3, subscriberName = "زيد", meterNumber = "AQ-10003", type = "PAYMENT", amount = 40700.0, paymentGateway = "KURAIMI_MFLOOS", gatewayReference = "KRM-8841290", description = "سداد فاتورة عبر كريمي إم فلوس", recordedBy = "سالم", createdAt = now - 1 * dayMs),
        TransactionEntity(invoiceNumber = "PAY-2026-0102", subscriberId = 7, subscriberName = "يحيى", meterNumber = "AQ-10007", type = "PAYMENT", amount = 179000.0, paymentGateway = "JAWALI", gatewayReference = "JWL-452019", description = "سداد إلكتروني عبر محفظة جوالي", recordedBy = "سالم", createdAt = now - 1 * dayMs),
        TransactionEntity(invoiceNumber = "PAY-2026-0103", subscriberId = 11, subscriberName = "سعيد", meterNumber = "AQ-10011", type = "PAYMENT", amount = 250000.0, paymentGateway = "ONECASH", gatewayReference = "ONE-993012", description = "دفعة عبر ون كاش", recordedBy = "مراد", createdAt = now - 2 * dayMs),
        TransactionEntity(invoiceNumber = "PAY-2026-0104", subscriberId = 12, subscriberName = "سمير", meterNumber = "AQ-10012", type = "PAYMENT", amount = 60300.0, paymentGateway = "FLOOSAK", gatewayReference = "FLS-771204", description = "سداد كامل عبر فلوسك", recordedBy = "سالم", createdAt = now - 2 * dayMs),
        TransactionEntity(invoiceNumber = "PAY-2026-0105", subscriberId = 1, subscriberName = "أحمد", meterNumber = "AQ-10001", type = "PAYMENT", amount = 32000.0, paymentGateway = "CASH", gatewayReference = "RCP-5019", description = "تحصيل نقدي ميداني", recordedBy = "مراد", createdAt = now - 3 * dayMs),
        TransactionEntity(invoiceNumber = "PAY-2026-0106", subscriberId = 4, subscriberName = "خالد", meterNumber = "AQ-10004", type = "PAYMENT", amount = 180000.0, paymentGateway = "CASH_TAMKEEN", gatewayReference = "CSH-31920", description = "سداد عبر كاش تمكين", recordedBy = "سالم", createdAt = now - 4 * dayMs),
        TransactionEntity(invoiceNumber = "EXP-2026-0041", subscriberId = null, subscriberName = "توريد ديزل للمحطة (12,000 لتر)", meterNumber = "", type = "EXPENSE_FUEL", amount = 340000.0, paymentGateway = "INTERNAL", gatewayReference = "FUEL-991", description = "وقود احتياطي للمولدات مع منظومة الشمسية", recordedBy = "أحمد", createdAt = now - 2 * dayMs),
        TransactionEntity(invoiceNumber = "EXP-2026-0042", subscriberId = null, subscriberName = "غسيل ألواح شمسية وفلاتر مولد 2", meterNumber = "", type = "EXPENSE_MAINTENANCE", amount = 95000.0, paymentGateway = "INTERNAL", gatewayReference = "MNT-412", description = "صيانة هجينة للألواح والعاكسات والمولد", recordedBy = "طارق", createdAt = now - 3 * dayMs)
    )
    txList.forEach { db.transactionDao().insert(it) }

    // 5. Maintenance Tickets (Hybrid Solar + Diesel)
    db.maintenanceDao().insertTicket(
        MaintenanceTicketEntity(
            title = "غسيل مصفوفة الألواح الشمسية - القطاع ب",
            zoneOrAsset = "مصفوفة الألواح الشمسية - القطاع ب",
            subscriberMeter = "",
            priority = "HIGH",
            status = "IN_PROGRESS",
            assignedTech = "طارق",
            estimatedCost = 35000.0,
            notes = "إزالة الغبار لرفع كفاءة الإنتاج الشمسي من 88% إلى 96%"
        )
    )
    db.maintenanceDao().insertTicket(
        MaintenanceTicketEntity(
            title = "اشتباه توقف عداد مشترك (استهلاك 2 كيلو فقط)",
            zoneOrAsset = "المغذي الثالث - السبعين",
            subscriberMeter = "AQ-10005",
            priority = "URGENT",
            status = "OPEN",
            assignedTech = "طارق",
            estimatedCost = 15000.0,
            notes = "تنبيه ذكي: هبوط حاد في الاستهلاك مقارنة بالمتوسط (110 ك.و.س)"
        )
    )
    db.maintenanceDao().insertTicket(
        MaintenanceTicketEntity(
            title = "فحص تزامن العاكسات الشمسية مع مولد كاتربيلر",
            zoneOrAsset = "مولد كاتربيلر C32 - وحدة 1",
            subscriberMeter = "",
            priority = "NORMAL",
            status = "OPEN",
            assignedTech = "طارق",
            estimatedCost = 60000.0,
            notes = "معايرة التردد 50Hz وموازنة الحمل الهجين"
        )
    )

    // 6. Support Tickets
    db.supportDao().insert(
        SupportTicketEntity(
            senderName = "أحمد",
            meterNumber = "AQ-10001",
            category = "PAYMENT_GATEWAY",
            message = "كيف أسدد فاتورتي عبر تطبيق الكريمي إم فلوس؟",
            reply = "يمكنك السداد مباشرة من بوابة المشترك باختيار (بنك الكريمي - إم فلوس) وإدخال رقم العداد AQ-10001، وسيتم ترحيل السداد وإصدار السند فوراً.",
            status = "ANSWERED"
        )
    )
}
