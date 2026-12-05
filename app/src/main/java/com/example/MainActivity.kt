package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.FleetRepository
import com.example.model.UserRole
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AttendanceHistoryScreen
import com.example.ui.screens.AuthPortalScreen
import com.example.ui.screens.DriverDashboardScreen
import com.example.ui.screens.DriverProfileScreen
import com.example.ui.screens.DriverRegistrationScreen
import com.example.ui.screens.DutyStartEndScreen
import com.example.ui.screens.FoodAllowanceSettingsScreen
import com.example.ui.screens.KilometerTrackingScreen
import com.example.ui.screens.LiveGpsMapScreen
import com.example.ui.screens.MonthlyReportsScreen
import com.example.ui.screens.OvertimeCalculatorScreen
import com.example.ui.screens.SalaryManagementScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpeedometerCameraScreen
import com.example.ui.theme.AkbarDriverProTheme
import com.example.ui.viewmodel.FleetViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AkbarDriverProTheme {
                AppNavigation()
            }
        }
    }
}

private data class NavTabItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun AppNavigation() {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    var selectedPortalRole by rememberSaveable { mutableStateOf(UserRole.ADMIN) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthPortalScreen(
            selectedPortalRole = selectedPortalRole,
            onSelectPortalRole = { selectedPortalRole = it },
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedShell(
                user = user,
                requestedRole = selectedPortalRole
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShell(
    user: FirebaseUser,
    requestedRole: UserRole
) {
    val uid = user.uid
    val fleetViewModel: FleetViewModel = viewModel(
        key = "${uid}_${requestedRole.name}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val repository = FleetRepository(app.applicationContext)
                FleetViewModel(
                    repository = repository,
                    currentUserId = uid,
                    userEmail = user.email ?: "",
                    userDisplayName = user.displayName ?: "",
                    requestedRole = requestedRole
                )
            }
        }
    )

    val sessionInit by fleetViewModel.sessionInit.collectAsStateWithLifecycle()
    val snackbarMsg by fleetViewModel.snackbarMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMsg) {
        snackbarMsg?.let {
            snackbarHostState.showSnackbar(it)
            fleetViewModel.clearSnackbar()
        }
    }

    LaunchedEffect(sessionInit.adminDeniedMessage) {
        sessionInit.adminDeniedMessage?.let {
            snackbarHostState.showSnackbar(it)
        }
    }

    if (!sessionInit.initialized) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "home_dashboard"

    val primaryTabs = remember(sessionInit.activeRole) {
        if (sessionInit.activeRole == UserRole.ADMIN) {
            listOf(
                NavTabItem("home_dashboard", "Dashboard", Icons.Filled.Dashboard),
                NavTabItem("live_gps_map", "Live Map", Icons.Filled.GpsFixed),
                NavTabItem("salary_management", "Salary", Icons.Filled.AccountBalanceWallet),
                NavTabItem("monthly_reports", "Reports", Icons.Filled.Assessment),
                NavTabItem("settings", "Settings", Icons.Filled.Settings)
            )
        } else {
            listOf(
                NavTabItem("home_dashboard", "Dashboard", Icons.Filled.DirectionsCar),
                NavTabItem("duty_start_end", "Duty", Icons.Filled.PlayCircle),
                NavTabItem("speedometer_camera", "Odometer", Icons.Filled.CameraAlt),
                NavTabItem("attendance_history", "History", Icons.Filled.EventAvailable),
                NavTabItem("settings", "Settings", Icons.Filled.Settings)
            )
        }
    }

    val primaryRoutes = remember(primaryTabs) { primaryTabs.map { it.route }.toSet() }
    val showBack = currentRoute !in primaryRoutes

    val screenTitle = when (currentRoute) {
        "home_dashboard" -> if (sessionInit.activeRole == UserRole.ADMIN) "Admin Dashboard" else "Driver Dashboard"
        "admin_dashboard" -> "Admin Dashboard"
        "driver_dashboard" -> "Driver Dashboard"
        "driver_registration" -> "Driver Registration"
        "driver_profile" -> "Driver Profile"
        "duty_start_end" -> "Duty Start & End"
        "speedometer_camera" -> "Speedometer Camera"
        "live_gps_map" -> "Live GPS Map"
        "salary_management" -> "Salary Management"
        "overtime_calculator" -> "Overtime Calculator"
        "food_allowance_settings" -> "Food Allowance"
        "kilometer_tracking" -> "Kilometer Tracking"
        "attendance_history" -> "Attendance History"
        "monthly_reports" -> "Monthly Reports"
        "settings" -> "Settings"
        else -> "Akbar Driver Pro"
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            launchSingleTop = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = screenTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Akbar Driver Pro • ${sessionInit.activeRole.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        if (showBack) {
                            IconButton(
                                onClick = { navController.popBackStack() },
                                modifier = Modifier.testTag("top_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        primaryTabs.forEach { tab ->
                            NavigationBarItem(
                                selected = currentRoute == tab.route,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo("home_dashboard") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        Spacer(modifier = Modifier.weight(0.1f))
                        primaryTabs.forEach { tab ->
                            NavigationRailItem(
                                selected = currentRoute == tab.route,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo("home_dashboard") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 960.dp)
                            .fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = "home_dashboard"
                        ) {
                            composable("home_dashboard") {
                                if (sessionInit.activeRole == UserRole.ADMIN && sessionInit.isAdmin) {
                                    AdminDashboardScreen(
                                        viewModel = fleetViewModel,
                                        onNavigate = ::navigateTo
                                    )
                                } else {
                                    DriverDashboardScreen(
                                        viewModel = fleetViewModel,
                                        onNavigate = ::navigateTo
                                    )
                                }
                            }
                            composable("admin_dashboard") {
                                AdminDashboardScreen(viewModel = fleetViewModel, onNavigate = ::navigateTo)
                            }
                            composable("driver_dashboard") {
                                DriverDashboardScreen(viewModel = fleetViewModel, onNavigate = ::navigateTo)
                            }
                            composable("driver_registration") {
                                DriverRegistrationScreen(
                                    viewModel = fleetViewModel,
                                    onDone = { navController.popBackStack() }
                                )
                            }
                            composable("driver_profile") {
                                DriverProfileScreen(
                                    viewModel = fleetViewModel,
                                    onNavigateRegistration = { navigateTo("driver_registration") }
                                )
                            }
                            composable("duty_start_end") {
                                DutyStartEndScreen(
                                    viewModel = fleetViewModel,
                                    onDone = { navController.popBackStack() }
                                )
                            }
                            composable("speedometer_camera") {
                                SpeedometerCameraScreen(viewModel = fleetViewModel)
                            }
                            composable("live_gps_map") {
                                LiveGpsMapScreen(viewModel = fleetViewModel)
                            }
                            composable("salary_management") {
                                SalaryManagementScreen(viewModel = fleetViewModel)
                            }
                            composable("overtime_calculator") {
                                OvertimeCalculatorScreen(viewModel = fleetViewModel)
                            }
                            composable("food_allowance_settings") {
                                FoodAllowanceSettingsScreen(viewModel = fleetViewModel)
                            }
                            composable("kilometer_tracking") {
                                KilometerTrackingScreen(viewModel = fleetViewModel)
                            }
                            composable("attendance_history") {
                                AttendanceHistoryScreen(viewModel = fleetViewModel)
                            }
                            composable("monthly_reports") {
                                MonthlyReportsScreen(viewModel = fleetViewModel)
                            }
                            composable("settings") {
                                SettingsScreen(
                                    viewModel = fleetViewModel,
                                    onNavigate = ::navigateTo
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
