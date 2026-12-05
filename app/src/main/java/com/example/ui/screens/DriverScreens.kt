package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.SalaryCalculatorEngine
import com.example.location.GpsFix
import com.example.location.LocationTracker
import com.example.location.LocationTrackingService
import com.example.model.DriverProfile
import com.example.model.SalaryConfiguration
import com.example.model.UiState
import com.example.ui.components.Base64PhotoThumbnail
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricCard
import com.example.ui.components.SectionCard
import com.example.ui.components.SpeedometerCameraCapturePanel
import com.example.ui.components.StatusPill
import com.example.ui.components.formatElapsed
import com.example.ui.components.formatInr
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.AlertCrimson600
import com.example.ui.theme.DutyEmerald600
import com.example.ui.theme.FleetAmber500
import com.example.ui.theme.FleetAmber600
import com.example.ui.theme.FleetNavy900
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.FleetViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun DriverDashboardScreen(
    viewModel: FleetViewModel,
    onNavigate: (String) -> Unit
) {
    val profileState by viewModel.myDriverProfile.collectAsStateWithLifecycle()
    val sessionsState by viewModel.dutySessions.collectAsStateWithLifecycle()
    val configsState by viewModel.salaryConfigs.collectAsStateWithLifecycle()
    val paymentsState by viewModel.payments.collectAsStateWithLifecycle()

    val driver = (profileState as? UiState.Success)?.data
    val sessions = (sessionsState as? UiState.Success)?.data ?: emptyList()
    val config = (configsState as? UiState.Success)?.data?.firstOrNull()
    val payments = (paymentsState as? UiState.Success)?.data ?: emptyList()

    val activeSession = sessions.firstOrNull { it.status == "ON_DUTY" }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(activeSession?.id) {
        while (activeSession != null) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (profileState is UiState.Success && driver == null) {
            item {
                SectionCard(
                    title = "Complete Driver Registration",
                    subtitle = "Register your driving license & vehicle to start duties"
                ) {
                    Text(
                        text = "Your Google account (${viewModel.userEmail}) is signed in, but your driver profile is not set up yet.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { onNavigate("driver_registration") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("complete_driver_registration_cta")
                    ) {
                        Text("Register Driver Profile Now")
                    }
                }
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(MaterialTheme.shapes.large)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_driver_duty_card),
                    contentDescription = "Driver Duty Card Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(FleetNavy900.copy(alpha = 0.25f), FleetNavy900.copy(alpha = 0.92f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = driver?.fullName ?: viewModel.userDisplayName.ifBlank { "Driver" },
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = driver?.assignedVehicleNumber?.ifBlank { "Assign vehicle" } ?: "Pending registration",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        StatusPill(
                            label = if (activeSession != null) "ON DUTY" else "OFF DUTY",
                            color = if (activeSession != null) DutyEmerald600 else FleetAmber500
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    if (activeSession != null) {
                        Text(
                            text = "Shift Timer: ${formatElapsed(activeSession.startTimeEpochMs, nowMs)} • Start Odo: ${activeSession.startOdometerKm} km",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = FleetAmber500
                        )
                    }
                }
            }
        }

        if (driver != null) {
            item {
                Button(
                    onClick = { onNavigate("duty_start_end") },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (activeSession != null) AlertCrimson600 else DutyEmerald600
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("duty_action_cta")
                ) {
                    Icon(
                        imageVector = if (activeSession != null) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                        contentDescription = "Duty Action"
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (activeSession != null) "GO OFF DUTY & END SHIFT" else "START DUTY SHIFT",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        item {
            val completedSessions = sessions.filter { it.status == "COMPLETED" }
            val monthKey = com.example.data.FleetRepository.monthKeyFor()
            val monthEarned = completedSessions.filter { it.monthKey == monthKey }.sumOf { it.netPayable }
            val monthKm = completedSessions.filter { it.monthKey == monthKey }.sumOf { it.totalKilometers }
            val paidTotal = payments.filter { it.status == "PAID" }.sumOf { it.netAmount }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard(
                        title = "Month Earnings",
                        value = formatInr(monthEarned),
                        subtitle = "${completedSessions.count { it.monthKey == monthKey }} duties",
                        icon = Icons.Filled.AccountBalanceWallet,
                        accentColor = DutyEmerald600,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        title = "Month Distance",
                        value = "${String.format(Locale.US, "%.1f", monthKm)} km",
                        subtitle = "Paid: ${formatInr(paidTotal)}",
                        icon = Icons.Filled.Speed,
                        accentColor = FleetAmber600,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            val effectiveCfg = config ?: SalaryConfiguration()
            SectionCard(
                title = "Your Salary Rate Card",
                subtitle = "Configured by Owner Akbar Khan"
            ) {
                Text(
                    text = "Fixed Duty: ${effectiveCfg.fixedDutyHours} hrs = ${formatInr(effectiveCfg.fixedDutyAmount)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Food Allowance: ${if (effectiveCfg.foodAllowanceEnabled) formatInr(effectiveCfg.foodAllowanceAmount) else "Disabled"} • Overtime: ${if (effectiveCfg.overtimeEnabled) "${formatInr(effectiveCfg.overtimeRatePerHour)}/hr" else "Disabled"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            SectionCard(title = "Driver Quick Actions") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { onNavigate("speedometer_camera") }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = "Speedometer", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Speedometer")
                    }
                    OutlinedButton(onClick = { onNavigate("live_gps_map") }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.GpsFixed, contentDescription = "Live GPS", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Live GPS")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { onNavigate("attendance_history") }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.EventAvailable, contentDescription = "Attendance", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Attendance")
                    }
                    OutlinedButton(onClick = { onNavigate("driver_profile") }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Badge, contentDescription = "Profile", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("My Profile")
                    }
                }
            }
        }
    }
}

@Composable
fun DutyStartEndScreen(
    viewModel: FleetViewModel,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val locationTracker = remember(context) { LocationTracker(context) }

    val profileState by viewModel.myDriverProfile.collectAsStateWithLifecycle()
    val sessionsState by viewModel.dutySessions.collectAsStateWithLifecycle()
    val configsState by viewModel.salaryConfigs.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val driver = (profileState as? UiState.Success)?.data
    val sessions = (sessionsState as? UiState.Success)?.data ?: emptyList()
    val config = (configsState as? UiState.Success)?.data?.firstOrNull()
    val activeSession = sessions.firstOrNull { it.status == "ON_DUTY" }

    var gpsFix by remember { mutableStateOf<GpsFix?>(null) }
    var gpsStatus by remember { mutableStateOf("Fetching GPS fix...") }
    var vehicleNumber by remember(driver?.assignedVehicleNumber) {
        mutableStateOf(driver?.assignedVehicleNumber ?: "")
    }
    var odometerText by remember(activeSession?.startOdometerKm) {
        mutableStateOf(
            if (activeSession != null) activeSession.startOdometerKm.toString() else ""
        )
    }
    var otherEarningsText by remember { mutableStateOf("0") }
    var advanceDedText by remember { mutableStateOf("0") }
    var manualHoursText by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }
    var capturedPhotoBase64 by remember { mutableStateOf<String?>(null) }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            scope.launch {
                val fix = locationTracker.getCurrentFix()
                gpsFix = fix
                gpsStatus = if (fix != null) {
                    String.format(Locale.US, "GPS Ready: %.5f, %.5f (±%.0fm)", fix.latitude, fix.longitude, fix.accuracyMeters)
                } else {
                    "GPS enabled — waiting for satellite fix. Ensure device Location is ON."
                }
            }
        } else {
            gpsStatus = "Location permission denied. Enable GPS permission for live tracking."
        }
    }

    LaunchedEffect(Unit) {
        if (locationTracker.hasLocationPermission()) {
            val fix = locationTracker.getCurrentFix()
            gpsFix = fix
            gpsStatus = if (fix != null) {
                String.format(Locale.US, "GPS Ready: %.5f, %.5f (±%.0fm)", fix.latitude, fix.longitude, fix.accuracyMeters)
            } else {
                "Waiting for GPS fix (turn ON Location Services)."
            }
        } else {
            val perms = buildList {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }.toTypedArray()
            permLauncher.launch(perms)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (driver == null) {
            item {
                EmptyStateCard(
                    title = "Driver profile required",
                    tip = "Register your driver profile before starting a duty shift."
                )
            }
            return@LazyColumn
        }

        item {
            SectionCard(
                title = if (activeSession == null) "Start Duty Shift" else "Off Duty & End Shift",
                subtitle = if (activeSession == null) "Capture starting speedometer & start live GPS" else "Capture ending speedometer, calculate pay & stop GPS"
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(gpsStatus, style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedButton(onClick = {
                            scope.launch {
                                val fix = locationTracker.getCurrentFix()
                                gpsFix = fix
                                gpsStatus = if (fix != null) {
                                    String.format(Locale.US, "GPS Updated: %.5f, %.5f", fix.latitude, fix.longitude)
                                } else {
                                    "Unable to acquire fix yet."
                                }
                            }
                        }) {
                            Text("Refresh GPS")
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))

                if (activeSession == null) {
                    OutlinedTextField(
                        value = vehicleNumber,
                        onValueChange = { vehicleNumber = it },
                        label = { Text("Vehicle Number (e.g., OD-02-AK-1430)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = odometerText,
                        onValueChange = { odometerText = it },
                        label = { Text("Starting Odometer Reading (km)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("start_odometer_input")
                    )
                } else {
                    Text(
                        text = "Active Vehicle: ${activeSession.vehicleNumber} • Start Odo: ${activeSession.startOdometerKm} km",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = odometerText,
                        onValueChange = { odometerText = it },
                        label = { Text("Ending Odometer Reading (km)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("end_odometer_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = manualHoursText,
                            onValueChange = { manualHoursText = it },
                            label = { Text("Actual Hrs (auto if blank)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = otherEarningsText,
                            onValueChange = { otherEarningsText = it },
                            label = { Text("Other ₹") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = advanceDedText,
                        onValueChange = { advanceDedText = it },
                        label = { Text("Advance Deduction (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Live Estimated Payout Preview
                    val previewHours = manualHoursText.toDoubleOrNull()
                        ?: SalaryCalculatorEngine.calculateDurationHours(
                            activeSession.startTimeEpochMs,
                            System.currentTimeMillis()
                        ).coerceAtLeast(0.1)
                    val previewConfig = config ?: SalaryConfiguration(
                        driverUid = driver.driverUid,
                        driverName = driver.fullName,
                        fixedDutyHours = activeSession.fixedDutyHours,
                        fixedDutyAmount = activeSession.fixedAmount
                    )
                    val preview = SalaryCalculatorEngine.calculateDutySalary(
                        actualDutyHours = previewHours,
                        config = previewConfig,
                        otherEarnings = otherEarningsText.toDoubleOrNull() ?: 0.0,
                        advanceDeduction = advanceDedText.toDoubleOrNull() ?: 0.0
                    )
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Estimated Pay (${preview.actualDutyHours}h, OT ${preview.overtimeHours}h): Base ${formatInr(preview.fixedAmount)} + Food ${formatInr(preview.foodAllowance)} + OT ${formatInr(preview.overtimeAmount)} = Net ${formatInr(preview.netPayable)}",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Trip / Duty Notes (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            SectionCard(
                title = "Speedometer Photo Verification",
                subtitle = "Take a live photo or select from gallery"
            ) {
                SpeedometerCameraCapturePanel(
                    capturedBase64 = capturedPhotoBase64,
                    onPhotoCaptured = { capturedPhotoBase64 = it }
                )
            }
        }

        item {
            if (activeSession == null) {
                Button(
                    enabled = !isBusy,
                    onClick = {
                        val startKm = odometerText.toDoubleOrNull()
                        if (startKm == null) {
                            viewModel.showMessage("Enter a valid starting odometer reading.")
                            return@Button
                        }
                        val lat = gpsFix?.latitude ?: 0.0
                        val lng = gpsFix?.longitude ?: 0.0
                        viewModel.startDuty(
                            driver = driver,
                            vehicleNumber = vehicleNumber,
                            startOdometerKm = startKm,
                            latitude = lat,
                            longitude = lng,
                            startPhotoBase64 = capturedPhotoBase64,
                            salaryConfig = config,
                            notes = notesText,
                            onStarted = { sessionId ->
                                if (locationTracker.hasLocationPermission()) {
                                    LocationTrackingService.start(
                                        context = context,
                                        driverDocId = driver.id.ifBlank { driver.driverUid },
                                        driverUid = driver.driverUid,
                                        driverName = driver.fullName,
                                        vehicleNumber = vehicleNumber.uppercase(Locale.US),
                                        sessionId = sessionId
                                    )
                                }
                                onDone()
                            }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DutyEmerald600),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("confirm_start_duty_button")
                ) {
                    Text("CONFIRM START DUTY", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Button(
                    enabled = !isBusy,
                    onClick = {
                        val endKm = odometerText.toDoubleOrNull()
                        if (endKm == null) {
                            viewModel.showMessage("Enter a valid ending odometer reading.")
                            return@Button
                        }
                        val lat = gpsFix?.latitude ?: 0.0
                        val lng = gpsFix?.longitude ?: 0.0
                        viewModel.endDuty(
                            driver = driver,
                            session = activeSession,
                            endOdometerKm = endKm,
                            latitude = lat,
                            longitude = lng,
                            endPhotoBase64 = capturedPhotoBase64,
                            salaryConfig = config,
                            otherEarnings = otherEarningsText.toDoubleOrNull() ?: 0.0,
                            advanceDeduction = advanceDedText.toDoubleOrNull() ?: 0.0,
                            manualHoursOverride = manualHoursText.toDoubleOrNull(),
                            notes = notesText,
                            onEnded = {
                                LocationTrackingService.stop(context)
                                onDone()
                            }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson600),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("confirm_end_duty_button")
                ) {
                    Text("OFF DUTY END & STOP GPS", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun DriverRegistrationScreen(
    viewModel: FleetViewModel,
    onDone: () -> Unit
) {
    val sessionInit by viewModel.sessionInit.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val isAdmin = sessionInit.isAdmin && sessionInit.activeRole == com.example.model.UserRole.ADMIN

    var fullName by remember { mutableStateOf(if (isAdmin) "" else viewModel.userDisplayName) }
    var mobile by remember { mutableStateOf("") }
    var email by remember { mutableStateOf(if (isAdmin) "" else viewModel.userEmail) }
    var licenseNumber by remember { mutableStateOf("") }
    var vehicleNumber by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionCard(
                title = if (isAdmin) "Register New Driver" else "Driver Registration",
                subtitle = if (isAdmin) "Admin creates driver profile (auto-links when driver signs in with Google)" else "Complete your driver onboarding profile"
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_full_name")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text("Mobile Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_mobile")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Google Account Email") },
                    enabled = isAdmin,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_email")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = licenseNumber,
                    onValueChange = { licenseNumber = it },
                    label = { Text("Driving License Number") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_license")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = vehicleNumber,
                    onValueChange = { vehicleNumber = it },
                    label = { Text("Assigned Vehicle Number (e.g., OD-02-AK-1430)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_vehicle")
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    enabled = !isBusy,
                    onClick = {
                        viewModel.registerDriver(
                            fullName = fullName,
                            mobile = mobile,
                            email = email,
                            licenseNumber = licenseNumber,
                            assignedVehicleNumber = vehicleNumber,
                            asAdminRegistration = isAdmin,
                            onSuccess = onDone
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("submit_driver_registration")
                ) {
                    Text(if (isAdmin) "Register Driver" else "Save My Driver Profile")
                }
            }
        }
    }
}

@Composable
fun DriverProfileScreen(
    viewModel: FleetViewModel,
    onNavigateRegistration: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profileState by viewModel.myDriverProfile.collectAsStateWithLifecycle()
    val driver = (profileState as? UiState.Success)?.data

    var fullName by remember(driver) { mutableStateOf(driver?.fullName ?: "") }
    var mobile by remember(driver) { mutableStateOf(driver?.mobile ?: "") }
    var license by remember(driver) { mutableStateOf(driver?.licenseNumber ?: "") }
    var vehicle by remember(driver) { mutableStateOf(driver?.assignedVehicleNumber ?: "") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (driver == null) {
            item {
                SectionCard(title = "Driver Profile Not Found") {
                    Text("Register your profile to access duty shifts and salary slips.")
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = onNavigateRegistration, modifier = Modifier.fillMaxWidth()) {
                        Text("Open Driver Registration")
                    }
                }
            }
        } else {
            item {
                SectionCard(
                    title = driver.fullName,
                    subtitle = "${driver.email} • Status: ${driver.status}",
                    trailing = {
                        StatusPill(
                            label = if (driver.onDuty) "ON DUTY" else "OFF DUTY",
                            color = if (driver.onDuty) DutyEmerald600 else FleetAmber600
                        )
                    }
                ) {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = mobile,
                        onValueChange = { mobile = it },
                        label = { Text("Mobile") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = license,
                        onValueChange = { license = it },
                        label = { Text("License Number") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = vehicle,
                        onValueChange = { vehicle = it },
                        label = { Text("Assigned Vehicle Number") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            viewModel.updateDriverProfile(
                                driverDocId = driver.id.ifBlank { driver.driverUid },
                                fullName = fullName,
                                mobile = mobile,
                                licenseNumber = license,
                                assignedVehicleNumber = vehicle
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Update Profile")
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = { signOutUser(credentialManager, scope) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("driver_profile_sign_out")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign Out")
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }
}

@Composable
fun SpeedometerCameraScreen(viewModel: FleetViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val locationTracker = remember(context) { LocationTracker(context) }

    val profileState by viewModel.myDriverProfile.collectAsStateWithLifecycle()
    val photosState by viewModel.speedometerPhotos.collectAsStateWithLifecycle()
    val sessionsState by viewModel.dutySessions.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val driver = (profileState as? UiState.Success)?.data
    val photos = (photosState as? UiState.Success)?.data ?: emptyList()
    val activeSession = ((sessionsState as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.status == "ON_DUTY" }

    var phase by remember { mutableStateOf("START") }
    var vehicleNumber by remember(driver?.assignedVehicleNumber) { mutableStateOf(driver?.assignedVehicleNumber ?: "") }
    var odometerText by remember { mutableStateOf("") }
    var capturedBase64 by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionCard(
                title = "Speedometer Camera & Upload",
                subtitle = "Tag odometer readings with timestamp, vehicle number & GPS fix"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.FilterChip(
                        selected = phase == "START",
                        onClick = { phase = "START" },
                        label = { Text("START") }
                    )
                    androidx.compose.material3.FilterChip(
                        selected = phase == "END",
                        onClick = { phase = "END" },
                        label = { Text("END") }
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = vehicleNumber,
                    onValueChange = { vehicleNumber = it },
                    label = { Text("Vehicle Number") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = odometerText,
                    onValueChange = { odometerText = it },
                    label = { Text("Odometer Reading (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                SpeedometerCameraCapturePanel(
                    capturedBase64 = capturedBase64,
                    onPhotoCaptured = { capturedBase64 = it }
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    enabled = !isBusy && !capturedBase64.isNullOrBlank(),
                    onClick = {
                        val km = odometerText.toDoubleOrNull()
                        if (km == null) {
                            viewModel.showMessage("Enter a valid odometer km reading.")
                            return@Button
                        }
                        scope.launch {
                            val fix = locationTracker.getCurrentFix()
                            viewModel.uploadStandaloneSpeedometerPhoto(
                                driverUid = driver?.driverUid ?: viewModel.currentUserId,
                                driverName = driver?.fullName ?: viewModel.userDisplayName.ifBlank { "Driver" },
                                vehicleNumber = vehicleNumber.ifBlank { "FLEET-01" },
                                sessionId = activeSession?.id ?: "manual_${System.currentTimeMillis()}",
                                phase = phase,
                                odometerKm = km,
                                latitude = fix?.latitude ?: 0.0,
                                longitude = fix?.longitude ?: 0.0,
                                photoBase64 = capturedBase64!!,
                                onSuccess = {
                                    capturedBase64 = null
                                    odometerText = ""
                                }
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upload_speedometer_photo_button")
                ) {
                    Text("Upload Speedometer Photo")
                }
            }
        }

        item {
            SectionCard(title = "Uploaded Speedometer Records", subtitle = "${photos.size} saved photos") {
                if (photos.isEmpty()) {
                    EmptyStateCard("No speedometer uploads yet", "Captured photos are stored permanently in Firestore.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        photos.take(12).forEach { photo ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Base64PhotoThumbnail(
                                        base64Data = photo.photoBase64,
                                        contentDescription = "Odometer ${photo.odometerKm}",
                                        modifier = Modifier.size(72.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${photo.phase} • ${photo.vehicleNumber}", fontWeight = FontWeight.Bold)
                                        Text("${photo.odometerKm} km • ${photo.driverName}", style = MaterialTheme.typography.bodySmall)
                                        Text(formatTimestamp(photo.capturedAtEpochMs), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
