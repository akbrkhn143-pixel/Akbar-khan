package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.SalaryCalculatorEngine
import com.example.model.DriverProfile
import com.example.model.DutySession
import com.example.model.OwnerConstants
import com.example.model.PaymentMethod
import com.example.model.SalaryConfiguration
import com.example.model.UiState
import com.example.ui.components.Base64PhotoThumbnail
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LiveGpsTelemetryCanvas
import com.example.ui.components.MetricCard
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContent
import com.example.ui.components.formatInr
import com.example.ui.components.formatTimeOnly
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.DutyEmerald600
import com.example.ui.theme.FleetAmber600
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.FleetViewModel
import java.util.Locale

@Composable
fun AdminDashboardScreen(
    viewModel: FleetViewModel,
    onNavigate: (String) -> Unit
) {
    val driversState by viewModel.allDrivers.collectAsStateWithLifecycle()
    val sessionsState by viewModel.dutySessions.collectAsStateWithLifecycle()
    val photosState by viewModel.speedometerPhotos.collectAsStateWithLifecycle()
    val paymentsState by viewModel.payments.collectAsStateWithLifecycle()
    val advancesState by viewModel.advances.collectAsStateWithLifecycle()

    val drivers = (driversState as? UiState.Success)?.data ?: emptyList()
    val sessions = (sessionsState as? UiState.Success)?.data ?: emptyList()
    val photos = (photosState as? UiState.Success)?.data ?: emptyList()
    val payments = (paymentsState as? UiState.Success)?.data ?: emptyList()
    val advances = (advancesState as? UiState.Success)?.data ?: emptyList()

    val activeDriversCount = drivers.count { it.onDuty }
    val totalKm = sessions.sumOf { it.totalKilometers }
    val totalPaid = payments.filter { it.status == "PAID" }.sumOf { it.netAmount }
    val pendingAdvances = advances.count { it.status == "PENDING" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionCard(
                title = "Akbar Fleet Command",
                subtitle = "Owner: ${OwnerConstants.OWNER_NAME} • Mobile: ${OwnerConstants.OWNER_MOBILE}",
                trailing = {
                    StatusPill(
                        label = "$activeDriversCount On Duty",
                        color = if (activeDriversCount > 0) DutyEmerald600 else FleetAmber600
                    )
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricCard(
                        title = "Active Fleet",
                        value = "$activeDriversCount/${drivers.size}",
                        subtitle = "Drivers on duty",
                        icon = Icons.Filled.DirectionsCar,
                        accentColor = DutyEmerald600,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        title = "Total Distance",
                        value = "${String.format(Locale.US, "%.1f", totalKm)} km",
                        subtitle = "${sessions.size} duty shifts",
                        icon = Icons.Filled.Speed,
                        accentColor = FleetAmber600,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricCard(
                        title = "Total Paid",
                        value = formatInr(totalPaid),
                        subtitle = "${payments.size} payouts",
                        icon = Icons.Filled.AccountBalanceWallet,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        title = "Advance Req.",
                        value = "$pendingAdvances",
                        subtitle = "Pending approval",
                        icon = Icons.Filled.AttachMoney,
                        accentColor = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            SectionCard(title = "Fleet Modules", subtitle = "Tap any module to open") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickModuleChip("Register Driver", Icons.Filled.PersonAdd) { onNavigate("driver_registration") }
                    QuickModuleChip("Live GPS Map", Icons.Filled.GpsFixed) { onNavigate("live_gps_map") }
                    QuickModuleChip("Salary & Pay", Icons.Filled.AttachMoney) { onNavigate("salary_management") }
                    QuickModuleChip("OT Calculator", Icons.Filled.Calculate) { onNavigate("overtime_calculator") }
                    QuickModuleChip("Food Rules", Icons.Filled.Restaurant) { onNavigate("food_allowance_settings") }
                    QuickModuleChip("KM Tracking", Icons.Filled.Speed) { onNavigate("kilometer_tracking") }
                    QuickModuleChip("Attendance", Icons.Filled.EventAvailable) { onNavigate("attendance_history") }
                    QuickModuleChip("Reports", Icons.Filled.Assessment) { onNavigate("monthly_reports") }
                    QuickModuleChip("Settings", Icons.Filled.Settings) { onNavigate("settings") }
                }
            }
        }

        item {
            SectionCard(
                title = "Registered Drivers",
                subtitle = "Live duty & GPS telemetry overview",
                trailing = {
                    OutlinedButton(onClick = { onNavigate("driver_registration") }) {
                        Text("+ Driver")
                    }
                }
            ) {
                UiStateContent(
                    state = driversState,
                    emptyCheck = { it.isEmpty() },
                    emptyTitle = "No drivers registered",
                    emptyTip = "Register a driver to assign vehicles, salary rules, and live GPS tracking."
                ) { driverList ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        driverList.forEach { driver ->
                            DriverSummaryRow(
                                driver = driver,
                                onTrackClick = {
                                    viewModel.selectDriverFilter(driver.driverUid)
                                    onNavigate("live_gps_map")
                                },
                                onSalaryClick = {
                                    viewModel.selectDriverFilter(driver.driverUid)
                                    onNavigate("salary_management")
                                }
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionCard(
                title = "Speedometer Verification Feed",
                subtitle = "Captured odometer photos with GPS tags",
                trailing = {
                    OutlinedButton(onClick = { onNavigate("kilometer_tracking") }) {
                        Text("KM Logs")
                    }
                }
            ) {
                if (photos.isEmpty()) {
                    EmptyStateCard(
                        title = "No speedometer photos yet",
                        tip = "Photos uploaded at Duty Start and Duty End will appear here.",
                        icon = Icons.Filled.CameraAlt
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(photos.take(10), key = { it.id }) { photo ->
                            Card(
                                modifier = Modifier.width(210.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                )
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Base64PhotoThumbnail(
                                        base64Data = photo.photoBase64,
                                        contentDescription = "Speedometer ${photo.phase} for ${photo.driverName}",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(120.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${photo.phase} • ${photo.vehicleNumber}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${photo.odometerKm} km",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Text(
                                        text = photo.driverName,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = formatTimestamp(photo.capturedAtEpochMs),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.4f, %.4f", photo.latitude, photo.longitude),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun QuickModuleChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    FilterChip(
        selected = false,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = label, modifier = Modifier.size(16.dp)) },
        modifier = Modifier.testTag("module_${label.lowercase().replace(" ", "_")}")
    )
}

@Composable
private fun DriverSummaryRow(
    driver: DriverProfile,
    onTrackClick: () -> Unit,
    onSalaryClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        shape = MaterialTheme.shapes.small
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(driver.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${driver.assignedVehicleNumber.ifBlank { "No Vehicle" }} • ${driver.mobile}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    label = if (driver.onDuty) "ON DUTY" else driver.status,
                    color = if (driver.onDuty) DutyEmerald600 else FleetAmber600
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onTrackClick,
                    enabled = driver.driverUid.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Live GPS")
                }
                Button(
                    onClick = onSalaryClick,
                    enabled = driver.driverUid.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Salary & Pay")
                }
            }
        }
    }
}

@Composable
fun LiveGpsMapScreen(viewModel: FleetViewModel) {
    val context = LocalContext.current
    val driversState by viewModel.allDrivers.collectAsStateWithLifecycle()
    val gpsState by viewModel.gpsLocations.collectAsStateWithLifecycle()
    val selectedDriverUid by viewModel.selectedDriverFilterUid.collectAsStateWithLifecycle()

    val drivers = (driversState as? UiState.Success)?.data ?: emptyList()
    val points = (gpsState as? UiState.Success)?.data ?: emptyList()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionCard(
                title = "Live GPS Tracking Map",
                subtitle = "Real FusedLocationProvider telemetry • Pinch to zoom, drag to pan"
            ) {
                if (drivers.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedDriverUid == null,
                            onClick = { viewModel.selectDriverFilter(null) },
                            label = { Text("All Vehicles") }
                        )
                        drivers.filter { it.driverUid.isNotBlank() }.forEach { drv ->
                            FilterChip(
                                selected = selectedDriverUid == drv.driverUid,
                                onClick = { viewModel.selectDriverFilter(drv.driverUid) },
                                label = { Text(drv.fullName) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                LiveGpsTelemetryCanvas(
                    points = points,
                    drivers = drivers,
                    selectedDriverUid = selectedDriverUid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                )
            }
        }

        item {
            SectionCard(title = "Latest Driver Coordinates", subtitle = "Updated automatically while drivers are ON DUTY") {
                val relevantDrivers = drivers.filter {
                    (selectedDriverUid == null || it.driverUid == selectedDriverUid) &&
                        (it.lastLatitude != 0.0 || it.lastLongitude != 0.0)
                }
                if (relevantDrivers.isEmpty()) {
                    EmptyStateCard(
                        title = "No live GPS fixes yet",
                        tip = "Coordinates appear here as soon as a driver starts duty with GPS enabled.",
                        icon = Icons.Filled.GpsFixed
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        relevantDrivers.forEach { drv ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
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
                                        Text("${drv.fullName} • ${drv.assignedVehicleNumber}", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = String.format(Locale.US, "Lat %.5f, Lng %.5f", drv.lastLatitude, drv.lastLongitude),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "Last fix: ${formatTimeOnly(drv.lastLocationAtEpochMs)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    OutlinedButton(onClick = {
                                        val uri = Uri.parse("geo:${drv.lastLatitude},${drv.lastLongitude}?q=${drv.lastLatitude},${drv.lastLongitude}(${Uri.encode(drv.fullName)})")
                                        val intent = Intent(Intent.ACTION_VIEW, uri)
                                        runCatching { context.startActivity(intent) }
                                    }) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open in Maps", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Maps")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (points.isNotEmpty()) {
            item {
                SectionCard(title = "Trip Location History", subtitle = "Latest ${points.take(15).size} GPS breadcrumbs") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        points.filter { selectedDriverUid == null || it.driverUid == selectedDriverUid }
                            .take(15)
                            .forEach { pt ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${pt.driverName} (${pt.vehicleNumber})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        Text(
                                            text = String.format(Locale.US, "%.5f, %.5f • ±%.0fm", pt.latitude, pt.longitude, pt.accuracyMeters),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = String.format(Locale.US, "%.1f km/h", pt.speedKmh),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = JetBrainsMonoFamily
                                        )
                                        Text(formatTimeOnly(pt.recordedAtEpochMs), style = MaterialTheme.typography.bodySmall)
                                    }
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
fun SalaryManagementScreen(viewModel: FleetViewModel) {
    val sessionInit by viewModel.sessionInit.collectAsStateWithLifecycle()
    val driversState by viewModel.allDrivers.collectAsStateWithLifecycle()
    val configsState by viewModel.salaryConfigs.collectAsStateWithLifecycle()
    val sessionsState by viewModel.dutySessions.collectAsStateWithLifecycle()
    val paymentsState by viewModel.payments.collectAsStateWithLifecycle()
    val advancesState by viewModel.advances.collectAsStateWithLifecycle()
    val selectedDriverFilter by viewModel.selectedDriverFilterUid.collectAsStateWithLifecycle()

    val isAdmin = sessionInit.isAdmin
    val drivers = (driversState as? UiState.Success)?.data ?: emptyList()
    val configs = (configsState as? UiState.Success)?.data ?: emptyList()
    val sessions = (sessionsState as? UiState.Success)?.data ?: emptyList()
    val payments = (paymentsState as? UiState.Success)?.data ?: emptyList()
    val advances = (advancesState as? UiState.Success)?.data ?: emptyList()

    val activeDriver = drivers.firstOrNull { it.driverUid == selectedDriverFilter }
        ?: drivers.firstOrNull { it.driverUid.isNotBlank() }

    val existingConfig = configs.firstOrNull { it.driverUid == activeDriver?.driverUid }

    var fixedHoursText by remember(activeDriver?.driverUid, existingConfig) {
        mutableStateOf((existingConfig?.fixedDutyHours ?: 10.0).toString())
    }
    var fixedAmountText by remember(activeDriver?.driverUid, existingConfig) {
        mutableStateOf((existingConfig?.fixedDutyAmount ?: 700.0).toString())
    }
    var foodEnabled by remember(activeDriver?.driverUid, existingConfig) {
        mutableStateOf(existingConfig?.foodAllowanceEnabled ?: true)
    }
    var foodAmountText by remember(activeDriver?.driverUid, existingConfig) {
        mutableStateOf((existingConfig?.foodAllowanceAmount ?: 100.0).toString())
    }
    var overtimeEnabled by remember(activeDriver?.driverUid, existingConfig) {
        mutableStateOf(existingConfig?.overtimeEnabled ?: true)
    }
    var overtimeRateText by remember(activeDriver?.driverUid, existingConfig) {
        mutableStateOf((existingConfig?.overtimeRatePerHour ?: 70.0).toString())
    }
    var halfHourOt by remember(activeDriver?.driverUid, existingConfig) {
        mutableStateOf(existingConfig?.halfHourOvertimeEnabled ?: true)
    }

    var advanceAmountText by remember { mutableStateOf("") }
    var advanceReasonText by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.UPI) }
    var paymentRefText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (isAdmin && drivers.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    drivers.filter { it.driverUid.isNotBlank() }.forEach { drv ->
                        FilterChip(
                            selected = activeDriver?.driverUid == drv.driverUid,
                            onClick = { viewModel.selectDriverFilter(drv.driverUid) },
                            label = { Text(drv.fullName) }
                        )
                    }
                }
            }
        }

        if (isAdmin && activeDriver != null) {
            item {
                SectionCard(
                    title = "Salary Rules • ${activeDriver.fullName}",
                    subtitle = "Configure fixed hours, base pay, food allowance, and overtime"
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = fixedHoursText,
                            onValueChange = { fixedHoursText = it },
                            label = { Text("Fixed Duty (Hrs)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = fixedAmountText,
                            onValueChange = { fixedAmountText = it },
                            label = { Text("Fixed Pay (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Food Allowance", style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = foodEnabled, onCheckedChange = { foodEnabled = it })
                    }
                    if (foodEnabled) {
                        OutlinedTextField(
                            value = foodAmountText,
                            onValueChange = { foodAmountText = it },
                            label = { Text("Food Allowance (₹/duty)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Enable Overtime", style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = overtimeEnabled, onCheckedChange = { overtimeEnabled = it })
                    }
                    if (overtimeEnabled) {
                        OutlinedTextField(
                            value = overtimeRateText,
                            onValueChange = { overtimeRateText = it },
                            label = { Text("Overtime Rate (₹/hour)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Allow Half-Hour Overtime (0.5h steps)", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = halfHourOt, onCheckedChange = { halfHourOt = it })
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            val cfg = SalaryConfiguration(
                                driverUid = activeDriver.driverUid,
                                driverName = activeDriver.fullName,
                                fixedDutyHours = fixedHoursText.toDoubleOrNull() ?: 10.0,
                                fixedDutyAmount = fixedAmountText.toDoubleOrNull() ?: 700.0,
                                foodAllowanceEnabled = foodEnabled,
                                foodAllowanceAmount = foodAmountText.toDoubleOrNull() ?: 100.0,
                                overtimeEnabled = overtimeEnabled,
                                overtimeRatePerHour = overtimeRateText.toDoubleOrNull() ?: 70.0,
                                halfHourOvertimeEnabled = halfHourOt,
                                otherEarningsDefault = existingConfig?.otherEarningsDefault ?: 0.0
                            )
                            viewModel.saveSalaryConfig(cfg)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_salary_config_button")
                    ) {
                        Text("Save Salary Configuration")
                    }
                }
            }
        }

        // Completed Sessions Ready for Settlement
        item {
            val targetUid = activeDriver?.driverUid ?: viewModel.currentUserId
            val targetSessions = sessions.filter { it.driverUid == targetUid && it.status == "COMPLETED" }
            val paidSessionIds = payments.map { it.sessionId }.toSet()

            SectionCard(
                title = "Duty Pay Breakdown & Settlement",
                subtitle = if (isAdmin) "Idempotent one-tap payouts (prevents duplicate payment)" else "Your itemized duty payouts"
            ) {
                if (isAdmin) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaymentMethod.entries.forEach { method ->
                            FilterChip(
                                selected = paymentMethod == method,
                                onClick = { paymentMethod = method },
                                label = { Text(method.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = paymentRefText,
                        onValueChange = { paymentRefText = it },
                        label = { Text("UPI / Receipt Reference (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (targetSessions.isEmpty()) {
                    EmptyStateCard("No completed duties", "Completed duty shifts will appear here with full pay breakdowns.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        targetSessions.take(10).forEach { sess ->
                            val alreadyPaid = sess.id in paidSessionIds
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                )
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${sess.dateKey} • ${sess.vehicleNumber}", fontWeight = FontWeight.Bold)
                                        StatusPill(
                                            label = if (alreadyPaid) "PAID" else "UNPAID",
                                            color = if (alreadyPaid) DutyEmerald600 else FleetAmber600
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Hours: ${sess.actualDutyHours}h (OT ${sess.overtimeHours}h) • Dist: ${sess.totalKilometers} km",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = "Base ${formatInr(sess.fixedAmount)} + Food ${formatInr(sess.foodAllowance)} + OT ${formatInr(sess.overtimeAmount)} = Net ${formatInr(sess.netPayable)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (isAdmin && !alreadyPaid) {
                                        Spacer(Modifier.height(8.dp))
                                        Button(
                                            onClick = {
                                                viewModel.processPayment(
                                                    driverUid = sess.driverUid,
                                                    driverName = sess.driverName,
                                                    monthKey = sess.monthKey,
                                                    sessionId = sess.id,
                                                    baseAmount = sess.fixedAmount,
                                                    foodAllowance = sess.foodAllowance,
                                                    overtimeAmount = sess.overtimeAmount,
                                                    otherEarnings = sess.otherEarnings,
                                                    advanceDeducted = sess.advanceDeduction,
                                                    paymentMethod = paymentMethod,
                                                    referenceNumber = paymentRefText
                                                )
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("pay_session_${sess.id}")
                                        ) {
                                            Icon(Icons.Filled.CheckCircle, contentDescription = "Pay", modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Mark Paid ${formatInr(sess.netPayable)}")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Advances Section
        item {
            val targetDriver = activeDriver
            SectionCard(
                title = "Advances & Deductions",
                subtitle = if (isAdmin) "Issue or approve driver salary advances" else "Request a salary advance"
            ) {
                if (targetDriver != null && targetDriver.driverUid.isNotBlank()) {
                    OutlinedTextField(
                        value = advanceAmountText,
                        onValueChange = { advanceAmountText = it },
                        label = { Text("Advance Amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = advanceReasonText,
                        onValueChange = { advanceReasonText = it },
                        label = { Text("Reason (e.g., Fuel, Personal Advance)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val amt = advanceAmountText.toDoubleOrNull() ?: 0.0
                            viewModel.createAdvance(
                                driverUid = targetDriver.driverUid,
                                driverName = targetDriver.fullName,
                                amount = amt,
                                reason = advanceReasonText,
                                monthKey = com.example.data.FleetRepository.monthKeyFor(),
                                asAdmin = isAdmin,
                                onSuccess = {
                                    advanceAmountText = ""
                                    advanceReasonText = ""
                                }
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("submit_advance_button")
                    ) {
                        Text(if (isAdmin) "Issue Approved Advance" else "Request Advance")
                    }
                }
                Spacer(Modifier.height(12.dp))
                advances.take(8).forEach { adv ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${adv.driverName} • ${formatInr(adv.amount)}", fontWeight = FontWeight.SemiBold)
                            Text("${adv.reason} (${adv.monthKey})", style = MaterialTheme.typography.bodySmall)
                        }
                        if (isAdmin && adv.status == "PENDING") {
                            OutlinedButton(onClick = { viewModel.updateAdvanceStatus(adv.id, "APPROVED") }) {
                                Text("Approve")
                            }
                        } else {
                            StatusPill(
                                label = adv.status,
                                color = if (adv.status == "APPROVED") DutyEmerald600 else FleetAmber600
                            )
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
fun OvertimeCalculatorScreen(viewModel: FleetViewModel) {
    val sessionInit by viewModel.sessionInit.collectAsStateWithLifecycle()
    val driversState by viewModel.allDrivers.collectAsStateWithLifecycle()
    val drivers = (driversState as? UiState.Success)?.data ?: emptyList()

    var fixedHours by remember { mutableStateOf("10") }
    var fixedAmount by remember { mutableStateOf("700") }
    var foodEnabled by remember { mutableStateOf(true) }
    var foodAmount by remember { mutableStateOf("100") }
    var otEnabled by remember { mutableStateOf(true) }
    var otRate by remember { mutableStateOf("70") }
    var halfHourOt by remember { mutableStateOf(true) }
    var actualHours by remember { mutableStateOf("12") }
    var otherEarnings by remember { mutableStateOf("0") }
    var advanceDed by remember { mutableStateOf("0") }

    val config = SalaryConfiguration(
        driverUid = "calc",
        driverName = "Preview",
        fixedDutyHours = fixedHours.toDoubleOrNull() ?: 10.0,
        fixedDutyAmount = fixedAmount.toDoubleOrNull() ?: 700.0,
        foodAllowanceEnabled = foodEnabled,
        foodAllowanceAmount = foodAmount.toDoubleOrNull() ?: 100.0,
        overtimeEnabled = otEnabled,
        overtimeRatePerHour = otRate.toDoubleOrNull() ?: 70.0,
        halfHourOvertimeEnabled = halfHourOt
    )

    val breakdown = SalaryCalculatorEngine.calculateDutySalary(
        actualDutyHours = actualHours.toDoubleOrNull() ?: 12.0,
        config = config,
        otherEarnings = otherEarnings.toDoubleOrNull() ?: 0.0,
        advanceDeduction = advanceDed.toDoubleOrNull() ?: 0.0
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionCard(
                title = "Overtime & Salary Calculator",
                subtitle = "Live formula engine • Supports half-hour overtime & food rules"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = fixedHours,
                        onValueChange = { fixedHours = it },
                        label = { Text("Fixed Hrs") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fixedAmount,
                        onValueChange = { fixedAmount = it },
                        label = { Text("Fixed ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = actualHours,
                        onValueChange = { actualHours = it },
                        label = { Text("Actual Duty Hrs") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = otRate,
                        onValueChange = { otRate = it },
                        label = { Text("OT Rate ₹/hr") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = foodAmount,
                        onValueChange = { foodAmount = it },
                        label = { Text("Food ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = otherEarnings,
                        onValueChange = { otherEarnings = it },
                        label = { Text("Other ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = advanceDed,
                        onValueChange = { advanceDed = it },
                        label = { Text("Advance ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Include Food Allowance")
                    Switch(checked = foodEnabled, onCheckedChange = { foodEnabled = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable Overtime & Half-Hour Steps")
                    Switch(
                        checked = otEnabled && halfHourOt,
                        onCheckedChange = {
                            otEnabled = it
                            halfHourOt = it
                        }
                    )
                }
            }
        }

        item {
            SectionCard(title = "Calculated Pay Breakdown") {
                CalcRow("Fixed Duty (${breakdown.fixedDutyHours}h)", formatInr(breakdown.fixedAmount))
                CalcRow("Food Allowance", formatInr(breakdown.foodAllowance))
                CalcRow("Overtime (${breakdown.overtimeHours}h)", formatInr(breakdown.overtimeAmount))
                CalcRow("Other Earnings", formatInr(breakdown.otherEarnings))
                CalcRow("Advance Deduction", "-${formatInr(breakdown.advanceDeduction)}")
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                CalcRow("Net Payable", formatInr(breakdown.netPayable), bold = true)
            }
        }

        if (sessionInit.isAdmin && drivers.any { it.driverUid.isNotBlank() }) {
            item {
                SectionCard(title = "Apply Rates to Driver", subtitle = "Save these rules directly to a driver's salary profile") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        drivers.filter { it.driverUid.isNotBlank() }.forEach { drv ->
                            OutlinedButton(
                                onClick = {
                                    viewModel.saveSalaryConfig(
                                        config.copy(
                                            driverUid = drv.driverUid,
                                            driverName = drv.fullName
                                        )
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Apply to ${drv.fullName}")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FoodAllowanceSettingsScreen(viewModel: FleetViewModel) {
    val driversState by viewModel.allDrivers.collectAsStateWithLifecycle()
    val configsState by viewModel.salaryConfigs.collectAsStateWithLifecycle()
    val drivers = (driversState as? UiState.Success)?.data ?: emptyList()
    val configs = (configsState as? UiState.Success)?.data ?: emptyList()

    var defaultFoodAmount by remember { mutableStateOf("100") }
    var defaultFoodEnabled by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionCard(
                title = "Food Allowance Settings",
                subtitle = "Manage meal stipends per duty shift across the fleet"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable Fleet Food Allowance", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = defaultFoodEnabled, onCheckedChange = { defaultFoodEnabled = it })
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = defaultFoodAmount,
                    onValueChange = { defaultFoodAmount = it },
                    label = { Text("Default Allowance Amount (₹/duty)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            SectionCard(title = "Per-Driver Food Stipend") {
                val activeDrivers = drivers.filter { it.driverUid.isNotBlank() }
                if (activeDrivers.isEmpty()) {
                    EmptyStateCard("No active drivers", "Register a driver first to configure food allowances.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        activeDrivers.forEach { drv ->
                            val existing = configs.firstOrNull { it.driverUid == drv.driverUid }
                            val currentAmt = existing?.foodAllowanceAmount ?: 100.0
                            val currentEnabled = existing?.foodAllowanceEnabled ?: true
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(drv.fullName, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = if (currentEnabled) "${formatInr(currentAmt)} / duty" else "Disabled",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(onClick = {
                                    val updated = (existing ?: SalaryConfiguration(
                                        driverUid = drv.driverUid,
                                        driverName = drv.fullName
                                    )).copy(
                                        foodAllowanceEnabled = defaultFoodEnabled,
                                        foodAllowanceAmount = defaultFoodAmount.toDoubleOrNull() ?: 100.0
                                    )
                                    viewModel.saveSalaryConfig(updated)
                                }) {
                                    Text("Apply ₹${defaultFoodAmount.ifBlank { "100" }}")
                                }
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
private fun CalcRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            text = value,
            style = (if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
                .copy(fontFamily = JetBrainsMonoFamily),
            fontWeight = FontWeight.Bold,
            color = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
