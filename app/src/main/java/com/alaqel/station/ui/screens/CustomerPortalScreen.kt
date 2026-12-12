package com.alaqel.station.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alaqel.station.data.local.MeterReadingEntity
import com.alaqel.station.data.local.SubscriberEntity
import com.alaqel.station.data.local.TransactionEntity
import com.alaqel.station.ui.components.EmptyStationState
import com.alaqel.station.ui.components.formatAmount
import com.alaqel.station.ui.i18n.LocalAppStrings
import com.alaqel.station.ui.theme.AmberEnergy
import com.alaqel.station.ui.theme.DeepSlate
import com.alaqel.station.ui.theme.ElectricCyan
import com.alaqel.station.ui.theme.EmeraldSuccess
import com.alaqel.station.ui.theme.JetBrainsMonoFamily
import com.alaqel.station.ui.theme.MidnightNavy

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerPortalScreen(
    currentMeterQuery: String,
    subscriber: SubscriberEntity?,
    readings: List<MeterReadingEntity>,
    transactions: List<TransactionEntity>,
    latestSupportReply: String,
    onSwitchCustomerMeter: (String) -> Unit,
    onPayViaGateway: (meter: String, amount: Double, gateway: String, ref: String) -> Unit,
    onReportFault: (meter: String, zone: String, message: String) -> Unit,
    onShareInvoicePdf: (SubscriberEntity, MeterReadingEntity?) -> Unit,
    onAskSupport: (String) -> Unit,
    onBackToStaffMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    BackHandler { onBackToStaffMode() }

    var meterSearch by remember(currentMeterQuery) { mutableStateOf(currentMeterQuery) }
    var payAmount by remember { mutableStateOf("") }
    var selectedGateway by remember { mutableStateOf("KURAIMI_MFLOOS") }
    var payRef by remember { mutableStateOf("") }
    var faultDesc by remember { mutableStateOf("") }
    var supportMsg by remember { mutableStateOf("") }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(strings.customerPortal, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(strings.appTitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackToStaffMode, modifier = Modifier.testTag("back_to_staff_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.staffPortal)
                    }
                },
                actions = {
                    TextButton(onClick = onBackToStaffMode) {
                        Text(strings.staffPortal)
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            // Meter Login / Lookup Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = meterSearch,
                        onValueChange = { meterSearch = it },
                        label = { Text(if (strings.isArabic) "رقم العداد أو الهاتف (مثال AQ-10001)" else "Meter ID or Phone (e.g. AQ-10001)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("customer_portal_meter_input")
                    )
                    Button(
                        onClick = { onSwitchCustomerMeter(meterSearch) },
                        modifier = Modifier.testTag("customer_portal_lookup_button")
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    }
                }
            }

            if (subscriber == null) {
                item {
                    EmptyStationState(
                        message = if (strings.isArabic) "أدخل رقم العداد الصحيح لعرض حسابك وفواتيرك" else "Enter a valid Meter ID to view your account"
                    )
                }
            } else {
                // Digital Subscriber Account Card
                item {
                    Card(
                        shape = MaterialTheme.shapes.extraLarge,
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Brush.linearGradient(listOf(MidnightNavy, DeepSlate)))
                                .padding(18.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(subscriber.name, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("${subscriber.meterNumber} • ${subscriber.zone}", color = ElectricCyan, fontFamily = JetBrainsMonoFamily, fontSize = 12.sp)
                                    }
                                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = AmberEnergy, modifier = Modifier.size(28.dp))
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text(strings.debtBalance, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
                                        Text(
                                            text = "${formatAmount(subscriber.debtBalance)} ${strings.yerCurrency}",
                                            color = if (subscriber.debtBalance > 0) AmberEnergy else EmeraldSuccess,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 22.sp
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(strings.currentReading, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
                                        Text(
                                            text = "${formatAmount(subscriber.currentReading)} ${strings.kwhUnit}",
                                            color = Color.White,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = { onShareInvoicePdf(subscriber, readings.firstOrNull()) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.sharePdf, color = Color.White)
                                }
                            }
                        }
                    }
                }

                // Customer Self-Service Yemen E-Payment Card
                item {
                    Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = EmeraldSuccess)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (strings.isArabic) "السداد الإلكتروني المباشر" else "Pay Bill Online",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                YEMEN_GATEWAYS.filter { it.id != "CASH" }.forEach { gw ->
                                    FilterChip(
                                        selected = selectedGateway == gw.id,
                                        onClick = { selectedGateway = gw.id },
                                        label = { Text(if (strings.isArabic) gw.nameAr else gw.nameEn) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = payAmount,
                                    onValueChange = { payAmount = it },
                                    label = { Text(if (strings.isArabic) "المبلغ" else "Amount") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = payRef,
                                    onValueChange = { payRef = it },
                                    label = { Text(if (strings.isArabic) "رقم المرجع" else "Ref #") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Button(
                                onClick = {
                                    val amt = payAmount.toDoubleOrNull() ?: subscriber.debtBalance
                                    if (amt > 0) {
                                        onPayViaGateway(subscriber.meterNumber, amt, selectedGateway, payRef)
                                        payAmount = ""
                                        payRef = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("customer_pay_now_button")
                            ) {
                                Text(if (strings.isArabic) "سداد الآن وإصدار الإيصال" else "Pay Now & Get Receipt")
                            }
                        }
                    }
                }

                // Fault Report + 24/7 Support
                item {
                    Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Build, contentDescription = null, tint = AmberEnergy)
                                Spacer(Modifier.width(8.dp))
                                Text(if (strings.isArabic) "الإبلاغ عن عطل كهربائي" else "Report Electrical Fault", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            OutlinedTextField(
                                value = faultDesc,
                                onValueChange = { faultDesc = it },
                                label = { Text(if (strings.isArabic) "صف المشكلة (مثال: ضعف التيار أو انقطاع)" else "Describe issue") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedButton(
                                onClick = {
                                    if (faultDesc.isNotBlank()) {
                                        onReportFault(subscriber.meterNumber, subscriber.zone, faultDesc)
                                        faultDesc = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (strings.isArabic) "إرسال بلاغ لصيانة المحطة" else "Submit Maintenance Ticket")
                            }
                        }
                    }
                }

                item {
                    Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = ElectricCyan)
                                Spacer(Modifier.width(8.dp))
                                Text(strings.support247Title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            Surface(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f), shape = RoundedCornerShape(10.dp)) {
                                Text(strings.insightsNote, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
                            }
                            OutlinedTextField(
                                value = supportMsg,
                                onValueChange = { supportMsg = it },
                                label = { Text(if (strings.isArabic) "تواصل مع الدعم 24/7" else "Message 24/7 Support") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    if (supportMsg.isNotBlank()) {
                                        onAskSupport(supportMsg)
                                        supportMsg = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (strings.isArabic) "إرسال الاستفسار" else "Send Inquiry")
                            }
                            if (latestSupportReply.isNotBlank()) {
                                Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f), shape = RoundedCornerShape(10.dp)) {
                                    Text(latestSupportReply, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                                }
                            }
                        }
                    }
                }

                // Consumption History
                item {
                    Text(
                        text = if (strings.isArabic) "سجل القراءات والمدفوعات" else "Readings & Payment History",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                items(readings.take(6)) { r ->
                    Card(shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${formatAmount(r.previousValue)} → ${formatAmount(r.newValue)} (${formatAmount(r.consumedKwh)} ${strings.kwhUnit})", fontFamily = JetBrainsMonoFamily, fontSize = 12.sp)
                            Text("${formatAmount(r.totalAmount)} ${strings.yerCurrency}", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = ElectricCyan)
                        }
                    }
                }

                items(transactions.take(6)) { tx ->
                    Card(shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${tx.invoiceNumber} • ${tx.paymentGateway}", style = MaterialTheme.typography.bodySmall)
                            Text("${formatAmount(tx.amount)} ${strings.yerCurrency}", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = EmeraldSuccess)
                        }
                    }
                }
            }
        }
    }
}
