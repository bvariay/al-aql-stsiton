package com.alaqel.station.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.alaqel.station.data.StationRepository
import com.alaqel.station.data.backup.BackupManager
import com.alaqel.station.security.PinHasher
import com.alaqel.station.data.insights.InsightsRepository
import com.alaqel.station.data.insights.LocalInsightsRepository
import com.alaqel.station.data.insights.SmartAlertInsight
import com.alaqel.station.data.importexport.BulkImportResult
import com.alaqel.station.data.importexport.CsvBulkImporter
import com.alaqel.station.data.importexport.ReportExporter
import com.alaqel.station.data.local.AlAqelDatabase
import com.alaqel.station.data.local.GeneratorUnitEntity
import com.alaqel.station.data.local.MaintenanceTicketEntity
import com.alaqel.station.data.local.MeterReadingEntity
import com.alaqel.station.data.local.StaffAccountEntity
import com.alaqel.station.data.local.StationSummaryStats
import com.alaqel.station.data.local.SubscriberEntity
import com.alaqel.station.data.local.SupportTicketEntity
import com.alaqel.station.data.local.TransactionEntity
import com.alaqel.station.data.notifications.NotificationDispatcher
import com.alaqel.station.data.preferences.AppLanguage
import com.alaqel.station.data.preferences.AppPreferences
import com.alaqel.station.data.preferences.PortalMode
import com.alaqel.station.data.preferences.ThemeMode
import com.alaqel.station.data.preferences.UserPreferencesRepository
import com.alaqel.station.data.printer.BluetoothThermalPrinter
import com.alaqel.station.data.printer.PairedPrinter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BulkImportUiState(
    val isImporting: Boolean = false,
    val processed: Int = 0,
    val imported: Int = 0,
    val lastResult: BulkImportResult? = null
)

data class ThermalPreviewState(
    val subscriber: SubscriberEntity,
    val reading: MeterReadingEntity? = null,
    val paidAmount: Double? = null,
    val gatewayLabel: String? = null,
    val receiptNo: String? = null,
    val bitmap: Bitmap
)

@OptIn(ExperimentalCoroutinesApi::class)
class StationViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AlAqelDatabase.getInstance(application)
    private val repository = StationRepository(db)
    private val prefsRepo = UserPreferencesRepository(application)
    private val importer = CsvBulkImporter(application, db.subscriberDao())
    val exporter = ReportExporter(application)
    val printer = BluetoothThermalPrinter(application)
    private val notifier = NotificationDispatcher(application)
    private val backupManager = BackupManager(application)
    private var pinFailures = 0
    private var pinLockedUntil = 0L
    val insightsRepository: InsightsRepository = LocalInsightsRepository()

    val preferences: StateFlow<AppPreferences> = prefsRepo.preferences.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences()
    )

    val summaryStats: StateFlow<StationSummaryStats> = repository.summaryStats.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), StationSummaryStats(0, 0, 0, 0.0)
    )

    val zones: StateFlow<List<String>> = repository.zones.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedZone = MutableStateFlow("ALL")
    val selectedZone: StateFlow<String> = _selectedZone.asStateFlow()

    private val _selectedStatus = MutableStateFlow("ALL")
    val selectedStatus: StateFlow<String> = _selectedStatus.asStateFlow()

    val subscribers: StateFlow<List<SubscriberEntity>> = combine(
        _searchQuery, _selectedZone, _selectedStatus
    ) { q, z, s -> Triple(q, z, s) }
        .flatMapLatest { (q, z, s) -> repository.observeSubscribers(q, z, s) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentReadings: StateFlow<List<MeterReadingEntity>> = repository.recentReadings.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val anomalyReadings: StateFlow<List<MeterReadingEntity>> = repository.anomalyReadings.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val recentTransactions: StateFlow<List<TransactionEntity>> = repository.recentTransactions.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val totalCollections: StateFlow<Double> = repository.totalCollections.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0
    )

    val totalExpenses: StateFlow<Double> = repository.totalExpenses.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0
    )

    val maintenanceTickets: StateFlow<List<MaintenanceTicketEntity>> = repository.maintenanceTickets.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val generators: StateFlow<List<GeneratorUnitEntity>> = repository.generators.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val staffAccounts: StateFlow<List<StaffAccountEntity>> = repository.staffAccounts.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val activeStaff: StateFlow<StaffAccountEntity?> = combine(
        staffAccounts, preferences
    ) { list, prefs ->
        list.firstOrNull { it.id == prefs.activeStaffId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val supportTickets: StateFlow<List<SupportTicketEntity>> = repository.supportTickets.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val customerSubscriber: StateFlow<SubscriberEntity?> = preferences
        .flatMapLatest { prefs -> repository.observeCustomerByMeter(prefs.customerMeterNumber) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val customerReadings: StateFlow<List<MeterReadingEntity>> = preferences
        .flatMapLatest { prefs -> repository.observeCustomerReadings(prefs.customerMeterNumber) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customerTransactions: StateFlow<List<TransactionEntity>> = preferences
        .flatMapLatest { prefs -> repository.observeCustomerTransactions(prefs.customerMeterNumber) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val smartInsights: StateFlow<List<SmartAlertInsight>> = combine(
        subscribers, anomalyReadings, generators
    ) { subs, anomalies, gens ->
        insightsRepository.analyzeConsumptionAndGrid(subs, anomalies, gens)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _bulkImportState = MutableStateFlow(BulkImportUiState())
    val bulkImportState: StateFlow<BulkImportUiState> = _bulkImportState.asStateFlow()

    private val _thermalPreview = MutableStateFlow<ThermalPreviewState?>(null)
    val thermalPreview: StateFlow<ThermalPreviewState?> = _thermalPreview.asStateFlow()

    private val _pairedPrinters = MutableStateFlow<List<PairedPrinter>>(emptyList())
    val pairedPrinters: StateFlow<List<PairedPrinter>> = _pairedPrinters.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages = _messages.asSharedFlow()

    private val _shareUriEvent = MutableSharedFlow<Pair<Uri, String>>(extraBufferCapacity = 8)
    val shareUriEvent = _shareUriEvent.asSharedFlow()

    private val _supportReply = MutableStateFlow("")
    val supportReply: StateFlow<String> = _supportReply.asStateFlow()

    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setSelectedZone(z: String) { _selectedZone.value = z }
    fun setSelectedStatus(s: String) { _selectedStatus.value = s }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { prefsRepo.setLanguage(lang) }
    }

    fun switchStaffWithPin(staffId: Long, pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            if (now < pinLockedUntil) {
                _messages.tryEmit("محاولات كثيرة، انتظر ${((pinLockedUntil - now) / 1000) + 1} ثانية")
                onResult(false)
                return@launch
            }
            val staff = staffAccounts.value.firstOrNull { it.id == staffId }
            val ok = staff != null && withContext(Dispatchers.Default) { PinHasher.verify(pin, staff.pinCode) }
            if (ok && staff != null) {
                pinFailures = 0
                if (PinHasher.needsUpgrade(staff.pinCode)) {
                    val hashed = withContext(Dispatchers.Default) { PinHasher.hash(pin) }
                    repository.updateStaffPermissions(staff.copy(pinCode = hashed))
                }
                prefsRepo.setActiveStaffId(staffId)
                _messages.tryEmit("تم تبديل الصلاحيات إلى ${staff.fullName}")
            } else {
                pinFailures++
                if (pinFailures >= 5) {
                    pinLockedUntil = System.currentTimeMillis() + 60_000L
                    pinFailures = 0
                }
                _messages.tryEmit("رمز PIN غير صحيح")
            }
            onResult(ok)
        }
    }

    fun changeStaffPin(staffId: Long, newPin: String) {
        viewModelScope.launch {
            val current = activeStaff.value
            if (current == null || (!current.canManageStaff && current.id != staffId)) {
                _messages.tryEmit("لا تملك صلاحية تغيير هذا الرمز")
                return@launch
            }
            if (newPin.length < 4 || !newPin.all { it.isDigit() }) {
                _messages.tryEmit("PIN يجب أن يكون 4 أرقام على الأقل")
                return@launch
            }
            val staff = staffAccounts.value.firstOrNull { it.id == staffId } ?: return@launch
            val hashed = withContext(Dispatchers.Default) { PinHasher.hash(newPin) }
            repository.updateStaffPermissions(staff.copy(pinCode = hashed))
            _messages.tryEmit("تم تغيير رمز ${staff.fullName}")
        }
    }

    fun backupTo(uri: Uri) {
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { backupManager.export(uri) }
            _messages.tryEmit(if (r.isSuccess) "تم حفظ النسخة الاحتياطية" else "فشل النسخ الاحتياطي: ${r.exceptionOrNull()?.message}")
        }
    }

    fun restoreFrom(uri: Uri) {
        viewModelScope.launch {
            val current = activeStaff.value
            if (current != null && !current.canManageStaff) {
                _messages.tryEmit("استعادة النسخة الاحتياطية للمالك فقط")
                return@launch
            }
            val r = withContext(Dispatchers.IO) { backupManager.restore(uri) }
            if (r.isSuccess) backupManager.restartApp()
            else _messages.tryEmit("فشلت الاستعادة: ${r.exceptionOrNull()?.message}")
        }
    }

    fun clearDemoData() {
        viewModelScope.launch {
            val current = activeStaff.value
            if (current != null && !current.canManageStaff) {
                _messages.tryEmit("هذا الإجراء للمالك فقط")
                return@launch
            }
            withContext(Dispatchers.IO) { db.clearBusinessData() }
            _messages.tryEmit("تم مسح البيانات التجريبية وبدء سجل جديد")
        }
    }

    fun setPortalMode(mode: PortalMode, meterOrPhone: String? = null) {
        viewModelScope.launch { prefsRepo.setPortalMode(mode, meterOrPhone) }
    }

    fun addSubscriber(
        meterNumber: String,
        name: String,
        phone: String,
        zone: String,
        type: String,
        initialReading: Double,
        initialDebt: Double
    ) {
        viewModelScope.launch {
            val staff = activeStaff.value
            if (staff != null && !staff.canManageSubscribers) {
                _messages.tryEmit("لا تملك صلاحية إضافة مشتركين")
                return@launch
            }
            val tariff = when (type) {
                "COMMERCIAL" -> 320.0
                "INDUSTRIAL" -> 350.0
                "GOVERNMENT" -> 260.0
                else -> 280.0
            }
            val fixed = if (type == "RESIDENTIAL") 1500.0 else 3500.0
            val res = repository.addSubscriber(
                SubscriberEntity(
                    meterNumber = meterNumber.trim().uppercase(),
                    name = name.trim(),
                    phone = phone.trim(),
                    zone = zone.trim().ifBlank { "المغذي الأول - شارع تعز" },
                    subscriptionType = type,
                    tariffPerKwh = tariff,
                    fixedMonthlyFee = fixed,
                    previousReading = initialReading,
                    currentReading = initialReading,
                    debtBalance = initialDebt,
                    status = if (initialDebt > 50000) "OVERDUE" else "ACTIVE"
                )
            )
            _messages.tryEmit(if (res.isSuccess) "تم إضافة المشترك بنجاح" else (res.exceptionOrNull()?.message ?: "تعذر الإضافة"))
        }
    }

    fun submitMeterReading(meterNumber: String, newValue: Double, notes: String, onSuccess: (SubscriberEntity, MeterReadingEntity) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            val staff = activeStaff.value
            if (staff != null && !staff.canReadMeters) {
                _messages.tryEmit("لا تملك صلاحية إدخال قراءات العدادات")
                return@launch
            }
            val res = repository.submitMeterReading(
                meterNumber = meterNumber,
                newReading = newValue,
                recordedBy = staff?.fullName ?: "النظام",
                notes = notes
            )
            res.onSuccess { reading ->
                val updatedSub = db.subscriberDao().findByMeterNumber(meterNumber)
                if (updatedSub != null) onSuccess(updatedSub, reading)
                val msg = when (reading.anomalyFlag) {
                    "HIGH_SPIKE" -> "تم تسجيل القراءة مع تنبيه ذكي: استهلاك مرتفع جداً!"
                    "ZERO_USAGE" -> "تم تسجيل القراءة مع تنبيه: استهلاك شبه صفري!"
                    else -> "تم تسجيل القراءة وإصدار الفاتورة بنجاح"
                }
                _messages.tryEmit(msg)
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "خطأ في القراءة")
            }
        }
    }

    fun collectPayment(
        meterNumber: String,
        amount: Double,
        gateway: String,
        reference: String,
        notes: String = "",
        fromCustomerPortal: Boolean = false
    ) {
        viewModelScope.launch {
            val staff = activeStaff.value
            if (!fromCustomerPortal && staff != null && !staff.canCollectPayments) {
                _messages.tryEmit("لا تملك صلاحية تحصيل المدفوعات")
                return@launch
            }
            val res = repository.collectPayment(
                meterNumber = meterNumber,
                amount = amount,
                gateway = gateway,
                gatewayRef = reference,
                recordedBy = if (fromCustomerPortal) "بوابة المشترك الإلكتروني" else (staff?.fullName ?: "النظام"),
                notes = notes
            )
            res.onSuccess { (sub, tx) ->
                _messages.tryEmit("تم ترحيل السداد بنجاح (${tx.invoiceNumber})")
                openThermalReceiptForPayment(sub, amount, gateway, tx.invoiceNumber)
            }.onFailure {
                _messages.tryEmit(it.message ?: "فشل تسجيل الدفعة")
            }
        }
    }

    fun addExpense(title: String, amount: Double, type: String, notes: String) {
        viewModelScope.launch {
            val staff = activeStaff.value
            if (staff != null && !staff.canViewFinancials) {
                _messages.tryEmit("لا تملك صلاحية تسجيل المصروفات")
                return@launch
            }
            repository.addExpense(title, amount, type, staff?.fullName ?: "النظام", notes)
                .onSuccess { _messages.tryEmit("تم قيد المصروف في الدفتر المحاسبي") }
                .onFailure { _messages.tryEmit(it.message ?: "خطأ في تسجيل المصروف") }
        }
    }

    fun importCsvUri(uri: Uri) {
        viewModelScope.launch {
            val staff = activeStaff.value
            if (staff != null && !staff.canBulkImport) {
                _messages.tryEmit("لا تملك صلاحية الاستيراد الجماعي")
                return@launch
            }
            _bulkImportState.value = BulkImportUiState(isImporting = true)
            val result = importer.importFromUri(uri) { proc, imp ->
                _bulkImportState.value = BulkImportUiState(isImporting = true, processed = proc, imported = imp)
            }
            result.onSuccess { res ->
                _bulkImportState.value = BulkImportUiState(
                    isImporting = false,
                    processed = res.totalRows,
                    imported = res.importedCount,
                    lastResult = res
                )
                _messages.tryEmit("تم استيراد ${res.importedCount} مشترك خلال ${res.durationMs} مللي ثانية")
            }.onFailure { err ->
                _bulkImportState.value = BulkImportUiState(isImporting = false)
                _messages.tryEmit(err.message ?: "فشل استيراد الملف")
            }
        }
    }

    fun run10kSubscribersBenchmark() {
        viewModelScope.launch {
            val staff = activeStaff.value
            if (staff != null && !staff.canBulkImport) {
                _messages.tryEmit("لا تملك صلاحية الاستيراد الجماعي")
                return@launch
            }
            _bulkImportState.value = BulkImportUiState(isImporting = true)
            val res = importer.generateStressDataset(10_000) { proc, _ ->
                _bulkImportState.value = BulkImportUiState(isImporting = true, processed = proc, imported = proc)
            }
            _bulkImportState.value = BulkImportUiState(
                isImporting = false,
                processed = res.totalRows,
                imported = res.importedCount,
                lastResult = res
            )
            _messages.tryEmit("تم إدراج ${res.importedCount} مشترك بنجاح خلال ${res.durationMs} ms!")
        }
    }

    fun exportFinancialPdf(targetUri: Uri? = null) {
        viewModelScope.launch {
            val staff = activeStaff.value
            if (staff != null && !staff.canExportReports) {
                _messages.tryEmit("لا تملك صلاحية تصدير التقارير")
                return@launch
            }
            val subs = repository.getAllSubscribersForExport()
            val txs = repository.getAllTransactionsForExport()
            val res = exporter.exportFinancialPdf(
                subscribers = subs,
                transactions = txs,
                totalCollections = totalCollections.value,
                totalExpenses = totalExpenses.value,
                totalDebt = summaryStats.value.totalDebt,
                targetUri = targetUri
            )
            res.onSuccess { uri ->
                if (targetUri == null) _shareUriEvent.tryEmit(uri to "application/pdf")
                _messages.tryEmit("تم تجهيز التقرير المالي PDF بنجاح")
            }.onFailure { _messages.tryEmit(it.message ?: "فشل تصدير PDF") }
        }
    }

    fun exportExcelWorkbook(targetUri: Uri? = null) {
        viewModelScope.launch {
            val staff = activeStaff.value
            if (staff != null && !staff.canExportReports) {
                _messages.tryEmit("لا تملك صلاحية تصدير التقارير")
                return@launch
            }
            val subs = repository.getAllSubscribersForExport()
            val txs = repository.getAllTransactionsForExport()
            val res = exporter.exportExcelWorkbook(subs, txs, targetUri)
            res.onSuccess { uri ->
                if (targetUri == null) _shareUriEvent.tryEmit(uri to "application/vnd.ms-excel")
                _messages.tryEmit("تم تصدير ملف إكسل الشامل بنجاح")
            }.onFailure { _messages.tryEmit(it.message ?: "فشل تصدير إكسل") }
        }
    }

    fun exportImportTemplate() {
        viewModelScope.launch {
            exporter.exportImportCsvTemplate()
                .onSuccess { uri -> _shareUriEvent.tryEmit(uri to "text/csv") }
                .onFailure { _messages.tryEmit(it.message ?: "فشل إنشاء القالب") }
        }
    }

    fun shareSubscriberInvoicePdf(subscriber: SubscriberEntity, reading: MeterReadingEntity? = null) {
        viewModelScope.launch {
            exporter.exportInvoicePdf(subscriber, reading)
                .onSuccess { uri -> _shareUriEvent.tryEmit(uri to "application/pdf") }
                .onFailure { _messages.tryEmit(it.message ?: "فشل إنشاء الفاتورة") }
        }
    }

    fun openThermalReceiptForSubscriber(subscriber: SubscriberEntity, reading: MeterReadingEntity? = null) {
        val bmp = printer.buildReceiptBitmap(subscriber = subscriber, reading = reading)
        _thermalPreview.value = ThermalPreviewState(subscriber = subscriber, reading = reading, bitmap = bmp)
        refreshPairedPrinters()
    }

    fun openThermalReceiptForPayment(subscriber: SubscriberEntity, amount: Double, gateway: String, receiptNo: String) {
        val gwName = when (gateway) {
            "KURAIMI_MFLOOS" -> "بنك الكريمي - إم فلوس"
            "JAWALI" -> "محفظة جوالي"
            "ONECASH" -> "ون كاش"
            "FLOOSAK" -> "فلوسك"
            "CASH_TAMKEEN" -> "كاش تمكين"
            else -> "نقدي"
        }
        val bmp = printer.buildReceiptBitmap(
            subscriber = subscriber,
            paidAmount = amount,
            gatewayLabel = gwName,
            receiptNo = receiptNo
        )
        _thermalPreview.value = ThermalPreviewState(
            subscriber = subscriber,
            paidAmount = amount,
            gatewayLabel = gwName,
            receiptNo = receiptNo,
            bitmap = bmp
        )
        refreshPairedPrinters()
    }

    fun closeThermalPreview() {
        _thermalPreview.value = null
    }

    fun refreshPairedPrinters() {
        _pairedPrinters.value = printer.getPairedPrinters()
    }

    fun printToBluetooth(address: String, name: String) {
        val preview = _thermalPreview.value ?: return
        viewModelScope.launch {
            prefsRepo.savePrinter(name, address)
            printer.printBitmapOverBluetooth(address, preview.bitmap)
                .onSuccess { _messages.tryEmit("تمت الطباعة الحرارية بنجاح على $name") }
                .onFailure { _messages.tryEmit(it.message ?: "تعذر الاتصال بالطابعة الحرارية") }
        }
    }

    fun sendWhatsAppNotice(subscriber: SubscriberEntity, reading: MeterReadingEntity? = null) {
        if (subscriber.phone.isBlank()) {
            _messages.tryEmit("يرجى إضافة رقم هاتف المشترك أولاً لإرسال إشعار واتساب")
            return
        }
        val msg = notifier.buildInvoiceMessage(
            subscriber = subscriber,
            consumedKwh = reading?.consumedKwh,
            invoiceAmount = reading?.totalAmount
        )
        notifier.openWhatsApp(subscriber.phone, msg)
            .onFailure { _messages.tryEmit("تطبيق واتساب غير مثبت أو تعذر الفتح") }
    }

    fun sendSmsNotice(subscriber: SubscriberEntity, reading: MeterReadingEntity? = null) {
        if (subscriber.phone.isBlank()) {
            _messages.tryEmit("يرجى إضافة رقم هاتف المشترك أولاً لإرسال رسالة SMS")
            return
        }
        val msg = notifier.buildInvoiceMessage(
            subscriber = subscriber,
            consumedKwh = reading?.consumedKwh,
            invoiceAmount = reading?.totalAmount
        )
        notifier.openSms(subscriber.phone, msg)
            .onFailure { _messages.tryEmit("تعذر فتح تطبيق الرسائل القصيرة") }
    }

    fun toggleGenerator(unit: GeneratorUnitEntity) {
        viewModelScope.launch {
            val staff = activeStaff.value
            if (staff != null && !staff.canManageMaintenance) {
                _messages.tryEmit("لا تملك صلاحية التحكم بالمولدات")
                return@launch
            }
            repository.toggleGeneratorStatus(unit)
        }
    }

    fun addMaintenanceTicket(title: String, zone: String, meter: String, priority: String, tech: String, cost: Double, notes: String) {
        viewModelScope.launch {
            repository.addMaintenanceTicket(
                MaintenanceTicketEntity(
                    title = title,
                    zoneOrAsset = zone,
                    subscriberMeter = meter,
                    priority = priority,
                    assignedTech = tech.ifBlank { "طارق" },
                    estimatedCost = cost,
                    notes = notes
                )
            ).onSuccess { _messages.tryEmit("تم تسجيل بلاغ الصيانة بنجاح") }
        }
    }

    fun advanceMaintenanceTicket(ticket: MaintenanceTicketEntity) {
        viewModelScope.launch {
            val staff = activeStaff.value
            if (staff != null && !staff.canManageMaintenance) {
                _messages.tryEmit("لا تملك صلاحية تحديث حالة الصيانة")
                return@launch
            }
            repository.advanceTicketStatus(ticket)
        }
    }

    fun updateStaffPermissions(staff: StaffAccountEntity) {
        viewModelScope.launch {
            val current = activeStaff.value
            if (current != null && !current.canManageStaff) {
                _messages.tryEmit("لا تملك صلاحية تعديل صلاحيات الموظفين")
                return@launch
            }
            repository.updateStaffPermissions(staff)
                .onSuccess { _messages.tryEmit("تم حفظ صلاحيات ${staff.fullName}") }
        }
    }

    fun addStaffAccount(fullName: String, roleTitle: String, phone: String, pin: String) {
        viewModelScope.launch {
            val current = activeStaff.value
            if (current != null && !current.canManageStaff) {
                _messages.tryEmit("لا تملك صلاحية إضافة موظفين")
                return@launch
            }
            repository.addStaffAccount(
                StaffAccountEntity(
                    fullName = fullName,
                    roleTitle = roleTitle,
                    phone = phone,
                    pinCode = withContext(Dispatchers.Default) { PinHasher.hash(pin) },
                    canReadMeters = true,
                    canCollectPayments = roleTitle in listOf("OWNER", "ACCOUNTANT", "COLLECTOR"),
                    canManageSubscribers = roleTitle in listOf("OWNER", "ACCOUNTANT"),
                    canBulkImport = roleTitle in listOf("OWNER", "ACCOUNTANT"),
                    canViewFinancials = roleTitle in listOf("OWNER", "ACCOUNTANT"),
                    canExportReports = roleTitle in listOf("OWNER", "ACCOUNTANT"),
                    canManageMaintenance = roleTitle in listOf("OWNER", "TECHNICIAN"),
                    canManageStaff = roleTitle == "OWNER",
                    canEditTariffs = roleTitle == "OWNER"
                )
            ).onSuccess { _messages.tryEmit("تم إضافة حساب الموظف بنجاح") }
        }
    }

    fun updateTariff(type: String, newTariff: Double) {
        viewModelScope.launch {
            val current = activeStaff.value
            if (current != null && !current.canEditTariffs) {
                _messages.tryEmit("لا تملك صلاحية تعديل التعرفة")
                return@launch
            }
            repository.updateTariffByType(type, newTariff)
                .onSuccess { _messages.tryEmit("تم تحديث تعرفة فئة $type إلى $newTariff ر.ي") }
        }
    }

    fun askSupport(senderName: String, meterNumber: String, category: String, message: String) {
        if (message.isBlank()) return
        viewModelScope.launch {
            val reply = insightsRepository.askSupportAssistant(message, preferences.value.language.code)
            _supportReply.value = reply
            repository.saveSupportInteraction(
                senderName = senderName.ifBlank { activeStaff.value?.fullName ?: "مشترك" },
                meterNumber = meterNumber,
                category = category,
                message = message,
                reply = reply
            )
        }
    }
}
