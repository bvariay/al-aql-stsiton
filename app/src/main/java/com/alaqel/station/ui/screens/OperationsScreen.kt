package com.alaqel.station.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alaqel.station.data.local.GeneratorUnitEntity
import com.alaqel.station.data.local.MaintenanceTicketEntity
import com.alaqel.station.data.local.StaffAccountEntity
import com.alaqel.station.data.local.SupportTicketEntity
import com.alaqel.station.data.preferences.AppLanguage
import com.alaqel.station.data.preferences.AppPreferences
import com.alaqel.station.data.preferences.ThemeMode
import com.alaqel.station.ui.components.formatAmount
import com.alaqel.station.ui.i18n.LocalAppStrings
import com.alaqel.station.ui.theme.AmberEnergy
import com.alaqel.station.ui.theme.CoralDanger
import com.alaqel.station.ui.theme.ElectricCyan
import com.alaqel.station.ui.theme.EmeraldSuccess
import com.alaqel.station.ui.theme.JetBrainsMonoFamily

@Composable
fun OperationsScreen(
    generators: List<GeneratorUnitEntity>,
    tickets: List<MaintenanceTicketEntity>,
    staffAccounts: List<StaffAccountEntity>,
    activeStaff: StaffAccountEntity?,
    preferences: AppPreferences,
    supportTickets: List<SupportTicketEntity>,
    latestSupportReply: String,
    onToggleGenerator: (GeneratorUnitEntity) -> Unit,
    onAdvanceTicket: (MaintenanceTicketEntity) -> Unit,
    onAddTicket: (title: String, zone: String, meter: String, priority: String, tech: String, cost: Double, notes: String) -> Unit,
    onSwitchStaff: (Long, String, (Boolean) -> Unit) -> Unit,
    onChangePin: (Long, String) -> Unit,
    onUpdateStaff: (StaffAccountEntity) -> Unit,
    onAddStaff: (name: String, role: String, phone: String, pin: String) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onUpdateTariff: (type: String, tariff: Double) -> Unit,
    onAskSupport: (message: String) -> Unit,
    onOpenCustomerPortal: () -> Unit,
    onChangeAppPassword: (old: String, new: String, onResult: (Boolean) -> Unit) -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onClearDemoData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var subTab by remember { mutableIntStateOf(0) }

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
                shape = SegmentedButtonDefaults.itemShape(0, 3),
                modifier = Modifier.testTag("ops_tab_maintenance")
            ) {
                Text(if (strings.isArabic) "الصيانة" else "Grid & Maint", maxLines = 1, fontSize = 11.sp)
            }
            SegmentedButton(
                selected = subTab == 1,
                onClick = { subTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(1, 3),
                modifier = Modifier.testTag("ops_tab_staff")
            ) {
                Text(if (strings.isArabic) "الصلاحيات" else "RBAC Staff", maxLines = 1, fontSize = 11.sp)
            }
            SegmentedButton(
                selected = subTab == 2,
                onClick = { subTab = 2 },
                shape = SegmentedButtonDefaults.itemShape(2, 3),
                modifier = Modifier.testTag("ops_tab_settings")
            ) {
                Text(if (strings.isArabic) "الدعم والإعداد" else "24/7 & Theme", maxLines = 1, fontSize = 11.sp)
            }
        }

        Spacer(Modifier.height(12.dp))

        when (subTab) {
            0 -> MaintenanceAndGeneratorsTab(
                generators = generators,
                tickets = tickets,
                onToggleGenerator = onToggleGenerator,
                onAdvanceTicket = onAdvanceTicket,
                onAddTicket = onAddTicket
            )
            1 -> StaffRbacTab(
                staffAccounts = staffAccounts,
                activeStaff = activeStaff,
                onSwitchStaff = onSwitchStaff,
                onChangePin = onChangePin,
                onUpdateStaff = onUpdateStaff,
                onAddStaff = onAddStaff
            )
            else -> SettingsAndSupportTab(
                preferences = preferences,
                supportTickets = supportTickets,
                latestSupportReply = latestSupportReply,
                onThemeChange = onThemeChange,
                onLanguageChange = onLanguageChange,
                onUpdateTariff = onUpdateTariff,
                onAskSupport = onAskSupport,
                onOpenCustomerPortal = onOpenCustomerPortal,
                onChangeAppPassword = onChangeAppPassword,
                onBackup = onBackup,
                onRestore = onRestore,
                onClearDemoData = onClearDemoData
            )
        }
    }
}

@Composable
private fun MaintenanceAndGeneratorsTab(
    generators: List<GeneratorUnitEntity>,
    tickets: List<MaintenanceTicketEntity>,
    onToggleGenerator: (GeneratorUnitEntity) -> Unit,
    onAdvanceTicket: (MaintenanceTicketEntity) -> Unit,
    onAddTicket: (title: String, zone: String, meter: String, priority: String, tech: String, cost: Double, notes: String) -> Unit
) {
    val strings = LocalAppStrings.current
    var showAddTicket by remember { mutableStateOf(false) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Text(
                text = if (strings.isArabic) "المنظومة الهجينة: الألواح الشمسية والبطاريات والمولدات" else "Hybrid Grid: Solar PV, Batteries & Diesel",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(generators, key = { it.id }) { gen ->
            val isRunning = gen.status == "RUNNING"
            val sourceIcon = when (gen.sourceType) {
                "SOLAR_PV" -> Icons.Rounded.WbSunny
                "BATTERY_BANK" -> Icons.Rounded.BatteryChargingFull
                else -> Icons.Rounded.Power
            }
            val sourceAccent = when (gen.sourceType) {
                "SOLAR_PV" -> AmberEnergy
                "BATTERY_BANK" -> ElectricCyan
                else -> if (isRunning) EmeraldSuccess else CoralDanger
            }
            val metricLabel = when (gen.sourceType) {
                "SOLAR_PV" -> if (strings.isArabic) "كفاءة الألواح" else "Efficiency"
                "BATTERY_BANK" -> if (strings.isArabic) "نسبة الشحن" else "SOC"
                else -> if (strings.isArabic) "الوقود" else "Fuel"
            }
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(sourceIcon, contentDescription = null, tint = sourceAccent, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(gen.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${gen.currentLoadKw} / ${gen.capacityKw} kW • $metricLabel: ${gen.fuelLevelPercent}%",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 12.sp,
                                    color = sourceAccent
                                )
                            }
                        }
                        OutlinedButton(onClick = { onToggleGenerator(gen) }) {
                            Icon(Icons.Rounded.Power, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isRunning) (if (strings.isArabic) "تعمل" else "ON") else (if (strings.isArabic) "احتياط" else "OFF"))
                        }
                    }
                    if (gen.inverterOrPanelInfo.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(gen.inverterOrPanelInfo, style = MaterialTheme.typography.bodySmall, color = ElectricCyan)
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (gen.currentLoadKw.toFloat() / gen.capacityKw.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = sourceAccent
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (strings.isArabic)
                            "ساعات التشغيل: ${formatAmount(gen.runningHours)} س • الصيانة القادمة عند: ${formatAmount(gen.nextServiceHours)} س"
                        else
                            "Hours: ${formatAmount(gen.runningHours)}h • Next Service: ${formatAmount(gen.nextServiceHours)}h",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (strings.isArabic) "بلاغات الصيانة والأعطال" else "Maintenance Tickets",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Button(onClick = { showAddTicket = true }, modifier = Modifier.testTag("add_maintenance_ticket_button")) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (strings.isArabic) "بلاغ صيانة" else "New Ticket")
                }
            }
        }

        items(tickets, key = { it.id }) { ticket ->
            val statusColor = when (ticket.status) {
                "RESOLVED" -> EmeraldSuccess
                "IN_PROGRESS" -> AmberEnergy
                else -> CoralDanger
            }
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ticket.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${ticket.zoneOrAsset} • ${ticket.assignedTech}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = statusColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = ticket.status,
                                color = statusColor,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (ticket.notes.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(ticket.notes, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${if (strings.isArabic) "التكلفة المقدرة:" else "Est. Cost:"} ${formatAmount(ticket.estimatedCost)} ${strings.yerCurrency}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp
                        )
                        OutlinedButton(onClick = { onAdvanceTicket(ticket) }) {
                            Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (strings.isArabic) "تحديث الحالة" else "Advance")
                        }
                    }
                }
            }
        }
    }

    if (showAddTicket) {
        var title by remember { mutableStateOf("") }
        var zone by remember { mutableStateOf("المغذي الأول - شارع تعز") }
        var meter by remember { mutableStateOf("") }
        var cost by remember { mutableStateOf("0") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddTicket = false },
            title = { Text(if (strings.isArabic) "تسجيل بلاغ صيانة فني" else "New Maintenance Ticket") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(if (strings.isArabic) "عنوان العطل" else "Issue Title") }, singleLine = true)
                    OutlinedTextField(value = zone, onValueChange = { zone = it }, label = { Text(if (strings.isArabic) "المغذي / المولد" else "Zone / Generator") }, singleLine = true)
                    OutlinedTextField(value = meter, onValueChange = { meter = it }, label = { Text(strings.meterNumber) }, singleLine = true)
                    OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text(if (strings.isArabic) "التكلفة التقديرية" else "Est. Cost") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(if (strings.isArabic) "التفاصيل" else "Details") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        onAddTicket(title, zone, meter, "HIGH", "طارق", cost.toDoubleOrNull() ?: 0.0, notes)
                        showAddTicket = false
                    }
                }) { Text(if (strings.isArabic) "حفظ" else "Save") }
            },
            dismissButton = { TextButton(onClick = { showAddTicket = false }) { Text(if (strings.isArabic) "إلغاء" else "Cancel") } }
        )
    }
}

@Composable
private fun StaffRbacTab(
    staffAccounts: List<StaffAccountEntity>,
    activeStaff: StaffAccountEntity?,
    onSwitchStaff: (Long, String, (Boolean) -> Unit) -> Unit,
    onChangePin: (Long, String) -> Unit,
    onUpdateStaff: (StaffAccountEntity) -> Unit,
    onAddStaff: (name: String, role: String, phone: String, pin: String) -> Unit
) {
    val strings = LocalAppStrings.current
    var showAddDialog by remember { mutableStateOf(false) }
    var pinTarget by remember { mutableStateOf<StaffAccountEntity?>(null) }
    var changePinTarget by remember { mutableStateOf<StaffAccountEntity?>(null) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.staffAndPermissions, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (strings.isArabic) "الموظف النشط الآن: ${activeStaff?.fullName ?: ""}" else "Active User: ${activeStaff?.fullName ?: ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ElectricCyan
                    )
                }
                Button(onClick = { showAddDialog = true }, modifier = Modifier.testTag("add_staff_button")) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (strings.isArabic) "موظف" else "Add")
                }
            }
        }

        items(staffAccounts, key = { it.id }) { staff ->
            val isActiveUser = activeStaff?.id == staff.id
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = if (isActiveUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface
                )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = AmberEnergy)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(staff.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${staff.roleTitle} • PIN: ••••", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp)
                            }
                        }
                        if (isActiveUser) {
                            Surface(color = EmeraldSuccess.copy(alpha = 0.2f), shape = RoundedCornerShape(50)) {
                                Text(
                                    text = if (strings.isArabic) "نشط الآن" else "Active",
                                    color = EmeraldSuccess,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            OutlinedButton(onClick = { pinTarget = staff }) {
                                Text(if (strings.isArabic) "تفعيل الدور" else "Switch")
                            }
                        }
                    }

                    TextButton(onClick = { changePinTarget = staff }) {
                        Text(if (strings.isArabic) "تغيير PIN" else "Change PIN")
                    }

                    // Granular Permission Toggles
                    PermissionToggleRow(
                        label = if (strings.isArabic) "قراءة العدادات" else "Read Meters",
                        checked = staff.canReadMeters,
                        onCheckedChange = { onUpdateStaff(staff.copy(canReadMeters = it)) }
                    )
                    PermissionToggleRow(
                        label = if (strings.isArabic) "تحصيل المدفوعات" else "Collect Payments",
                        checked = staff.canCollectPayments,
                        onCheckedChange = { onUpdateStaff(staff.copy(canCollectPayments = it)) }
                    )
                    PermissionToggleRow(
                        label = if (strings.isArabic) "استيراد +10,000 مشترك" else "Bulk Import 10k+",
                        checked = staff.canBulkImport,
                        onCheckedChange = { onUpdateStaff(staff.copy(canBulkImport = it)) }
                    )
                    PermissionToggleRow(
                        label = if (strings.isArabic) "تصدير التقارير المالية (PDF/Excel)" else "Export PDF & Excel Reports",
                        checked = staff.canExportReports,
                        onCheckedChange = { onUpdateStaff(staff.copy(canExportReports = it)) }
                    )
                    PermissionToggleRow(
                        label = if (strings.isArabic) "إدارة المولدات والصيانة" else "Manage Grid & Maintenance",
                        checked = staff.canManageMaintenance,
                        onCheckedChange = { onUpdateStaff(staff.copy(canManageMaintenance = it)) }
                    )
                    PermissionToggleRow(
                        label = if (strings.isArabic) "التحكم الكامل بصلاحيات الموظفين" else "Full Staff & Tariff Admin",
                        checked = staff.canManageStaff,
                        onCheckedChange = { onUpdateStaff(staff.copy(canManageStaff = it, canEditTariffs = it)) }
                    )
                }
            }
        }
    }

    pinTarget?.let { target ->
        var pinInput by remember(target.id) { mutableStateOf("") }
        var wrong by remember(target.id) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { pinTarget = null },
            title = { Text(if (strings.isArabic) "رمز PIN لـ ${target.fullName}" else "PIN for ${target.fullName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { v -> pinInput = v.filter { it.isDigit() }; wrong = false },
                        label = { Text("PIN") },
                        singleLine = true,
                        isError = wrong,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                    )
                    if (wrong) {
                        Text(if (strings.isArabic) "رمز غير صحيح" else "Wrong PIN", color = CoralDanger, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSwitchStaff(target.id, pinInput) { ok -> if (ok) pinTarget = null else wrong = true }
                }) { Text(if (strings.isArabic) "تأكيد" else "Confirm") }
            },
            dismissButton = { TextButton(onClick = { pinTarget = null }) { Text(if (strings.isArabic) "إلغاء" else "Cancel") } }
        )
    }

    changePinTarget?.let { target ->
        var newPin by remember(target.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { changePinTarget = null },
            title = { Text(if (strings.isArabic) "تغيير PIN لـ ${target.fullName}" else "Change PIN for ${target.fullName}") },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { v -> newPin = v.filter { it.isDigit() } },
                    label = { Text(if (strings.isArabic) "PIN جديد (4 أرقام على الأقل)" else "New PIN (min 4 digits)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newPin.length >= 4) {
                        onChangePin(target.id, newPin)
                        changePinTarget = null
                    }
                }) { Text(if (strings.isArabic) "حفظ" else "Save") }
            },
            dismissButton = { TextButton(onClick = { changePinTarget = null }) { Text(if (strings.isArabic) "إلغاء" else "Cancel") } }
        )
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var role by remember { mutableStateOf("COLLECTOR") }
        var phone by remember { mutableStateOf("") }
        var pin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (strings.isArabic) "إضافة حساب موظف" else "Add Staff Member") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (strings.isArabic) "الاسم الكامل" else "Full Name") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ACCOUNTANT", "COLLECTOR", "TECHNICIAN").forEach { r ->
                            FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r, fontSize = 10.sp) })
                        }
                    }
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(if (strings.isArabic) "الهاتف" else "Phone") }, singleLine = true)
                    OutlinedTextField(value = pin, onValueChange = { pin = it }, label = { Text(if (strings.isArabic) "PIN (4 أرقام على الأقل)" else "PIN (min 4 digits)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank() && pin.length >= 4) {
                        onAddStaff(name, role, phone, pin)
                        showAddDialog = false
                    }
                }) { Text(if (strings.isArabic) "إضافة" else "Add") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text(if (strings.isArabic) "إلغاء" else "Cancel") } }
        )
    }
}

@Composable
private fun PermissionToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsAndSupportTab(
    preferences: AppPreferences,
    supportTickets: List<SupportTicketEntity>,
    latestSupportReply: String,
    onThemeChange: (ThemeMode) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onUpdateTariff: (type: String, tariff: Double) -> Unit,
    onAskSupport: (String) -> Unit,
    onOpenCustomerPortal: () -> Unit,
    onChangeAppPassword: (old: String, new: String, onResult: (Boolean) -> Unit) -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onClearDemoData: () -> Unit
) {
    val strings = LocalAppStrings.current
    var supportQuestion by remember { mutableStateOf("") }
    var resTariff by remember { mutableStateOf("280") }
    var comTariff by remember { mutableStateOf("320") }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // Theme & Multi-language Card
        item {
            Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = AmberEnergy)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.switchTheme, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.themeMode == mode,
                                onClick = { onThemeChange(mode) },
                                label = {
                                    Text(
                                        when (mode) {
                                            ThemeMode.SYSTEM -> if (strings.isArabic) "تلقائي" else "System"
                                            ThemeMode.LIGHT -> if (strings.isArabic) "نهاري" else "Light"
                                            ThemeMode.DARK -> if (strings.isArabic) "ليلي" else "Dark"
                                        }
                                    )
                                }
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Translate, contentDescription = null, tint = ElectricCyan)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.switchLanguage, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = preferences.language == AppLanguage.ARABIC,
                            onClick = { onLanguageChange(AppLanguage.ARABIC) },
                            label = { Text("العربية (RTL)") }
                        )
                        FilterChip(
                            selected = preferences.language == AppLanguage.ENGLISH,
                            onClick = { onLanguageChange(AppLanguage.ENGLISH) },
                            label = { Text("English (LTR)") }
                        )
                    }

                    OutlinedButton(onClick = onOpenCustomerPortal, modifier = Modifier.fillMaxWidth()) {
                        Text(if (strings.isArabic) "معاينة تطبيق العملاء (بوابة المشترك)" else "Open Customer Portal App View")
                    }
                }
            }
        }

        // Security, backup & data
        item {
            var showPwDialog by remember { mutableStateOf(false) }
            var showRestoreConfirm by remember { mutableStateOf(false) }
            var showClearConfirm by remember { mutableStateOf(false) }
            Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (strings.isArabic) "الأمان والنسخ الاحتياطي" else "Security & Backup", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = { showPwDialog = true }, modifier = Modifier.fillMaxWidth().testTag("change_password_button")) {
                        Text(if (strings.isArabic) "تغيير كلمة مرور التطبيق" else "Change app password")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onBackup, modifier = Modifier.weight(1f).testTag("backup_button")) {
                            Text(if (strings.isArabic) "نسخ احتياطي" else "Backup")
                        }
                        OutlinedButton(onClick = { showRestoreConfirm = true }, modifier = Modifier.weight(1f).testTag("restore_button")) {
                            Text(if (strings.isArabic) "استعادة" else "Restore")
                        }
                    }
                    Text(
                        if (strings.isArabic) "ملف النسخة الاحتياطية يحوي بيانات المشتركين والحسابات بدون تشفير، احفظه في مكان آمن."
                        else "The backup file contains subscriber and accounting data unencrypted. Store it somewhere safe.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = { showClearConfirm = true }, modifier = Modifier.fillMaxWidth().testTag("clear_demo_button")) {
                        Text(if (strings.isArabic) "مسح البيانات التجريبية وبدء سجل جديد" else "Clear demo data and start fresh", color = CoralDanger)
                    }
                }
            }

            if (showPwDialog) {
                var oldPw by remember { mutableStateOf("") }
                var newPw by remember { mutableStateOf("") }
                var confirmPw by remember { mutableStateOf("") }
                var pwError by remember { mutableStateOf<String?>(null) }
                AlertDialog(
                    onDismissRequest = { showPwDialog = false },
                    title = { Text(if (strings.isArabic) "تغيير كلمة المرور" else "Change password") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = oldPw, onValueChange = { oldPw = it }, label = { Text(if (strings.isArabic) "الحالية" else "Current") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                            OutlinedTextField(value = newPw, onValueChange = { newPw = it }, label = { Text(if (strings.isArabic) "الجديدة (8 أحرف على الأقل)" else "New (min 8 chars)") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                            OutlinedTextField(value = confirmPw, onValueChange = { confirmPw = it }, label = { Text(if (strings.isArabic) "تأكيد الجديدة" else "Confirm new") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                            pwError?.let { Text(it, color = CoralDanger, style = MaterialTheme.typography.bodySmall) }
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            when {
                                newPw.length < 8 -> pwError = if (strings.isArabic) "الكلمة الجديدة قصيرة" else "New password too short"
                                newPw != confirmPw -> pwError = if (strings.isArabic) "غير متطابقتين" else "Passwords do not match"
                                else -> onChangeAppPassword(oldPw, newPw) { ok ->
                                    if (ok) showPwDialog = false
                                    else pwError = if (strings.isArabic) "كلمة المرور الحالية غير صحيحة" else "Current password is incorrect"
                                }
                            }
                        }) { Text(if (strings.isArabic) "حفظ" else "Save") }
                    },
                    dismissButton = { TextButton(onClick = { showPwDialog = false }) { Text(if (strings.isArabic) "إلغاء" else "Cancel") } }
                )
            }
            if (showRestoreConfirm) {
                AlertDialog(
                    onDismissRequest = { showRestoreConfirm = false },
                    title = { Text(if (strings.isArabic) "استعادة نسخة احتياطية؟" else "Restore backup?") },
                    text = { Text(if (strings.isArabic) "سيتم استبدال كل البيانات الحالية بمحتوى النسخة، ثم يُعاد تشغيل التطبيق." else "All current data will be replaced and the app will restart.") },
                    confirmButton = { Button(onClick = { showRestoreConfirm = false; onRestore() }) { Text(if (strings.isArabic) "اختيار ملف" else "Choose file") } },
                    dismissButton = { TextButton(onClick = { showRestoreConfirm = false }) { Text(if (strings.isArabic) "إلغاء" else "Cancel") } }
                )
            }
            if (showClearConfirm) {
                AlertDialog(
                    onDismissRequest = { showClearConfirm = false },
                    title = { Text(if (strings.isArabic) "مسح البيانات؟" else "Clear data?") },
                    text = { Text(if (strings.isArabic) "سيتم حذف المشتركين والقراءات والعمليات المالية وبلاغات الصيانة. حسابات الموظفين والمولدات تبقى. لا يمكن التراجع، خذ نسخة احتياطية أولاً." else "Subscribers, readings, transactions and tickets will be deleted. Staff and generators stay. This cannot be undone; take a backup first.") },
                    confirmButton = { Button(onClick = { showClearConfirm = false; onClearDemoData() }) { Text(if (strings.isArabic) "مسح" else "Clear") } },
                    dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text(if (strings.isArabic) "إلغاء" else "Cancel") } }
                )
            }
        }

        // Tariff Settings Card
        item {
            Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (strings.isArabic) "إدارة تعرفة الكهرباء (ر.ي / ك.و.س)" else "Tariff Configuration (YER / kWh)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = resTariff,
                            onValueChange = { resTariff = it },
                            label = { Text(if (strings.isArabic) "المنزلي" else "Residential") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = { resTariff.toDoubleOrNull()?.let { onUpdateTariff("RESIDENTIAL", it) } }) {
                            Text(if (strings.isArabic) "تحديث" else "Save")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = comTariff,
                            onValueChange = { comTariff = it },
                            label = { Text(if (strings.isArabic) "التجاري" else "Commercial") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = { comTariff.toDoubleOrNull()?.let { onUpdateTariff("COMMERCIAL", it) } }) {
                            Text(if (strings.isArabic) "تحديث" else "Save")
                        }
                    }
                }
            }
        }

        // 24/7 Support Center
        item {
            Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = EmeraldSuccess)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.support247Title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f), shape = RoundedCornerShape(10.dp)) {
                        Text(strings.insightsNote, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
                    }
                    OutlinedTextField(
                        value = supportQuestion,
                        onValueChange = { supportQuestion = it },
                        label = { Text(if (strings.isArabic) "اسأل الدعم الفني (مثال: كيف أطبع حرارياً أو أرفع 10000 مشترك؟)" else "Ask 24/7 Support...") },
                        modifier = Modifier.fillMaxWidth().testTag("support_question_input")
                    )
                    Button(
                        onClick = {
                            if (supportQuestion.isNotBlank()) {
                                onAskSupport(supportQuestion)
                                supportQuestion = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("send_support_question_button")
                    ) {
                        Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (strings.isArabic) "إرسال للدعم الفني 24/7" else "Send to 24/7 Support")
                    }
                    if (latestSupportReply.isNotBlank()) {
                        Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f), shape = RoundedCornerShape(10.dp)) {
                            Text(latestSupportReply, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                        }
                    }
                }
            }
        }

        items(supportTickets.take(5), key = { it.id }) { ticket ->
            Card(shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(ticket.message, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(4.dp))
                    Text(ticket.reply, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
