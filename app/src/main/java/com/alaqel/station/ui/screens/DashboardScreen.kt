package com.alaqel.station.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ElectricMeter
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alaqel.station.R
import com.alaqel.station.data.insights.SmartAlertInsight
import com.alaqel.station.data.local.GeneratorUnitEntity
import com.alaqel.station.data.local.StaffAccountEntity
import com.alaqel.station.data.local.StationSummaryStats
import com.alaqel.station.ui.components.FinancialComparisonChart
import com.alaqel.station.ui.components.KpiStatCard
import com.alaqel.station.ui.components.formatAmount
import com.alaqel.station.ui.i18n.LocalAppStrings
import com.alaqel.station.ui.theme.AmberEnergy
import com.alaqel.station.ui.theme.CoralDanger
import com.alaqel.station.ui.theme.ElectricCyan
import com.alaqel.station.ui.theme.EmeraldSuccess
import com.alaqel.station.ui.theme.JetBrainsMonoFamily
import com.alaqel.station.ui.theme.MidnightNavy

@Composable
fun DashboardScreen(
    stats: StationSummaryStats,
    totalCollections: Double,
    totalExpenses: Double,
    generators: List<GeneratorUnitEntity>,
    insights: List<SmartAlertInsight>,
    activeStaff: StaffAccountEntity?,
    onOpenMeterReading: () -> Unit,
    onOpenPayment: () -> Unit,
    onOpenBulkImport: () -> Unit,
    onExportPdf: () -> Unit,
    onExportExcel: () -> Unit,
    onOpenCustomerPortal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val netCashflow = totalCollections - totalExpenses
    val runningKw = generators.filter { it.status == "RUNNING" }.sumOf { it.currentLoadKw }
    val totalCapacityKw = generators.sumOf { it.capacityKw }.coerceAtLeast(1)
    val solarKw = generators.filter { it.sourceType == "SOLAR_PV" && it.status == "RUNNING" }.sumOf { it.currentLoadKw }
    val dieselKw = generators.filter { it.sourceType == "DIESEL_GEN" && it.status == "RUNNING" }.sumOf { it.currentLoadKw }
    val batterySoc = generators.firstOrNull { it.sourceType == "BATTERY_BANK" }?.fuelLevelPercent ?: 0
    val solarSharePct = if (runningKw > 0) ((solarKw * 100) / runningKw) else 0

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Banner Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_station_hero),
                        contentDescription = strings.appTitle,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        MidnightNavy.copy(alpha = 0.45f),
                                        MidnightNavy.copy(alpha = 0.92f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = EmeraldSuccess.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.CloudOff,
                                        contentDescription = null,
                                        tint = EmeraldSuccess,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = strings.offlineReady,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }

                            Surface(
                                color = AmberEnergy.copy(alpha = 0.24f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onOpenCustomerPortal)
                                    .testTag("switch_to_customer_portal_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.PersonOutline,
                                        contentDescription = null,
                                        tint = AmberEnergy,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = strings.customerPortal,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Column {
                            Text(
                                text = strings.appTitle,
                                color = Color.White,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${strings.stationSubtitle} • ${activeStaff?.fullName ?: ""}",
                                color = Color.White.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = if (strings.isArabic) "الحمل: $runningKw / $totalCapacityKw kW" else "Load: $runningKw / $totalCapacityKw kW",
                                    fontFamily = JetBrainsMonoFamily,
                                    color = ElectricCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (strings.isArabic) "شمسي: $solarKw kW ($solarSharePct%)" else "Solar: $solarKw kW ($solarSharePct%)",
                                    fontFamily = JetBrainsMonoFamily,
                                    color = AmberEnergy,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Hybrid Solar + Diesel Mix Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (strings.isArabic) "الألواح الشمسية" else "Solar PV",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$solarKw kW",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = AmberEnergy,
                            fontSize = 15.sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (strings.isArabic) "بنك البطاريات" else "Battery SOC",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$batterySoc%",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = ElectricCyan,
                            fontSize = 15.sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (strings.isArabic) "مولدات الديزل" else "Diesel Gen",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$dieselKw kW",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldSuccess,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }

        // KPI Grid 2x2
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiStatCard(
                        title = strings.totalSubscribers,
                        value = formatAmount(stats.totalSubscribers.toDouble()),
                        unit = if (strings.isArabic) "مشترك" else "accts",
                        icon = Icons.Rounded.Groups,
                        accentColor = ElectricCyan,
                        modifier = Modifier.weight(1f)
                    )
                    KpiStatCard(
                        title = strings.totalCollections,
                        value = formatAmount(totalCollections),
                        unit = strings.yerCurrency,
                        icon = Icons.Rounded.Payments,
                        accentColor = EmeraldSuccess,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiStatCard(
                        title = strings.totalDebts,
                        value = formatAmount(stats.totalDebt),
                        unit = strings.yerCurrency,
                        icon = Icons.Rounded.WarningAmber,
                        accentColor = AmberEnergy,
                        modifier = Modifier.weight(1f)
                    )
                    KpiStatCard(
                        title = strings.netCashflow,
                        value = formatAmount(netCashflow),
                        unit = strings.yerCurrency,
                        icon = Icons.Rounded.AccountBalanceWallet,
                        accentColor = if (netCashflow >= 0) EmeraldSuccess else CoralDanger,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick Actions Grid
        item {
            Text(
                text = strings.quickActions,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionTile(
                        title = strings.newReading,
                        icon = Icons.Rounded.ElectricMeter,
                        color = ElectricCyan,
                        tag = "quick_action_reading",
                        onClick = onOpenMeterReading,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        title = strings.collectPayment,
                        icon = Icons.Rounded.Payments,
                        color = EmeraldSuccess,
                        tag = "quick_action_payment",
                        onClick = onOpenPayment,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        title = strings.bulkImport,
                        icon = Icons.Rounded.UploadFile,
                        color = AmberEnergy,
                        tag = "quick_action_import",
                        onClick = onOpenBulkImport,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionTile(
                        title = strings.exportPdf,
                        icon = Icons.Rounded.PictureAsPdf,
                        color = CoralDanger,
                        tag = "quick_action_pdf",
                        onClick = onExportPdf,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        title = strings.exportExcel,
                        icon = Icons.Rounded.TableView,
                        color = EmeraldSuccess,
                        tag = "quick_action_excel",
                        onClick = onExportExcel,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        title = strings.customerPortal,
                        icon = Icons.Rounded.Badge,
                        color = MaterialTheme.colorScheme.primary,
                        tag = "quick_action_portal",
                        onClick = onOpenCustomerPortal,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Financial Canvas Chart
        item {
            FinancialComparisonChart(
                collections = totalCollections,
                expenses = totalExpenses,
                debts = stats.totalDebt
            )
        }

        // Smart Consumption Alerts
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = AmberEnergy)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = strings.smartAlertsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.insightsNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        items(insights) { insight ->
            val accent = when (insight.severity) {
                "CRITICAL" -> CoralDanger
                "WARNING" -> AmberEnergy
                else -> ElectricCyan
            }
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .padding(top = 4.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(insight.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(insight.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    icon: ImageVector,
    color: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .testTag(tag)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = color, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}
