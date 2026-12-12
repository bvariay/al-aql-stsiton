package com.alaqel.station.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ElectricMeter
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.alaqel.station.data.local.SubscriberEntity
import com.alaqel.station.ui.BulkImportUiState
import com.alaqel.station.ui.components.EmptyStationState
import com.alaqel.station.ui.components.formatAmount
import com.alaqel.station.ui.i18n.LocalAppStrings
import com.alaqel.station.ui.theme.AmberEnergy
import com.alaqel.station.ui.theme.CoralDanger
import com.alaqel.station.ui.theme.ElectricCyan
import com.alaqel.station.ui.theme.EmeraldSuccess
import com.alaqel.station.ui.theme.JetBrainsMonoFamily

@Composable
fun SubscribersScreen(
    subscribers: List<SubscriberEntity>,
    totalCount: Int,
    zones: List<String>,
    searchQuery: String,
    selectedZone: String,
    selectedStatus: String,
    bulkImportState: BulkImportUiState,
    showBulkSheetInitially: Boolean,
    onDismissBulkInitial: () -> Unit,
    onSearchChange: (String) -> Unit,
    onZoneChange: (String) -> Unit,
    onStatusChange: (String) -> Unit,
    onAddSubscriber: (meter: String, name: String, phone: String, zone: String, type: String, reading: Double, debt: Double) -> Unit,
    onImportCsvUri: (Uri) -> Unit,
    onRun10kBenchmark: () -> Unit,
    onExportTemplate: () -> Unit,
    onReadMeterFor: (SubscriberEntity) -> Unit,
    onCollectFor: (SubscriberEntity) -> Unit,
    onThermalPrint: (SubscriberEntity) -> Unit,
    onPdfInvoice: (SubscriberEntity) -> Unit,
    onSendWhatsApp: (SubscriberEntity) -> Unit,
    onSendSms: (SubscriberEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var showAddDialog by remember { mutableStateOf(false) }
    var showBulkDialog by remember(showBulkSheetInitially) { mutableStateOf(showBulkSheetInitially) }

    val csvPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportCsvUri(uri)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("add_subscriber_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Subscriber")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(10.dp))
            // Header + Bulk Import 10k+ Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (strings.isArabic) "إدارة المشتركين ($totalCount)" else "Subscribers ($totalCount)",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (strings.isArabic) "محرك فهرسة فائق لـ +10,000 مشترك" else "Indexed SQLite engine for 10,000+ accounts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showBulkDialog = true },
                    modifier = Modifier.testTag("open_bulk_import_button")
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.bulkImport, style = MaterialTheme.typography.labelMedium)
                }
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(strings.searchSubscribersHint, style = MaterialTheme.typography.bodySmall) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("subscribers_search_input")
            )

            Spacer(Modifier.height(8.dp))

            // Zone & Status filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedStatus == "ALL",
                    onClick = { onStatusChange("ALL") },
                    label = { Text(if (strings.isArabic) "الكل" else "All") }
                )
                FilterChip(
                    selected = selectedStatus == "OVERDUE",
                    onClick = { onStatusChange(if (selectedStatus == "OVERDUE") "ALL" else "OVERDUE") },
                    label = { Text(if (strings.isArabic) "متأخرون" else "Overdue") }
                )
                FilterChip(
                    selected = selectedStatus == "DISCONNECTED",
                    onClick = { onStatusChange(if (selectedStatus == "DISCONNECTED") "ALL" else "DISCONNECTED") },
                    label = { Text(if (strings.isArabic) "مفصول" else "Disconnected") }
                )
                zones.take(6).forEach { z ->
                    FilterChip(
                        selected = selectedZone == z,
                        onClick = { onZoneChange(if (selectedZone == z) "ALL" else z) },
                        label = { Text(z) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (subscribers.isEmpty()) {
                EmptyStationState(
                    message = if (strings.isArabic) "لا توجد نتائج مطابقة للبحث" else "No matching subscribers found"
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
                    items(subscribers, key = { it.id }) { sub ->
                        SubscriberCard(
                            subscriber = sub,
                            onReadMeter = { onReadMeterFor(sub) },
                            onCollect = { onCollectFor(sub) },
                            onThermal = { onThermalPrint(sub) },
                            onPdf = { onPdfInvoice(sub) },
                            onWhatsApp = { onSendWhatsApp(sub) },
                            onSms = { onSendSms(sub) }
                        )
                    }
                }
            }
        }
    }

    if (showBulkDialog) {
        AlertDialog(
            onDismissRequest = {
                showBulkDialog = false
                onDismissBulkInitial()
            },
            title = {
                Text(
                    text = if (strings.isArabic) "الرفع السريع لكشوفات +10,000 مشترك" else "Fast Bulk Import (10,000+ Subscribers)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (strings.isArabic)
                            "ارفع كشف المشتركين من النظام السابق بصيغة CSV (يدعم UTF-8 وترميز إكسل العربي Windows-1256). يتم الحفظ في معاملات مجمعة فائقة السرعة دون إنترنت."
                        else
                            "Import your legacy subscriber export as CSV (UTF-8 or Arabic Windows-1256). Commits in batched SQLite transactions completely offline.",
                        style = MaterialTheme.typography.bodySmall
                    )

                    if (bulkImportState.isImporting) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            text = if (strings.isArabic)
                                "جاري الاستيراد: ${bulkImportState.processed} سجل..."
                            else
                                "Importing: ${bulkImportState.processed} rows...",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp
                        )
                    }

                    bulkImportState.lastResult?.let { res ->
                        Surface(
                            color = EmeraldSuccess.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (strings.isArabic)
                                    "✓ تم استيراد ${res.importedCount} مشترك خلال ${res.durationMs} مللي ثانية"
                                else
                                    "✓ Imported ${res.importedCount} subscribers in ${res.durationMs} ms",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldSuccess,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Button(
                        onClick = { csvPickerLauncher.launch(arrayOf("text/*", "application/vnd.ms-excel", "*/*")) },
                        enabled = !bulkImportState.isImporting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_csv_file_button")
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (strings.isArabic) "اختيار ملف CSV / إكسل من الهاتف" else "Select CSV / Excel File")
                    }

                    OutlinedButton(
                        onClick = onExportTemplate,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("download_csv_template_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (strings.isArabic) "تنزيل ومشاركة قالب الاستيراد CSV" else "Share Import CSV Template")
                    }

                    OutlinedButton(
                        onClick = onRun10kBenchmark,
                        enabled = !bulkImportState.isImporting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("benchmark_10k_button")
                    ) {
                        Icon(Icons.Rounded.Speed, contentDescription = null, tint = AmberEnergy)
                        Spacer(Modifier.width(8.dp))
                        Text(if (strings.isArabic) "توليد واختبار 10,000 مشترك الآن" else "Benchmark 10,000 Subscribers Now")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showBulkDialog = false
                    onDismissBulkInitial()
                }) {
                    Text(if (strings.isArabic) "إغلاق" else "Close")
                }
            }
        )
    }

    if (showAddDialog) {
        AddSubscriberDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { m, n, p, z, t, r, d ->
                onAddSubscriber(m, n, p, z, t, r, d)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun SubscriberCard(
    subscriber: SubscriberEntity,
    onReadMeter: () -> Unit,
    onCollect: () -> Unit,
    onThermal: () -> Unit,
    onPdf: () -> Unit,
    onWhatsApp: () -> Unit,
    onSms: () -> Unit
) {
    val strings = LocalAppStrings.current
    val statusColor = when (subscriber.status) {
        "ACTIVE" -> EmeraldSuccess
        "OVERDUE" -> AmberEnergy
        else -> CoralDanger
    }
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = subscriber.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    val metaLine = buildString {
                        append(subscriber.meterNumber)
                        append(" • ")
                        append(subscriber.zone)
                        if (subscriber.phone.isNotBlank()) {
                            append(" • ")
                            append(subscriber.phone)
                        }
                    }
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = statusColor.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = when (subscriber.status) {
                            "ACTIVE" -> if (strings.isArabic) "نشط" else "Active"
                            "OVERDUE" -> if (strings.isArabic) "متأخر" else "Overdue"
                            else -> if (strings.isArabic) "مفصول" else "Off"
                        },
                        color = statusColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(strings.currentReading, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "${formatAmount(subscriber.currentReading)} ${strings.kwhUnit}",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = ElectricCyan
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(strings.debtBalance, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "${formatAmount(subscriber.debtBalance)} ${strings.yerCurrency}",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = if (subscriber.debtBalance > 0) AmberEnergy else EmeraldSuccess
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(onClick = onReadMeter, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Icon(Icons.Rounded.ElectricMeter, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.newReading, style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onCollect, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp), tint = EmeraldSuccess)
                    Spacer(Modifier.width(4.dp))
                    Text(strings.collectPayment, style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = onThermal) {
                    Icon(Icons.Rounded.Print, contentDescription = strings.thermalPrint, tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onPdf) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = strings.sharePdf, tint = CoralDanger)
                }
                IconButton(onClick = onWhatsApp) {
                    Icon(Icons.Rounded.Chat, contentDescription = strings.sendWhatsApp, tint = EmeraldSuccess)
                }
                IconButton(onClick = onSms) {
                    Icon(Icons.Rounded.Sms, contentDescription = strings.sendSms, tint = ElectricCyan)
                }
            }
        }
    }
}

@Composable
private fun AddSubscriberDialog(
    onDismiss: () -> Unit,
    onConfirm: (meter: String, name: String, phone: String, zone: String, type: String, reading: Double, debt: Double) -> Unit
) {
    val strings = LocalAppStrings.current
    var meter by remember { mutableStateOf("AQ-${(11000..19999).random()}") }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var zone by remember { mutableStateOf("المغذي الأول - شارع تعز") }
    var type by remember { mutableStateOf("RESIDENTIAL") }
    var reading by remember { mutableStateOf("0") }
    var debt by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (strings.isArabic) "إضافة مشترك جديد" else "Add New Subscriber") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = meter, onValueChange = { meter = it }, label = { Text(strings.meterNumber) }, singleLine = true)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (strings.isArabic) "اسم المشترك" else "Full Name") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(if (strings.isArabic) "رقم الهاتف" else "Phone") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                OutlinedTextField(value = zone, onValueChange = { zone = it }, label = { Text(if (strings.isArabic) "المغذي / المنطقة" else "Zone / Feeder") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("RESIDENTIAL" to "منزلي", "COMMERCIAL" to "تجاري", "INDUSTRIAL" to "صناعي").forEach { (k, ar) ->
                        FilterChip(selected = type == k, onClick = { type = k }, label = { Text(if (strings.isArabic) ar else k) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = reading,
                        onValueChange = { reading = it },
                        label = { Text(if (strings.isArabic) "قراءة البداية" else "Start kWh") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = debt,
                        onValueChange = { debt = it },
                        label = { Text(if (strings.isArabic) "مديونية سابقة" else "Opening Debt") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank() && meter.isNotBlank()) {
                        onConfirm(meter, name, phone, zone, type, reading.toDoubleOrNull() ?: 0.0, debt.toDoubleOrNull() ?: 0.0)
                    }
                },
                modifier = Modifier.testTag("save_new_subscriber_button")
            ) {
                Text(if (strings.isArabic) "حفظ" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (strings.isArabic) "إلغاء" else "Cancel") }
        }
    )
}
