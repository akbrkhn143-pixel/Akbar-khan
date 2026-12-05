package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FleetRepository
import com.example.domain.SalaryBreakdown
import com.example.domain.SalaryCalculatorEngine
import com.example.model.AdvanceRecord
import com.example.model.AttendanceRecord
import com.example.model.AuditLogEntry
import com.example.model.DriverProfile
import com.example.model.DutySession
import com.example.model.GpsLocationPoint
import com.example.model.MonthlyReport
import com.example.model.PaymentMethod
import com.example.model.PaymentRecord
import com.example.model.SalaryConfiguration
import com.example.model.SpeedometerPhoto
import com.example.model.UiState
import com.example.model.UserRole
import com.example.model.Vehicle
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AuthSessionInitState(
    val initialized: Boolean = false,
    val isAdmin: Boolean = false,
    val activeRole: UserRole = UserRole.DRIVER,
    val adminDeniedMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class FleetViewModel(
    private val repository: FleetRepository,
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String,
    private val requestedRole: UserRole
) : ViewModel() {

    private val _sessionInit = MutableStateFlow(AuthSessionInitState())
    val sessionInit: StateFlow<AuthSessionInitState> = _sessionInit.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _selectedDriverFilterUid = MutableStateFlow<String?>(null)
    val selectedDriverFilterUid: StateFlow<String?> = _selectedDriverFilterUid.asStateFlow()

    private val _selectedMonthKey = MutableStateFlow(FleetRepository.monthKeyFor())
    val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

    init {
        initializeSessionRole()
    }

    private fun initializeSessionRole() {
        viewModelScope.launch {
            val adminCheck = repository.resolveIsAdmin()
            val verifiedAdmin = adminCheck.getOrDefault(false)
            if (requestedRole == UserRole.ADMIN && !verifiedAdmin) {
                _sessionInit.value = AuthSessionInitState(
                    initialized = true,
                    isAdmin = false,
                    activeRole = UserRole.DRIVER,
                    adminDeniedMessage = "Account ($userEmail) is not authorized for Admin Portal. Signed in as Driver Portal instead."
                )
            } else {
                val active = if (requestedRole == UserRole.ADMIN && verifiedAdmin) UserRole.ADMIN else UserRole.DRIVER
                _sessionInit.value = AuthSessionInitState(
                    initialized = true,
                    isAdmin = verifiedAdmin,
                    activeRole = active,
                    adminDeniedMessage = null
                )
            }
            if (!verifiedAdmin || requestedRole == UserRole.DRIVER) {
                repository.claimPreRegisteredDriverIfMatching()
            }
        }
    }

    fun switchActiveRole(role: UserRole) {
        val current = _sessionInit.value
        if (role == UserRole.ADMIN && !current.isAdmin) {
            _snackbarMessage.value = "Admin Portal is restricted to Akbar Khan or authorized admins."
            return
        }
        _sessionInit.value = current.copy(activeRole = role, adminDeniedMessage = null)
    }

    fun selectDriverFilter(uid: String?) {
        _selectedDriverFilterUid.value = uid
    }

    fun setMonthKey(monthKey: String) {
        _selectedMonthKey.value = monthKey
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    private fun <T> Flow<T>.toUiStateFlow(tag: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $tag", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $tag"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val myDriverProfile: StateFlow<UiState<DriverProfile?>> =
        sessionInit.flatMapLatest { init ->
            if (!init.initialized) flowOf(null)
            else repository.observeMyDriverProfile(currentUserId)
        }.toUiStateFlow("driverProfile")

    val allDrivers: StateFlow<UiState<List<DriverProfile>>> =
        sessionInit.flatMapLatest { init ->
            if (!init.initialized) flowOf(emptyList())
            else if (init.isAdmin) repository.observeAllDrivers()
            else repository.observeMyDriverProfile(currentUserId).map { listOfNotNull(it) }
        }.toUiStateFlow("drivers")

    val vehicles: StateFlow<UiState<List<Vehicle>>> =
        sessionInit.flatMapLatest { init ->
            if (!init.initialized) flowOf(emptyList())
            else repository.observeVehicles(init.isAdmin)
        }.toUiStateFlow("vehicles")

    val salaryConfigs: StateFlow<UiState<List<SalaryConfiguration>>> =
        sessionInit.flatMapLatest { init ->
            if (!init.initialized) flowOf(emptyList())
            else repository.observeSalaryConfigs(init.isAdmin)
        }.toUiStateFlow("salaryConfigs")

    val dutySessions: StateFlow<UiState<List<DutySession>>> =
        sessionInit.flatMapLatest { init ->
            if (!init.initialized) flowOf(emptyList())
            else repository.observeDutySessions(init.isAdmin)
        }.toUiStateFlow("dutySessions")

    val attendance: StateFlow<UiState<List<AttendanceRecord>>> =
        sessionInit.flatMapLatest { init ->
            if (!init.initialized) flowOf(emptyList())
            else repository.observeAttendance(init.isAdmin)
        }.toUiStateFlow("attendance")

    val gpsLocations: StateFlow<UiState<List<GpsLocationPoint>>> =
        sessionInit.flatMapLatest { init ->
            if (!init.initialized) flowOf(emptyList())
            else repository.observeGpsLocations(init.isAdmin)
        }.toUiStateFlow("gpsLocations")

    val speedometerPhotos: StateFlow<UiState<List<SpeedometerPhoto>>> =
        sessionInit.flatMapLatest { init ->
            if (!init.initialized) flowOf(emptyList())
            else repository.observeSpeedometerPhotos(init.isAdmin)
        }.toUiStateFlow("speedometerPhotos")

    val payments: StateFlow<UiState<List<PaymentRecord>>> =
        sessionInit.flatMapLatest { init ->
            if (!init.initialized) flowOf(emptyList())
            else repository.observePayments(init.isAdmin)
        }.toUiStateFlow("payments")

    val advances: StateFlow<UiState<List<AdvanceRecord>>> =
        sessionInit.flatMapLatest { init ->
            if (!init.initialized) flowOf(emptyList())
            else repository.observeAdvances(init.isAdmin)
        }.toUiStateFlow("advances")

    val monthlyReports: StateFlow<UiState<List<MonthlyReport>>> =
        sessionInit.flatMapLatest { init ->
            if (!init.initialized) flowOf(emptyList())
            else repository.observeMonthlyReports(init.isAdmin)
        }.toUiStateFlow("monthlyReports")

    val auditLogs: StateFlow<UiState<List<AuditLogEntry>>> =
        sessionInit.flatMapLatest { init ->
            if (!init.initialized) flowOf(emptyList())
            else repository.observeAuditLogs(init.isAdmin)
        }.toUiStateFlow("auditLogs")

    // --- MUTATIONS ---

    fun registerDriver(
        fullName: String,
        mobile: String,
        email: String,
        licenseNumber: String,
        assignedVehicleNumber: String,
        asAdminRegistration: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.registerDriver(
                fullName = fullName,
                mobile = mobile,
                email = email,
                licenseNumber = licenseNumber,
                assignedVehicleNumber = assignedVehicleNumber,
                asAdminRegistration = asAdminRegistration
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarMessage.value = "Driver registered successfully."
                    onSuccess()
                },
                onFailure = {
                    _snackbarMessage.value = it.localizedMessage ?: "Failed to register driver."
                }
            )
        }
    }

    fun updateDriverProfile(
        driverDocId: String,
        fullName: String,
        mobile: String,
        licenseNumber: String,
        assignedVehicleNumber: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateDriverProfile(
                driverDocId = driverDocId,
                fullName = fullName,
                mobile = mobile,
                licenseNumber = licenseNumber,
                assignedVehicleNumber = assignedVehicleNumber
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarMessage.value = "Driver profile updated."
                    onSuccess()
                },
                onFailure = {
                    _snackbarMessage.value = it.localizedMessage ?: "Failed to update profile."
                }
            )
        }
    }

    fun updateDriverStatus(driverDocId: String, status: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateDriverStatusAdmin(driverDocId, status)
            _isBusy.value = false
            result.fold(
                onSuccess = { _snackbarMessage.value = "Driver status set to $status." },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Status update failed." }
            )
        }
    }

    fun saveVehicle(
        vehicleId: String?,
        vehicleNumber: String,
        model: String,
        fuelType: String,
        assignedDriverUid: String,
        assignedDriverName: String,
        currentOdometerKm: Double,
        status: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveVehicle(
                vehicleId = vehicleId,
                vehicleNumber = vehicleNumber,
                model = model,
                fuelType = fuelType,
                assignedDriverUid = assignedDriverUid,
                assignedDriverName = assignedDriverName,
                currentOdometerKm = currentOdometerKm,
                status = status
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarMessage.value = "Vehicle $vehicleNumber saved."
                    onSuccess()
                },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Vehicle save failed." }
            )
        }
    }

    fun saveSalaryConfig(config: SalaryConfiguration, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveSalaryConfiguration(config)
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarMessage.value = "Salary configuration saved for ${config.driverName}."
                    onSuccess()
                },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Failed to save salary config." }
            )
        }
    }

    fun startDuty(
        driver: DriverProfile,
        vehicleNumber: String,
        startOdometerKm: Double,
        latitude: Double,
        longitude: Double,
        startPhotoBase64: String?,
        salaryConfig: SalaryConfiguration?,
        notes: String,
        onStarted: (sessionId: String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.startDutySession(
                driver = driver,
                vehicleNumber = vehicleNumber,
                startOdometerKm = startOdometerKm,
                latitude = latitude,
                longitude = longitude,
                startPhotoBase64 = startPhotoBase64,
                salaryConfig = salaryConfig,
                notes = notes
            )
            _isBusy.value = false
            result.fold(
                onSuccess = { sessionId ->
                    _snackbarMessage.value = "Duty started • Live GPS tracking active."
                    onStarted(sessionId)
                },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Unable to start duty." }
            )
        }
    }

    fun endDuty(
        driver: DriverProfile,
        session: DutySession,
        endOdometerKm: Double,
        latitude: Double,
        longitude: Double,
        endPhotoBase64: String?,
        salaryConfig: SalaryConfiguration?,
        otherEarnings: Double,
        advanceDeduction: Double,
        manualHoursOverride: Double?,
        notes: String,
        onEnded: (SalaryBreakdown) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.endDutySession(
                driver = driver,
                session = session,
                endOdometerKm = endOdometerKm,
                latitude = latitude,
                longitude = longitude,
                endPhotoBase64 = endPhotoBase64,
                salaryConfig = salaryConfig,
                otherEarnings = otherEarnings,
                advanceDeduction = advanceDeduction,
                manualHoursOverride = manualHoursOverride,
                notes = notes
            )
            _isBusy.value = false
            result.fold(
                onSuccess = { breakdown ->
                    _snackbarMessage.value = "Off Duty completed • Net ₹${breakdown.netPayable}"
                    onEnded(breakdown)
                },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Unable to end duty." }
            )
        }
    }

    fun uploadStandaloneSpeedometerPhoto(
        driverUid: String,
        driverName: String,
        vehicleNumber: String,
        sessionId: String,
        phase: String,
        odometerKm: Double,
        latitude: Double,
        longitude: Double,
        photoBase64: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.uploadSpeedometerPhoto(
                driverUid = driverUid,
                driverName = driverName,
                vehicleNumber = vehicleNumber,
                sessionId = sessionId,
                phase = phase,
                odometerKm = odometerKm,
                latitude = latitude,
                longitude = longitude,
                photoBase64 = photoBase64
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarMessage.value = "Speedometer photo uploaded ($odometerKm km)."
                    onSuccess()
                },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Photo upload failed." }
            )
        }
    }

    fun processPayment(
        driverUid: String,
        driverName: String,
        monthKey: String,
        sessionId: String?,
        baseAmount: Double,
        foodAllowance: Double,
        overtimeAmount: Double,
        otherEarnings: Double,
        advanceDeducted: Double,
        paymentMethod: PaymentMethod,
        referenceNumber: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.processIdempotentPayment(
                driverUid = driverUid,
                driverName = driverName,
                monthKey = monthKey,
                sessionId = sessionId,
                baseAmount = baseAmount,
                foodAllowance = foodAllowance,
                overtimeAmount = overtimeAmount,
                otherEarnings = otherEarnings,
                advanceDeducted = advanceDeducted,
                paymentMethod = paymentMethod,
                referenceNumber = referenceNumber
            )
            _isBusy.value = false
            result.fold(
                onSuccess = { _snackbarMessage.value = "Payment recorded successfully." },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Payment failed." }
            )
        }
    }

    fun createAdvance(
        driverUid: String,
        driverName: String,
        amount: Double,
        reason: String,
        monthKey: String,
        asAdmin: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createAdvance(driverUid, driverName, amount, reason, monthKey, asAdmin)
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarMessage.value = if (asAdmin) "Advance of ₹$amount issued." else "Advance request submitted."
                    onSuccess()
                },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Advance failed." }
            )
        }
    }

    fun updateAdvanceStatus(advanceId: String, status: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateAdvanceStatusAdmin(advanceId, status)
            _isBusy.value = false
            result.fold(
                onSuccess = { _snackbarMessage.value = "Advance marked $status." },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Failed to update advance." }
            )
        }
    }

    fun generateAndSaveReport(
        driver: DriverProfile,
        monthKey: String,
        sessions: List<DutySession>,
        attendanceList: List<AttendanceRecord>,
        advancesList: List<AdvanceRecord>,
        paymentsList: List<PaymentRecord>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val report = SalaryCalculatorEngine.aggregateMonthlyReport(
                driverUid = driver.driverUid.ifBlank { driver.id },
                driverName = driver.fullName,
                monthKey = monthKey,
                sessions = sessions,
                attendance = attendanceList,
                advances = advancesList,
                payments = paymentsList,
                generatedByUid = currentUserId
            )
            val result = repository.generateAndSaveMonthlyReport(report)
            _isBusy.value = false
            result.fold(
                onSuccess = { _snackbarMessage.value = "Monthly report saved for ${driver.fullName} ($monthKey)." },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Failed to save monthly report." }
            )
        }
    }

    private companion object {
        const val TAG = "FleetViewModel"
    }
}
