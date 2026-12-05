package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.domain.SalaryCalculatorEngine
import com.example.model.FuelType
import com.example.model.OwnerConstants
import com.example.model.UiState
import com.example.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricCard
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContent
import com.example.ui.components.formatInr
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.DutyEmerald600
import com.example.ui.theme.FleetAmber600
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.FleetViewModel
import java.util.Locale

@Composable
fun KilometerTrackingScreen(viewModel: FleetViewModel) {
    val sessionInit by viewModel.sessionInit.collectAsStateWithLifecycle()
    val vehiclesState by viewModel.vehicles.collectAsStateWithLifecycle()
    val sessionsState by viewModel.dutySessions.collectAsStateWithLifecycle()
    val driversState by viewModel.allDrivers.collectAsStateWithLifecycle()

    val isAdmin = sessionInit.isAdmin
    val vehicles = (vehiclesState as? UiState.Success)?.data ?: emptyList()
    val sessions = (sessionsState as? UiState.Success)?.data ?: emptyList()
    val drivers = (driversState as? UiState.Success)?.data ?: emptyList()

    var vehNumber by remember { mutableStateOf("") }
    var vehModel by remember { mutableStateOf("") }
    var vehFuel by remember { mutableStateOf(FuelType.DIESEL) }
    var vehOdo by remember { mutableStateOf("") }
    var selectedDriverUid by remember { mutableStateOf("") }

    val totalFleetKm = sessions.sumOf { it.totalKilometers }
    val maxTripKm = (sessions.maxOfOrNull { it.totalKilometers } ?: 1.0).coerceAtLeast(1.0)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            MetricCard(
                title = "Total Logged Distance",
                value = "${String.format(Locale.US, "%.1f", totalFleetKm)} km",
                subtitle = "Across ${sessions.size} duty sessions",
                icon = Icons.Filled.Speed,
                accentColor = FleetAmber600
            )
        }

        if (isAdmin) {
            item {
                SectionCard(title = "Add / Update Fleet Vehicle", subtitle = "Assign vehicles and track odometer baseline") {
                    OutlinedTextField(
                        value = vehNumber,
                        onValueChange = { vehNumber = it },
                        label = { Text("Vehicle Number (e.g., OD-02-AK-1430)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = vehModel,
                            onValueChange = { vehModel = it },
                            label = { Text("Model (e.g., Innova Crysta)") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = vehOdo,
                            onValueChange = { vehOdo = it },
                            label = { Text("Odometer (km)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FuelType.entries.forEach { fuel ->
                            FilterChip(
                                selected = vehFuel == fuel,
                                onClick = { vehFuel = fuel },
                                label = { Text(fuel.label) }
                            )
                        }
                    }
                    if (drivers.any { it.driverUid.isNotBlank() }) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedDriverUid.isBlank(),
                                onClick = { selectedDriverUid = "" },
                                label = { Text("Unassigned") }
                            )
                            drivers.filter { it.driverUid.isNotBlank() }.forEach { drv ->
                                FilterChip(
                                    selected = selectedDriverUid == drv.driverUid,
                                    onClick = { selectedDriverUid = drv.driverUid },
                                    label = { Text(drv.fullName) }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val assignedDrv = drivers.firstOrNull { it.driverUid == selectedDriverUid }
                            viewModel.saveVehicle(
                                vehicleId = null,
                                vehicleNumber = vehNumber,
                                model = vehModel,
                                fuelType = vehFuel.name,
                                assignedDriverUid = assignedDrv?.driverUid ?: "",
                                assignedDriverName = assignedDrv?.fullName ?: "",
                                currentOdometerKm = vehOdo.toDoubleOrNull() ?: 0.0,
                                status = "ACTIVE",
                                onSuccess = {
                                    vehNumber = ""
                                    vehModel = ""
                                    vehOdo = ""
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Vehicle")
                    }
                }
            }
        }

        item {
            SectionCard(title = "Fleet Vehicles") {
                if (vehicles.isEmpty()) {
                    EmptyStateCard("No vehicles added", "Add fleet vehicles above to track odometers.", Icons.Filled.DirectionsCar)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        vehicles.forEach { v ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("${v.vehicleNumber} • ${v.model}", fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${v.fuelType} • ${v.assignedDriverName.ifBlank { "Unassigned" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${v.currentOdometerKm} km",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }

        item {
            SectionCard(title = "Trip Kilometer Logs", subtitle = "Start vs End odometer per duty session") {
                if (sessions.isEmpty()) {
                    EmptyStateCard("No trip logs yet", "Start and end a duty shift to record trip kilometers.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        sessions.take(20).forEach { s ->
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${s.dateKey} • ${s.vehicleNumber} (${s.driverName})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "${s.totalKilometers} km",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                Text(
                                    text = "Start: ${s.startOdometerKm} km → End: ${s.endOdometerKm} km",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { (s.totalKilometers / maxTripKm).toFloat().coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AttendanceHistoryScreen(viewModel: FleetViewModel) {
    val attendanceState by viewModel.attendance.collectAsStateWithLifecycle()
    val records = (attendanceState as? UiState.Success)?.data ?: emptyList()

    val presentCount = records.count { it.status == "PRESENT" }
    val onDutyCount = records.count { it.status == "ON_DUTY" }
    val halfDayCount = records.count { it.status == "HALF_DAY" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionCard(title = "Attendance Overview", subtitle = "Automatically synced with Duty Start & End") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill("Present: $presentCount", DutyEmerald600)
                    StatusPill("On Duty: $onDutyCount", FleetAmber600)
                    StatusPill("Half Day: $halfDayCount", MaterialTheme.colorScheme.primary)
                }
            }
        }

        item {
            SectionCard(title = "Daily Attendance Log") {
                UiStateContent(
                    state = attendanceState,
                    emptyCheck = { it.isEmpty() },
                    emptyTitle = "No attendance records yet",
                    emptyTip = "Attendance entries are recorded automatically when a driver starts duty."
                ) { list ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        list.forEach { rec ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${rec.dateKey} • ${rec.driverName}", fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "In: ${formatTimestamp(rec.checkInEpochMs)} • Out: ${formatTimestamp(rec.checkOutEpochMs)}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            text = "Hours: ${rec.dutyHours}h • Distance: ${rec.totalKm} km",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    StatusPill(
                                        label = rec.status,
                                        color = if (rec.status == "PRESENT" || rec.status == "ON_DUTY") DutyEmerald600 else FleetAmber600
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MonthlyReportsScreen(viewModel: FleetViewModel) {
    val context = LocalContext.current
    val sessionInit by viewModel.sessionInit.collectAsStateWithLifecycle()
    val driversState by viewModel.allDrivers.collectAsStateWithLifecycle()
    val sessionsState by viewModel.dutySessions.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendance.collectAsStateWithLifecycle()
    val advancesState by viewModel.advances.collectAsStateWithLifecycle()
    val paymentsState by viewModel.payments.collectAsStateWithLifecycle()
    val savedReportsState by viewModel.monthlyReports.collectAsStateWithLifecycle()
    val selectedMonth by viewModel.selectedMonthKey.collectAsStateWithLifecycle()

    val isAdmin = sessionInit.isAdmin
    val drivers = (driversState as? UiState.Success)?.data ?: emptyList()
    val sessions = (sessionsState as? UiState.Success)?.data ?: emptyList()
    val attendance = (attendanceState as? UiState.Success)?.data ?: emptyList()
    val advances = (advancesState as? UiState.Success)?.data ?: emptyList()
    val payments = (paymentsState as? UiState.Success)?.data ?: emptyList()
    val savedReports = (savedReportsState as? UiState.Success)?.data ?: emptyList()

    var monthInput by remember(selectedMonth) { mutableStateOf(selectedMonth) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionCard(title = "Monthly Reports", subtitle = "Aggregate duties, overtime, km, advances & net payouts") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = monthInput,
                        onValueChange = { monthInput = it },
                        label = { Text("Month (YYYY-MM)") },
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = { viewModel.setMonthKey(monthInput.trim()) }) {
                        Text("Apply")
                    }
                }
            }
        }

        item {
            val activeDrivers = drivers.filter { it.driverUid.isNotBlank() }
            if (activeDrivers.isEmpty()) {
                EmptyStateCard("No driver reports", "Register drivers and complete duties to generate monthly reports.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    activeDrivers.forEach { drv ->
                        val liveReport = SalaryCalculatorEngine.aggregateMonthlyReport(
                            driverUid = drv.driverUid,
                            driverName = drv.fullName,
                            monthKey = selectedMonth,
                            sessions = sessions,
                            attendance = attendance,
                            advances = advances,
                            payments = payments,
                            generatedByUid = viewModel.currentUserId
                        )

                        SectionCard(
                            title = "${drv.fullName} • $selectedMonth",
                            subtitle = "${liveReport.totalDuties} duties • ${liveReport.presentDays} present days",
                            trailing = {
                                OutlinedButton(onClick = {
                                    val shareText = buildString {
                                        appendLine("AKBAR DRIVER PRO - MONTHLY REPORT ($selectedMonth)")
                                        appendLine("Owner: ${OwnerConstants.OWNER_NAME} (${OwnerConstants.OWNER_MOBILE})")
                                        appendLine("Driver: ${drv.fullName} (${drv.assignedVehicleNumber})")
                                        appendLine("Total Duties: ${liveReport.totalDuties} | Present Days: ${liveReport.presentDays}")
                                        appendLine("Hours: ${liveReport.totalHours}h (OT: ${liveReport.totalOvertimeHours}h)")
                                        appendLine("Distance: ${liveReport.totalKilometers} km")
                                        appendLine("Base Pay: ${formatInr(liveReport.totalFixedAmount)}")
                                        appendLine("Food Allowance: ${formatInr(liveReport.totalFoodAllowance)}")
                                        appendLine("Overtime Pay: ${formatInr(liveReport.totalOvertimeAmount)}")
                                        appendLine("Other Earnings: ${formatInr(liveReport.totalOtherEarnings)}")
                                        appendLine("Advances: -${formatInr(liveReport.totalAdvances)}")
                                        appendLine("Paid So Far: -${formatInr(liveReport.totalPaid)}")
                                        appendLine("Net Balance: ${formatInr(liveReport.netBalance)}")
                                    }
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Akbar Driver Pro Report $selectedMonth - ${drv.fullName}")
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share Monthly Report"))
                                }) {
                                    Icon(Icons.Filled.Share, contentDescription = "Share Report", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Share")
                                }
                            }
                        ) {
                            Text(
                                text = "Hours: ${liveReport.totalHours}h (OT ${liveReport.totalOvertimeHours}h) • Distance: ${liveReport.totalKilometers} km",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Base ${formatInr(liveReport.totalFixedAmount)} + Food ${formatInr(liveReport.totalFoodAllowance)} + OT ${formatInr(liveReport.totalOvertimeAmount)} + Other ${formatInr(liveReport.totalOtherEarnings)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Advances ${formatInr(liveReport.totalAdvances)} • Paid ${formatInr(liveReport.totalPaid)} • Net Balance ${formatInr(liveReport.netBalance)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            if (isAdmin) {
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        viewModel.generateAndSaveReport(
                                            driver = drv,
                                            monthKey = selectedMonth,
                                            sessions = sessions,
                                            attendanceList = attendance,
                                            advancesList = advances,
                                            paymentsList = payments
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Save Official Monthly Report")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (savedReports.isNotEmpty()) {
            item {
                SectionCard(title = "Archived Monthly Reports", subtitle = "${savedReports.size} saved snapshots") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        savedReports.forEach { rep ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${rep.monthKey} • ${rep.driverName}", fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${rep.totalDuties} duties • ${formatInr(rep.netBalance)} bal",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFamily
                                )
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    viewModel: FleetViewModel,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val sessionInit by viewModel.sessionInit.collectAsStateWithLifecycle()
    val auditState by viewModel.auditLogs.collectAsStateWithLifecycle()
    val logs = (auditState as? UiState.Success)?.data ?: emptyList()

    val mapsKeyConfigured = remember {
        val k = BuildConfig.MAPS_API_KEY
        k.isNotBlank() && k != "MY_MAPS_API_KEY"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionCard(
                title = "Akbar Driver Pro • Owner & System",
                subtitle = "Production Fleet Operations Platform"
            ) {
                Text("Owner: ${OwnerConstants.OWNER_NAME} (Age ${OwnerConstants.OWNER_AGE})", fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Icon(Icons.Filled.Phone, contentDescription = "Owner Mobile", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Mobile: ${OwnerConstants.OWNER_MOBILE}")
                }
                Text("Signed-in Account: ${viewModel.userEmail}", style = MaterialTheme.typography.bodySmall)
                Text(
                    text = "Active Role: ${sessionInit.activeRole.name} (Admin Privileges: ${if (sessionInit.isAdmin) "Verified" else "Driver Only"})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )

                if (sessionInit.isAdmin) {
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.switchActiveRole(UserRole.ADMIN) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = "Admin Mode", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Admin Mode")
                        }
                        OutlinedButton(
                            onClick = { viewModel.switchActiveRole(UserRole.DRIVER) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.DirectionsCar, contentDescription = "Driver Mode", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Driver Mode")
                        }
                    }
                }
            }
        }

        item {
            SectionCard(title = "All Modules Directory") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onNavigate("kilometer_tracking") }, modifier = Modifier.fillMaxWidth()) {
                        Text("Vehicles & Kilometer Tracking")
                    }
                    OutlinedButton(onClick = { onNavigate("overtime_calculator") }, modifier = Modifier.fillMaxWidth()) {
                        Text("Overtime & Salary Calculator")
                    }
                    OutlinedButton(onClick = { onNavigate("food_allowance_settings") }, modifier = Modifier.fillMaxWidth()) {
                        Text("Food Allowance Settings")
                    }
                    OutlinedButton(onClick = { onNavigate("monthly_reports") }, modifier = Modifier.fillMaxWidth()) {
                        Text("Monthly Reports")
                    }
                    OutlinedButton(onClick = { onNavigate("driver_registration") }, modifier = Modifier.fillMaxWidth()) {
                        Text("Driver Registration")
                    }
                }
            }
        }

        item {
            SectionCard(title = "Backend & Credential Status") {
                val dbId = context.getString(R.string.firestore_database_id)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = "Firebase Connected", tint = DutyEmerald600, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Cloud Firestore & Google Auth: Connected", fontWeight = FontWeight.SemiBold)
                }
                Text("Database ID: $dbId", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Maps API Key (Secrets Panel): ${if (mapsKeyConfigured) "Configured" else "Using built-in interactive Telemetry Canvas + External Maps deep-link"}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        item {
            SectionCard(title = "Recent Audit Trail", subtitle = "Immutable activity log") {
                if (logs.isEmpty()) {
                    EmptyStateCard("No audit logs yet", "Actions like duty start/end, salary updates, and payouts are logged here.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        logs.take(10).forEach { log ->
                            Text("${log.action} • ${log.actorName}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(log.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            HorizontalDivider()
                        }
                    }
                }
            }
        }

        item {
            Button(
                onClick = { signOutUser(credentialManager, scope) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("settings_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign Out")
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }
}
