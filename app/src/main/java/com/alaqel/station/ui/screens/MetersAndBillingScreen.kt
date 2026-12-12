package com.alaqel.station.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ElectricMeter
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alaqel.station.data.local.MeterReadingEntity
import com.alaqel.station.data.local.SubscriberEntity
import com.alaqel.station.data.local.TransactionEntity
import com.alaqel.station.ui.components.formatAmount
import com.alaqel.station.ui.i18n.LocalAppStrings
import com.alaqel.station.ui.theme.AmberEnergy
import com.alaqel.station.ui.theme.CoralDanger
import com.alaqel.station.ui.theme.ElectricCyan
import com.alaqel.station.ui.theme.EmeraldSuccess
import com.alaqel.station.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class YemenGateway(val id: String, val nameAr: String, val nameEn: String)

val YEMEN_GATEWAYS = listOf(
    YemenGateway("KURAIMI_MFLOOS", "بنك الكريمي (إم فلوس)", "Kuraimi Mfloos"),
    YemenGateway("JAWALI", "محفظة جوالي", "Jawali Wallet"),
    YemenGateway("ONECASH", "ون كاش", "OneCash"),
    YemenGateway("FLOOSAK", "محفظة فلوسك", "Floosak"),
    YemenGateway("CASH_TAMKEEN", "كاش تمكين", "Cash Tamkeen"),
    YemenGateway("CASH", "تحصيل نقدي", "Cash")
)

@Composable
fun MetersAndBillingScreen(
    subscribers: List<SubscriberEntity>,
    recentReadings: List<MeterReadingEntity>,
    recentTransactions: List<TransactionEntity>,
    totalCollections: Double,
    totalExpenses: Double,
    totalDebt: Double,
    preselectedMeter: String?,
    initialSubTab: Int,
    onSubmitReading: (meter: String, newValue: Double, notes: String, onDone: (SubscriberEntity, MeterReadingEntity) -> Unit) -> Unit,
    onCollectPayment: (meter: String, amount: Double, gateway: String, ref: String, notes: String) -> Unit,
    onAddExpense: (title: String, amount: Double, type: String, notes: String) -> Unit,
    onExportPdf: (Uri?) -> Unit,
    onExportExcel: (Uri?) -> Unit,
    onThermalPrint: (SubscriberEntity, MeterReadingEntity?) -> Unit,
    onSendWhatsApp: (SubscriberEntity, MeterReadingEntity?) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var subTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab) }
    var showExpenseDialog by remember { mutableStateOf(false) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> if (uri != null) onExportPdf(uri) }

    val saveExcelLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.ms-excel")
    ) { uri -> if (uri != null) onExportExcel(uri) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = subTab == 0,
                onClick = { subTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
                modifier = Modifier.testTag("tab_meter_readings")
            ) {
                Text(if (strings.isArabic) "قراءة العدادات" else "Meter Readings")
            }
            SegmentedButton(
                selected = subTab == 1,
                onClick = { subTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
                modifier = Modifier.testTag("tab_accounting_payments")
            ) {
                Text(if (strings.isArabic) "المحاسبة والدفع الإلكتروني" else "Accounting & Gateways")
            }
        }

        Spacer(Modifier.height(12.dp))

        if (subTab == 0) {
            MeterReadingTabContent(
                subscribers = subscribers,
                recentReadings = recentReadings,
                preselectedMeter = preselectedMeter,
                onSubmitReading = onSubmitReading,
                onThermalPrint = onThermalPrint,
                onSendWhatsApp = onSendWhatsApp
            )
        } else {
            AccountingAndGatewaysContent(
                subscribers = subscribers,
                recentTransactions = recentTransactions,
                totalCollections = totalCollections,
                totalExpenses = totalExpenses,
                totalDebt = totalDebt,
                preselectedMeter = preselectedMeter,
                onCollectPayment = onCollectPayment,
                onOpenExpenseDialog = { showExpenseDialog = true },
                onSharePdf = { onExportPdf(null) },
                onSavePdf = { savePdfLauncher.launch("AlAqel_Report_${System.currentTimeMillis()}.pdf") },
                onShareExcel = { onExportExcel(null) },
                onSaveExcel = { saveExcelLauncher.launch("AlAqel_Workbook_${System.currentTimeMillis()}.xls") }
            )
        }
    }

    if (showExpenseDialog) {
        AddExpenseDialog(
            onDismiss = { showExpenseDialog = false },
            onConfirm = { title, amt, type, notes ->
                onAddExpense(title, amt, type, notes)
                showExpenseDialog = false
            }
        )
    }
}

@Composable
private fun MeterReadingTabContent(
    subscribers: List<SubscriberEntity>,
    recentReadings: List<MeterReadingEntity>,
    preselectedMeter: String?,
    onSubmitReading: (meter: String, newValue: Double, notes: String, onDone: (SubscriberEntity, MeterReadingEntity) -> Unit) -> Unit,
    onThermalPrint: (SubscriberEntity, MeterReadingEntity?) -> Unit,
    onSendWhatsApp: (SubscriberEntity, MeterReadingEntity?) -> Unit
) {
    val strings = LocalAppStrings.current
    var meterInput by remember(preselectedMeter) { mutableStateOf(preselectedMeter ?: subscribers.firstOrNull()?.meterNumber.orEmpty()) }
    var readingInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }
    var lastRecordedPair by remember { mutableStateOf<Pair<SubscriberEntity, MeterReadingEntity>?>(null) }

    val matchedSubscriber = subscribers.firstOrNull { it.meterNumber.equals(meterInput.trim(), ignoreCase = true) }
    val newReadingVal = readingInput.toDoubleOrNull()
    val estimatedKwh = if (matchedSubscriber != null && newReadingVal != null) {
        newReadingVal - matchedSubscriber.currentReading
    } else null

    val anomalyPreview = when {
        matchedSubscriber != null && estimatedKwh != null && estimatedKwh < 0 ->
            if (strings.isArabic) "تحذير: القراءة أقل من القراءة السابقة!" else "Warning: Lower than previous reading!"
        matchedSubscriber != null && estimatedKwh != null && matchedSubscriber.averageKwh > 10 && estimatedKwh > matchedSubscriber.averageKwh * 1.8 ->
            if (strings.isArabic) "تنبيه ذكي: استهلاك مرتفع جداً مقارنة بالمتوسط!" else "Smart Alert: High consumption spike!"
        else -> null
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.ElectricMeter, contentDescription = null, tint = ElectricCyan)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (strings.isArabic) "إدخال قراءة العداد بدقة متناهية" else "Precision Meter Reading",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Quick Meter Selector chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        subscribers.take(8).forEach { sub ->
                            FilterChip(
                                selected = meterInput.equals(sub.meterNumber, ignoreCase = true),
                                onClick = { meterInput = sub.meterNumber },
                                label = { Text("${sub.meterNumber} • ${sub.name.substringBefore(" ")}") }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = meterInput,
                        onValueChange = { meterInput = it },
                        label = { Text(strings.meterNumber) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("meter_number_reading_input")
                    )

                    if (matchedSubscriber != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(matchedSubscriber.name, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${strings.previousReading}: ${formatAmount(matchedSubscriber.currentReading)} ${strings.kwhUnit} | ${if (strings.isArabic) "المتوسط" else "Avg"}: ${formatAmount(matchedSubscriber.averageKwh)}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 12.sp,
                                    color = ElectricCyan
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = readingInput,
                        onValueChange = { readingInput = it },
                        label = { Text(strings.currentReading) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_reading_value_input")
                    )

                    if (estimatedKwh != null && matchedSubscriber != null) {
                        val estCost = estimatedKwh.coerceAtLeast(0.0) * matchedSubscriber.tariffPerKwh + matchedSubscriber.fixedMonthlyFee
                        Text(
                            text = if (strings.isArabic)
                                "الاستهلاك المحسوب: ${formatAmount(estimatedKwh)} ك.و.س • الفاتورة: ${formatAmount(estCost)} ر.ي"
                            else
                                "Calculated Usage: ${formatAmount(estimatedKwh)} kWh • Invoice: ${formatAmount(estCost)} YER",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = EmeraldSuccess
                        )
                    }

                    if (anomalyPreview != null) {
                        Surface(color = AmberEnergy.copy(alpha = 0.16f), shape = RoundedCornerShape(10.dp)) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AmberEnergy)
                                Spacer(Modifier.width(8.dp))
                                Text(anomalyPreview, style = MaterialTheme.typography.bodySmall, color = AmberEnergy, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = notesInput,
                        onValueChange = { notesInput = it },
                        label = { Text(if (strings.isArabic) "ملاحظات الميدان (اختياري)" else "Field Notes (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            val v = readingInput.toDoubleOrNull() ?: return@Button
                            onSubmitReading(meterInput, v, notesInput) { sub, read ->
                                lastRecordedPair = sub to read
                                readingInput = ""
                                notesInput = ""
                            }
                        },
                        enabled = matchedSubscriber != null && newReadingVal != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("submit_meter_reading_button")
                    ) {
                        Text(strings.saveReading)
                    }

                    lastRecordedPair?.let { (sub, read) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onThermalPrint(sub, read) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.thermalPrint)
                            }
                            OutlinedButton(
                                onClick = { onSendWhatsApp(sub, read) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp), tint = EmeraldSuccess)
                                Spacer(Modifier.width(4.dp))
                                Text(strings.sendWhatsApp)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = if (strings.isArabic) "سجل القراءات الأخيرة" else "Recent Meter Readings",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(recentReadings.take(20), key = { it.id }) { item ->
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${item.subscriberName} (${item.meterNumber})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "${formatAmount(item.previousValue)} → ${formatAmount(item.newValue)} (${formatAmount(item.consumedKwh)} ${strings.kwhUnit})",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            color = ElectricCyan
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${formatAmount(item.totalAmount)} ${strings.yerCurrency}",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldSuccess
                        )
                        if (item.anomalyFlag != "NONE") {
                            Text(
                                text = item.anomalyFlag,
                                style = MaterialTheme.typography.labelSmall,
                                color = CoralDanger,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountingAndGatewaysContent(
    subscribers: List<SubscriberEntity>,
    recentTransactions: List<TransactionEntity>,
    totalCollections: Double,
    totalExpenses: Double,
    totalDebt: Double,
    preselectedMeter: String?,
    onCollectPayment: (meter: String, amount: Double, gateway: String, ref: String, notes: String) -> Unit,
    onOpenExpenseDialog: () -> Unit,
    onSharePdf: () -> Unit,
    onSavePdf: () -> Unit,
    onShareExcel: () -> Unit,
    onSaveExcel: () -> Unit
) {
    val strings = LocalAppStrings.current
    var meter by remember(preselectedMeter) { mutableStateOf(preselectedMeter ?: subscribers.firstOrNull { it.debtBalance > 0 }?.meterNumber.orEmpty()) }
    var amount by remember { mutableStateOf("") }
    var selectedGateway by remember { mutableStateOf("KURAIMI_MFLOOS") }
    var reference by remember { mutableStateOf("") }
    val df = remember { SimpleDateFormat("MM-dd HH:mm", Locale.US) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // Export PDF / Excel Bar
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (strings.isArabic) "التقارير المالية والمحاسبية" else "Financial Reports & Exports",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (strings.isArabic)
                            "التحصيل: ${formatAmount(totalCollections)} | المصروفات: ${formatAmount(totalExpenses)} | المديونيات: ${formatAmount(totalDebt)} ر.ي"
                        else
                            "Collections: ${formatAmount(totalCollections)} | Expenses: ${formatAmount(totalExpenses)} | Debts: ${formatAmount(totalDebt)} YER",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = ElectricCyan
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onSharePdf, modifier = Modifier.weight(1f).testTag("share_pdf_report_button")) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.exportPdf, style = MaterialTheme.typography.labelSmall)
                        }
                        Button(onClick = onShareExcel, modifier = Modifier.weight(1f).testTag("share_excel_report_button")) {
                            Icon(Icons.Rounded.TableView, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.exportExcel, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onSavePdf, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (strings.isArabic) "حفظ PDF بالجهاز" else "Save PDF", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(onClick = onSaveExcel, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (strings.isArabic) "حفظ إكسل بالجهاز" else "Save Excel", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    OutlinedButton(onClick = onOpenExpenseDialog, modifier = Modifier.fillMaxWidth().testTag("add_expense_button")) {
                        Icon(Icons.Rounded.LocalGasStation, contentDescription = null, modifier = Modifier.size(16.dp), tint = AmberEnergy)
                        Spacer(Modifier.width(6.dp))
                        Text(if (strings.isArabic) "تسجيل مصروف (وقود / صيانة / رواتب)" else "Record Expense (Fuel / Maintenance / Payroll)")
                    }
                }
            }
        }

        // Yemen Electronic Payment Gateways Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = EmeraldSuccess)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.yemenGatewaysTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        YEMEN_GATEWAYS.forEach { gw ->
                            FilterChip(
                                selected = selectedGateway == gw.id,
                                onClick = { selectedGateway = gw.id },
                                label = { Text(if (strings.isArabic) gw.nameAr else gw.nameEn) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = meter,
                        onValueChange = { meter = it },
                        label = { Text(strings.meterNumber) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("payment_meter_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = amount,
                            onValueChange = { amount = it },
                            label = { Text(if (strings.isArabic) "المبلغ (${strings.yerCurrency})" else "Amount (${strings.yerCurrency})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("payment_amount_input")
                        )
                        OutlinedTextField(
                            value = reference,
                            onValueChange = { reference = it },
                            label = { Text(if (strings.isArabic) "رقم الحوالة / المرجع" else "Gateway Ref") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Button(
                        onClick = {
                            val amt = amount.toDoubleOrNull() ?: return@Button
                            onCollectPayment(meter, amt, selectedGateway, reference, "")
                            amount = ""
                            reference = ""
                        },
                        modifier = Modifier.fillMaxWidth().testTag("submit_payment_button")
                    ) {
                        Icon(Icons.Rounded.AddCard, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (strings.isArabic) "اعتماد السداد وإصدار السند الحراري" else "Confirm Payment & Thermal Receipt")
                    }
                }
            }
        }

        item {
            Text(
                text = if (strings.isArabic) "دفتر الحركات المالية الأخيرة" else "Recent Financial Ledger",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(recentTransactions.take(25), key = { it.id }) { tx ->
            val isExpense = tx.type.startsWith("EXPENSE")
            val isPayment = tx.type == "PAYMENT"
            val color = when {
                isExpense -> CoralDanger
                isPayment -> EmeraldSuccess
                else -> ElectricCyan
            }
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tx.subscriberName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${tx.invoiceNumber} • ${tx.paymentGateway} • ${df.format(Date(tx.createdAt))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${if (isExpense) "-" else "+"}${formatAmount(tx.amount)} ${strings.yerCurrency}",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = color
                    )
                }
            }
        }
    }
}

@Composable
private fun AddExpenseDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, amount: Double, type: String, notes: String) -> Unit
) {
    val strings = LocalAppStrings.current
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("EXPENSE_FUEL") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (strings.isArabic) "قيد مصروف تشغيلي" else "Record Station Expense") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = type == "EXPENSE_FUEL", onClick = { type = "EXPENSE_FUEL" }, label = { Text(if (strings.isArabic) "وقود" else "Fuel") })
                    FilterChip(selected = type == "EXPENSE_MAINTENANCE", onClick = { type = "EXPENSE_MAINTENANCE" }, label = { Text(if (strings.isArabic) "صيانة" else "Maint") })
                    FilterChip(selected = type == "EXPENSE_SALARY", onClick = { type = "EXPENSE_SALARY" }, label = { Text(if (strings.isArabic) "رواتب" else "Payroll") })
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(if (strings.isArabic) "البيان" else "Title") }, singleLine = true)
                OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text(if (strings.isArabic) "المبلغ" else "Amount") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(if (strings.isArabic) "ملاحظات" else "Notes") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amount.toDoubleOrNull() ?: return@Button
                if (title.isNotBlank()) onConfirm(title, amt, type, notes)
            }) {
                Text(if (strings.isArabic) "حفظ المصروف" else "Save Expense")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (strings.isArabic) "إلغاء" else "Cancel") }
        }
    )
}
