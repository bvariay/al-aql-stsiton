package com.alaqel.station.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class StationSummaryStats(
    val totalSubscribers: Int,
    val activeSubscribers: Int,
    val overdueSubscribers: Int,
    val totalDebt: Double
)

@Dao
interface SubscriberDao {
    @Query(
        """
        SELECT COUNT(*) AS totalSubscribers,
               SUM(CASE WHEN status = 'ACTIVE' THEN 1 ELSE 0 END) AS activeSubscribers,
               SUM(CASE WHEN status = 'OVERDUE' OR debtBalance > 0 THEN 1 ELSE 0 END) AS overdueSubscribers,
               COALESCE(SUM(debtBalance), 0.0) AS totalDebt
        FROM subscribers
        """
    )
    fun observeStats(): Flow<StationSummaryStats>

    @Query(
        """
        SELECT * FROM subscribers
        WHERE (:query = '' OR name LIKE '%' || :query || '%' OR meterNumber LIKE '%' || :query || '%' OR phone LIKE '%' || :query || '%' OR zone LIKE '%' || :query || '%')
          AND (:zone = 'ALL' OR zone = :zone)
          AND (:status = 'ALL' OR status = :status)
        ORDER BY id DESC
        LIMIT :limit
        """
    )
    fun observeFiltered(
        query: String,
        zone: String,
        status: String,
        limit: Int = 250
    ): Flow<List<SubscriberEntity>>

    @Query("SELECT DISTINCT zone FROM subscribers ORDER BY zone ASC")
    fun observeZones(): Flow<List<String>>

    @Query("SELECT * FROM subscribers ORDER BY debtBalance DESC LIMIT 200")
    suspend fun getTopDebtors(): List<SubscriberEntity>

    @Query("SELECT * FROM subscribers ORDER BY id ASC")
    suspend fun getAllForExport(): List<SubscriberEntity>

    @Query("SELECT * FROM subscribers WHERE meterNumber = :meterNumber LIMIT 1")
    suspend fun findByMeterNumber(meterNumber: String): SubscriberEntity?

    @Query("SELECT * FROM subscribers WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): SubscriberEntity?

    @Query("SELECT * FROM subscribers WHERE meterNumber = :meterNumber OR phone = :meterNumber LIMIT 1")
    fun observeByMeterOrPhone(meterNumber: String): Flow<SubscriberEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(subscriber: SubscriberEntity): Long

    @Update
    suspend fun update(subscriber: SubscriberEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(subscribers: List<SubscriberEntity>)

    @Transaction
    suspend fun upsertBatch(subscribers: List<SubscriberEntity>) {
        insertAll(subscribers)
    }

    @Query("UPDATE subscribers SET tariffPerKwh = :tariff WHERE subscriptionType = :type")
    suspend fun updateTariffForType(type: String, tariff: Double)

    @Query("SELECT COUNT(*) FROM subscribers")
    suspend fun countAll(): Int
    @Query("DELETE FROM subscribers")
    suspend fun deleteAll()

}

@Dao
interface MeterReadingDao {
    @Query("SELECT * FROM meter_readings ORDER BY recordedAt DESC LIMIT 150")
    fun observeRecent(): Flow<List<MeterReadingEntity>>

    @Query("SELECT * FROM meter_readings WHERE anomalyFlag != 'NONE' ORDER BY recordedAt DESC LIMIT 50")
    fun observeAnomalies(): Flow<List<MeterReadingEntity>>

    @Query("SELECT * FROM meter_readings WHERE meterNumber = :meterNumber ORDER BY recordedAt DESC LIMIT 30")
    fun observeForMeter(meterNumber: String): Flow<List<MeterReadingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reading: MeterReadingEntity): Long
    @Query("DELETE FROM meter_readings")
    suspend fun deleteAll()

}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY createdAt DESC LIMIT 200")
    fun observeRecent(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE meterNumber = :meterNumber ORDER BY createdAt DESC LIMIT 50")
    fun observeForMeter(meterNumber: String): Flow<List<TransactionEntity>>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM transactions WHERE type = 'PAYMENT'")
    fun observeTotalCollections(): Flow<Double>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM transactions WHERE type = 'INVOICE'")
    fun observeTotalBilled(): Flow<Double>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM transactions WHERE type LIKE 'EXPENSE_%'")
    fun observeTotalExpenses(): Flow<Double>

    @Query("SELECT * FROM transactions ORDER BY createdAt DESC")
    suspend fun getAllForExport(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: TransactionEntity): Long
    @Query("DELETE FROM transactions")
    suspend fun deleteAll()

}

@Dao
interface MaintenanceDao {
    @Query("SELECT * FROM maintenance_tickets ORDER BY createdAt DESC")
    fun observeTickets(): Flow<List<MaintenanceTicketEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTicket(ticket: MaintenanceTicketEntity): Long

    @Query("UPDATE maintenance_tickets SET status = :status WHERE id = :id")
    suspend fun updateTicketStatus(id: Long, status: String)

    @Query("SELECT * FROM generators ORDER BY id ASC")
    fun observeGenerators(): Flow<List<GeneratorUnitEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGenerator(unit: GeneratorUnitEntity): Long

    @Update
    suspend fun updateGenerator(unit: GeneratorUnitEntity)
    @Query("DELETE FROM maintenance_tickets")
    suspend fun deleteAllTickets()

}

@Dao
interface StaffDao {
    @Query("SELECT * FROM staff_accounts ORDER BY id ASC")
    fun observeAll(): Flow<List<StaffAccountEntity>>

    @Query("SELECT * FROM staff_accounts WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<StaffAccountEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(staff: StaffAccountEntity): Long

    @Update
    suspend fun update(staff: StaffAccountEntity)

    @Query("SELECT COUNT(*) FROM staff_accounts")
    suspend fun countAll(): Int
}

@Dao
interface SupportDao {
    @Query("SELECT * FROM support_tickets ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SupportTicketEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(ticket: SupportTicketEntity): Long
    @Query("DELETE FROM support_tickets")
    suspend fun deleteAll()

}
