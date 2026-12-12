package com.alaqel.station.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "subscribers",
    indices = [
        Index(value = ["meterNumber"], unique = true),
        Index(value = ["name"]),
        Index(value = ["phone"]),
        Index(value = ["zone"]),
        Index(value = ["status"])
    ]
)
data class SubscriberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val meterNumber: String,
    val name: String,
    val phone: String,
    val zone: String,
    val subscriptionType: String, // RESIDENTIAL, COMMERCIAL, INDUSTRIAL, GOVERNMENT
    val ampereLimit: Int = 20,
    val tariffPerKwh: Double = 280.0,
    val fixedMonthlyFee: Double = 1500.0,
    val previousReading: Double = 0.0,
    val currentReading: Double = 0.0,
    val averageKwh: Double = 120.0,
    val debtBalance: Double = 0.0,
    val status: String = "ACTIVE", // ACTIVE, OVERDUE, DISCONNECTED
    val lastReadingAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "meter_readings",
    indices = [Index(value = ["subscriberId"]), Index(value = ["recordedAt"])]
)
data class MeterReadingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subscriberId: Long,
    val meterNumber: String,
    val subscriberName: String,
    val previousValue: Double,
    val newValue: Double,
    val consumedKwh: Double,
    val unitPrice: Double,
    val fixedFee: Double,
    val totalAmount: Double,
    val anomalyFlag: String = "NONE", // NONE, HIGH_SPIKE, ZERO_USAGE, METER_ROLLBACK
    val recordedBy: String,
    val notes: String = "",
    val recordedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transactions",
    indices = [Index(value = ["subscriberId"]), Index(value = ["createdAt"]), Index(value = ["type"])]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceNumber: String,
    val subscriberId: Long? = null,
    val subscriberName: String,
    val meterNumber: String = "",
    val type: String, // PAYMENT, INVOICE, EXPENSE_FUEL, EXPENSE_MAINTENANCE, EXPENSE_SALARY
    val amount: Double,
    val paymentGateway: String = "CASH", // CASH, KURAIMI_MFLOOS, JAWALI, ONECASH, FLOOSAK, CASH_TAMKEEN, INTERNAL
    val gatewayReference: String = "",
    val description: String = "",
    val recordedBy: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "maintenance_tickets")
data class MaintenanceTicketEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val zoneOrAsset: String,
    val subscriberMeter: String = "",
    val priority: String = "NORMAL", // URGENT, HIGH, NORMAL
    val status: String = "OPEN", // OPEN, IN_PROGRESS, RESOLVED
    val assignedTech: String,
    val estimatedCost: Double = 0.0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "generators")
data class GeneratorUnitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sourceType: String = "DIESEL_GEN", // SOLAR_PV, BATTERY_BANK, DIESEL_GEN
    val capacityKw: Int,
    val currentLoadKw: Int,
    val fuelLevelPercent: Int, // Fuel % for diesel, Battery SOC % or Solar Efficiency %
    val runningHours: Double,
    val nextServiceHours: Double,
    val status: String = "RUNNING", // RUNNING, STANDBY, MAINTENANCE
    val fuelConsumptionLph: Double,
    val inverterOrPanelInfo: String = ""
)

@Entity(tableName = "staff_accounts")
data class StaffAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val roleTitle: String, // OWNER, ACCOUNTANT, COLLECTOR, TECHNICIAN
    val pinCode: String,
    val phone: String,
    val isActive: Boolean = true,
    val canReadMeters: Boolean = true,
    val canCollectPayments: Boolean = false,
    val canManageSubscribers: Boolean = false,
    val canBulkImport: Boolean = false,
    val canViewFinancials: Boolean = false,
    val canExportReports: Boolean = false,
    val canManageMaintenance: Boolean = false,
    val canManageStaff: Boolean = false,
    val canEditTariffs: Boolean = false
)

@Entity(tableName = "support_tickets")
data class SupportTicketEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val senderName: String,
    val meterNumber: String,
    val category: String, // BILLING, TECHNICAL, PAYMENT_GATEWAY, OUTAGE
    val message: String,
    val reply: String,
    val status: String = "ANSWERED", // OPEN, ANSWERED
    val createdAt: Long = System.currentTimeMillis()
)
