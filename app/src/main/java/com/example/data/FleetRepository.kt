package com.example.data

import android.content.Context
import com.example.R
import com.example.domain.DomainValidators
import com.example.domain.SalaryBreakdown
import com.example.domain.SalaryCalculatorEngine
import com.example.model.AdminProfile
import com.example.model.AdvanceRecord
import com.example.model.AttendanceRecord
import com.example.model.AuditLogEntry
import com.example.model.DriverProfile
import com.example.model.DutySession
import com.example.model.GpsLocationPoint
import com.example.model.MonthlyReport
import com.example.model.OwnerConstants
import com.example.model.PaymentMethod
import com.example.model.PaymentRecord
import com.example.model.SalaryConfiguration
import com.example.model.SpeedometerPhoto
import com.example.model.Vehicle
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class FleetRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        createConfiguredFirestore(context.applicationContext)
    )

    companion object {
        fun createConfiguredFirestore(context: Context): FirebaseFirestore {
            val databaseId = context.getString(R.string.firestore_database_id)
            val firestore = FirebaseFirestore.getInstance(databaseId)
            try {
                val settings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(
                        PersistentCacheSettings.newBuilder()
                            .setSizeBytes(50L * 1024L * 1024L)
                            .build()
                    )
                    .build()
                firestore.firestoreSettings = settings
            } catch (_: IllegalStateException) {
                // Settings already applied on this Firestore instance
            }
            return firestore
        }

        fun dateKeyFor(epochMs: Long = System.currentTimeMillis()): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochMs))

        fun monthKeyFor(epochMs: Long = System.currentTimeMillis()): String =
            SimpleDateFormat("yyyy-MM", Locale.US).format(Date(epochMs))
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private inline fun <T> observeQuery(
        path: String,
        crossinline queryProvider: (uid: String) -> com.google.firebase.firestore.Query,
        crossinline mapper: (com.google.firebase.firestore.QuerySnapshot) -> List<T>
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        emitAll(
            queryProvider(uid)
                .snapshots()
                .map { snapshot -> mapper(snapshot) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- ADMIN ROLE & BOOTSTRAP ---

    suspend fun resolveIsAdmin(): Result<Boolean> = try {
        val user = auth.currentUser ?: return Result.success(false)
        val email = user.email?.trim()?.lowercase(Locale.US) ?: ""
        if (email == OwnerConstants.OWNER_EMAIL.lowercase(Locale.US) && user.isEmailVerified) {
            ensureOwnerAdminDocument(user.uid, email)
            Result.success(true)
        } else {
            val adminSnap = db.collection("admins").document(user.uid).get().await()
            Result.success(adminSnap.exists())
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "admins/${auth.currentUser?.uid}")
        Result.failure(e)
    }

    private suspend fun ensureOwnerAdminDocument(uid: String, email: String) {
        val docRef = db.collection("admins").document(uid)
        val existing = docRef.get().await()
        if (!existing.exists()) {
            val payload = mapOf(
                "uid" to uid,
                "name" to OwnerConstants.OWNER_NAME,
                "age" to OwnerConstants.OWNER_AGE,
                "mobile" to OwnerConstants.OWNER_MOBILE,
                "email" to email,
                "role" to "OWNER",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
        }
    }

    fun observeAdmins(): Flow<List<AdminProfile>> = observeQuery(
        path = "admins",
        queryProvider = { db.collection("admins") },
        mapper = { it.toObjects(AdminProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    )

    // --- DRIVER REGISTRATION, CLAIM & PROFILE ---

    fun observeAllDrivers(): Flow<List<DriverProfile>> = observeQuery(
        path = "drivers",
        queryProvider = { db.collection("drivers") },
        mapper = {
            it.toObjects(DriverProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedBy { d -> d.fullName.lowercase(Locale.US) }
        }
    )

    fun observeMyDriverProfile(uid: String): Flow<DriverProfile?> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid) { "Signed-in user changed; refusing cross-user read." }
        emitAll(
            db.collection("drivers")
                .whereEqualTo("driverUid", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DriverProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .firstOrNull()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, "drivers")
                    }
                    throw error
                }
        )
    }

    /**
     * Checks if Admin pre-registered a driver record matching the signed-in user's verified Google email
     * and links it to their Firebase UID.
     */
    suspend fun claimPreRegisteredDriverIfMatching(): Result<DriverProfile?> = try {
        val user = auth.currentUser ?: error("Not signed in")
        val uid = user.uid
        val byUid = db.collection("drivers").whereEqualTo("driverUid", uid).get().await()
        val existingByUid = byUid.toObjects(DriverProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).firstOrNull()
        if (existingByUid != null) {
            return Result.success(existingByUid)
        }
        val email = user.email?.trim() ?: ""
        if (email.isNotBlank() && user.isEmailVerified) {
            val byEmail = db.collection("drivers").whereEqualTo("email", email).get().await()
            val pendingDoc = byEmail.documents.firstOrNull { (it.getString("driverUid") ?: "").isBlank() }
            if (pendingDoc != null) {
                pendingDoc.reference.update(
                    mapOf(
                        "driverUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                val updated = pendingDoc.reference.get().await()
                    .toObject(DriverProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                return Result.success(updated)
            }
        }
        Result.success(null)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "drivers")
        Result.failure(e)
    }

    suspend fun registerDriver(
        fullName: String,
        mobile: String,
        email: String,
        licenseNumber: String,
        assignedVehicleNumber: String,
        asAdminRegistration: Boolean
    ): Result<String> = try {
        val callerUid = requireUserId()
        val validationError = DomainValidators.validateDriverRegistration(
            fullName = fullName,
            mobile = mobile,
            email = email,
            licenseNumber = licenseNumber,
            vehicleNumber = assignedVehicleNumber
        )
        require(validationError == null) { validationError ?: "Invalid driver details" }

        val targetDocId = if (asAdminRegistration) {
            "drv_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        } else {
            callerUid
        }
        val driverUidValue = if (asAdminRegistration) "" else callerUid

        val docRef = db.collection("drivers").document(targetDocId)
        val payload = mapOf(
            "driverUid" to driverUidValue,
            "fullName" to fullName.trim(),
            "mobile" to mobile.trim(),
            "email" to email.trim(),
            "licenseNumber" to licenseNumber.trim().uppercase(Locale.US),
            "assignedVehicleNumber" to assignedVehicleNumber.trim().uppercase(Locale.US),
            "status" to "ACTIVE",
            "onDuty" to false,
            "activeSessionId" to "",
            "lastLatitude" to 0.0,
            "lastLongitude" to 0.0,
            "lastLocationAtEpochMs" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()

        writeAuditLogInternal(
            actorUid = callerUid,
            actorName = auth.currentUser?.displayName ?: fullName.trim(),
            actorRole = if (asAdminRegistration) "ADMIN" else "DRIVER",
            action = "DRIVER_REGISTERED",
            entityType = "Driver",
            entityId = targetDocId,
            details = "Registered driver ${fullName.trim()} (${assignedVehicleNumber.trim().uppercase(Locale.US)})"
        )
        Result.success(targetDocId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "drivers")
        Result.failure(e)
    }

    suspend fun updateDriverProfile(
        driverDocId: String,
        fullName: String,
        mobile: String,
        licenseNumber: String,
        assignedVehicleNumber: String
    ): Result<Unit> = try {
        requireUserId()
        require(driverDocId.isNotBlank()) { "Driver document ID is required" }
        require(fullName.trim().length in 2..80) { "Name must be 2–80 characters" }
        require(mobile.trim().length in 7..20) { "Invalid mobile number" }
        require(licenseNumber.trim().length in 3..40) { "Invalid license number" }

        db.collection("drivers").document(driverDocId).update(
            mapOf(
                "fullName" to fullName.trim(),
                "mobile" to mobile.trim(),
                "licenseNumber" to licenseNumber.trim().uppercase(Locale.US),
                "assignedVehicleNumber" to assignedVehicleNumber.trim().uppercase(Locale.US),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "drivers/$driverDocId")
        Result.failure(e)
    }

    suspend fun updateDriverStatusAdmin(driverDocId: String, status: String): Result<Unit> = try {
        val uid = requireUserId()
        require(status in listOf("ACTIVE", "INACTIVE", "SUSPENDED")) { "Invalid driver status" }
        db.collection("drivers").document(driverDocId).update(
            mapOf(
                "status" to status,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        writeAuditLogInternal(uid, auth.currentUser?.displayName ?: "Admin", "ADMIN", "DRIVER_STATUS_UPDATED", "Driver", driverDocId, "Status changed to $status")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "drivers/$driverDocId")
        Result.failure(e)
    }

    // --- VEHICLES ---

    fun observeVehicles(isAdmin: Boolean): Flow<List<Vehicle>> = observeQuery(
        path = "vehicles",
        queryProvider = { uid ->
            if (isAdmin) db.collection("vehicles")
            else db.collection("vehicles").whereEqualTo("assignedDriverUid", uid)
        },
        mapper = { it.toObjects(Vehicle::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    )

    suspend fun saveVehicle(
        vehicleId: String?,
        vehicleNumber: String,
        model: String,
        fuelType: String,
        assignedDriverUid: String,
        assignedDriverName: String,
        currentOdometerKm: Double,
        status: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(vehicleNumber.trim().length in 2..30) { "Vehicle number must be 2–30 characters" }
        require(model.trim().length in 2..60) { "Vehicle model must be 2–60 characters" }
        require(currentOdometerKm >= 0.0) { "Odometer cannot be negative" }

        val targetId = vehicleId?.takeIf { it.isNotBlank() }
            ?: "veh_${vehicleNumber.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9_-]"), "_")}"
        val docRef = db.collection("vehicles").document(targetId)
        val exists = docRef.get().await().exists()
        if (exists) {
            docRef.update(
                mapOf(
                    "vehicleNumber" to vehicleNumber.trim().uppercase(Locale.US),
                    "model" to model.trim(),
                    "fuelType" to fuelType,
                    "assignedDriverUid" to assignedDriverUid,
                    "assignedDriverName" to assignedDriverName,
                    "currentOdometerKm" to currentOdometerKm,
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            docRef.set(
                mapOf(
                    "vehicleNumber" to vehicleNumber.trim().uppercase(Locale.US),
                    "model" to model.trim(),
                    "fuelType" to fuelType,
                    "assignedDriverUid" to assignedDriverUid,
                    "assignedDriverName" to assignedDriverName,
                    "currentOdometerKm" to currentOdometerKm,
                    "status" to status,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        writeAuditLogInternal(uid, auth.currentUser?.displayName ?: "Admin", "ADMIN", "VEHICLE_SAVED", "Vehicle", targetId, "Saved $vehicleNumber ($model)")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "vehicles")
        Result.failure(e)
    }

    // --- SALARY CONFIGURATIONS ---

    fun observeSalaryConfigs(isAdmin: Boolean): Flow<List<SalaryConfiguration>> = observeQuery(
        path = "salaryConfigurations",
        queryProvider = { uid ->
            if (isAdmin) db.collection("salaryConfigurations")
            else db.collection("salaryConfigurations").whereEqualTo("driverUid", uid)
        },
        mapper = { it.toObjects(SalaryConfiguration::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    )

    suspend fun saveSalaryConfiguration(config: SalaryConfiguration): Result<Unit> = try {
        val adminUid = requireUserId()
        val error = DomainValidators.validateSalaryConfig(config)
        require(error == null) { error ?: "Invalid salary configuration" }
        require(config.driverUid.isNotBlank()) { "Driver UID is required" }

        val docRef = db.collection("salaryConfigurations").document(config.driverUid)
        val exists = docRef.get().await().exists()
        if (exists) {
            docRef.update(
                mapOf(
                    "driverName" to config.driverName.trim(),
                    "fixedDutyHours" to config.fixedDutyHours,
                    "fixedDutyAmount" to config.fixedDutyAmount,
                    "foodAllowanceEnabled" to config.foodAllowanceEnabled,
                    "foodAllowanceAmount" to config.foodAllowanceAmount,
                    "overtimeEnabled" to config.overtimeEnabled,
                    "overtimeRatePerHour" to config.overtimeRatePerHour,
                    "halfHourOvertimeEnabled" to config.halfHourOvertimeEnabled,
                    "otherEarningsDefault" to config.otherEarningsDefault,
                    "updatedByUid" to adminUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            docRef.set(
                mapOf(
                    "driverUid" to config.driverUid,
                    "driverName" to config.driverName.trim(),
                    "fixedDutyHours" to config.fixedDutyHours,
                    "fixedDutyAmount" to config.fixedDutyAmount,
                    "foodAllowanceEnabled" to config.foodAllowanceEnabled,
                    "foodAllowanceAmount" to config.foodAllowanceAmount,
                    "overtimeEnabled" to config.overtimeEnabled,
                    "overtimeRatePerHour" to config.overtimeRatePerHour,
                    "halfHourOvertimeEnabled" to config.halfHourOvertimeEnabled,
                    "otherEarningsDefault" to config.otherEarningsDefault,
                    "updatedByUid" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        writeAuditLogInternal(adminUid, auth.currentUser?.displayName ?: "Admin", "ADMIN", "SALARY_CONFIG_UPDATED", "SalaryConfiguration", config.driverUid, "Fixed ₹${config.fixedDutyAmount}/${config.fixedDutyHours}h, OT ₹${config.overtimeRatePerHour}/h")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "salaryConfigurations/${config.driverUid}")
        Result.failure(e)
    }

    // --- DUTY SESSIONS & ATTENDANCE ---

    fun observeDutySessions(isAdmin: Boolean): Flow<List<DutySession>> = observeQuery(
        path = "dutySessions",
        queryProvider = { uid ->
            if (isAdmin) db.collection("dutySessions")
            else db.collection("dutySessions").whereEqualTo("driverUid", uid)
        },
        mapper = {
            it.toObjects(DutySession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { s -> s.startTimeEpochMs }
        }
    )

    fun observeAttendance(isAdmin: Boolean): Flow<List<AttendanceRecord>> = observeQuery(
        path = "attendance",
        queryProvider = { uid ->
            if (isAdmin) db.collection("attendance")
            else db.collection("attendance").whereEqualTo("driverUid", uid)
        },
        mapper = {
            it.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { a -> a.dateKey }
        }
    )

    /**
     * Atomically starts a duty shift, saves optional start speedometer photo,
     * initializes attendance, and marks driver ON DUTY.
     */
    suspend fun startDutySession(
        driver: DriverProfile,
        vehicleNumber: String,
        startOdometerKm: Double,
        latitude: Double,
        longitude: Double,
        startPhotoBase64: String?,
        salaryConfig: SalaryConfiguration?,
        notes: String
    ): Result<String> = try {
        val uid = requireUserId()
        check(driver.driverUid == uid) { "Driver UID mismatch" }
        require(!driver.onDuty) { "You already have an active duty session running." }
        require(vehicleNumber.trim().length in 2..30) { "Enter a valid vehicle number." }
        require(startOdometerKm >= 0.0) { "Starting odometer cannot be negative." }

        val nowMs = System.currentTimeMillis()
        val dateKey = dateKeyFor(nowMs)
        val monthKey = monthKeyFor(nowMs)
        val sessionId = "sess_${uid.take(8)}_$nowMs"
        val startPhotoId = if (!startPhotoBase64.isNullOrBlank()) "photo_start_$sessionId" else ""
        val effectiveConfig = salaryConfig ?: SalaryConfiguration(
            driverUid = uid,
            driverName = driver.fullName
        )
        val initialBreakdown = SalaryCalculatorEngine.calculateDutySalary(
            actualDutyHours = effectiveConfig.fixedDutyHours,
            config = effectiveConfig
        )

        val sessionRef = db.collection("dutySessions").document(sessionId)
        val driverRef = db.collection("drivers").document(driver.id.ifBlank { uid })
        val attendanceId = "${uid}_$dateKey"
        val attendanceRef = db.collection("attendance").document(attendanceId)

        db.runTransaction { tx ->
            val existingAttendance = tx.get(attendanceRef).exists()
            val sessionPayload = mapOf(
                "driverUid" to uid,
                "driverName" to driver.fullName,
                "vehicleNumber" to vehicleNumber.trim().uppercase(Locale.US),
                "status" to "ON_DUTY",
                "startTimeEpochMs" to nowMs,
                "endTimeEpochMs" to 0L,
                "startLatitude" to latitude,
                "startLongitude" to longitude,
                "endLatitude" to 0.0,
                "endLongitude" to 0.0,
                "startOdometerKm" to startOdometerKm,
                "endOdometerKm" to startOdometerKm,
                "totalKilometers" to 0.0,
                "actualDutyHours" to 0.0,
                "fixedDutyHours" to effectiveConfig.fixedDutyHours,
                "fixedAmount" to initialBreakdown.fixedAmount,
                "foodAllowance" to initialBreakdown.foodAllowance,
                "overtimeHours" to 0.0,
                "overtimeAmount" to 0.0,
                "otherEarnings" to initialBreakdown.otherEarnings,
                "advanceDeduction" to 0.0,
                "grossEarnings" to initialBreakdown.grossEarnings,
                "netPayable" to initialBreakdown.netPayable,
                "startPhotoId" to startPhotoId,
                "endPhotoId" to "",
                "notes" to notes.trim().take(500),
                "dateKey" to dateKey,
                "monthKey" to monthKey,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            tx.set(sessionRef, sessionPayload)

            tx.update(
                driverRef,
                mapOf(
                    "onDuty" to true,
                    "activeSessionId" to sessionId,
                    "assignedVehicleNumber" to vehicleNumber.trim().uppercase(Locale.US),
                    "lastLatitude" to latitude,
                    "lastLongitude" to longitude,
                    "lastLocationAtEpochMs" to nowMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (existingAttendance) {
                tx.update(
                    attendanceRef,
                    mapOf(
                        "status" to "ON_DUTY",
                        "sessionId" to sessionId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                tx.set(
                    attendanceRef,
                    mapOf(
                        "driverUid" to uid,
                        "driverName" to driver.fullName,
                        "dateKey" to dateKey,
                        "monthKey" to monthKey,
                        "status" to "ON_DUTY",
                        "checkInEpochMs" to nowMs,
                        "checkOutEpochMs" to 0L,
                        "dutyHours" to 0.0,
                        "totalKm" to 0.0,
                        "sessionId" to sessionId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }.await()

        if (!startPhotoBase64.isNullOrBlank()) {
            uploadSpeedometerPhotoInternal(
                photoId = startPhotoId,
                driverUid = uid,
                driverName = driver.fullName,
                vehicleNumber = vehicleNumber.trim().uppercase(Locale.US),
                sessionId = sessionId,
                phase = "START",
                odometerKm = startOdometerKm,
                latitude = latitude,
                longitude = longitude,
                capturedAtEpochMs = nowMs,
                photoBase64 = startPhotoBase64
            )
        }

        writeAuditLogInternal(uid, driver.fullName, "DRIVER", "DUTY_STARTED", "DutySession", sessionId, "Started duty on ${vehicleNumber.uppercase(Locale.US)} at $startOdometerKm km")
        Result.success(sessionId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "dutySessions")
        Result.failure(e)
    }

    /**
     * Atomically completes a duty session, calculates km, actual hours, overtime & salary,
     * uploads ending speedometer photo, updates attendance, and marks driver OFF DUTY.
     */
    suspend fun endDutySession(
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
        notes: String
    ): Result<SalaryBreakdown> = try {
        val uid = requireUserId()
        check(session.driverUid == uid) { "Cannot end another driver's duty session." }
        require(session.status == "ON_DUTY") { "Duty session is already completed." }

        val totalKm = SalaryCalculatorEngine.calculateKilometers(session.startOdometerKm, endOdometerKm)
        val endMs = System.currentTimeMillis()
        val computedHours = manualHoursOverride?.coerceIn(0.25, 72.0)
            ?: SalaryCalculatorEngine.calculateDurationHours(session.startTimeEpochMs, endMs).coerceAtLeast(0.1)

        val effectiveConfig = salaryConfig ?: SalaryConfiguration(
            driverUid = uid,
            driverName = driver.fullName,
            fixedDutyHours = session.fixedDutyHours,
            fixedDutyAmount = session.fixedAmount
        )
        val breakdown = SalaryCalculatorEngine.calculateDutySalary(
            actualDutyHours = computedHours,
            config = effectiveConfig,
            otherEarnings = otherEarnings,
            advanceDeduction = advanceDeduction
        )

        val endPhotoId = if (!endPhotoBase64.isNullOrBlank()) "photo_end_${session.id}" else session.endPhotoId
        val attendanceStatus = if (computedHours >= effectiveConfig.fixedDutyHours * 0.5) "PRESENT" else "HALF_DAY"

        val sessionRef = db.collection("dutySessions").document(session.id)
        val driverRef = db.collection("drivers").document(driver.id.ifBlank { uid })
        val attendanceRef = db.collection("attendance").document("${uid}_${session.dateKey}")

        db.runTransaction { tx ->
            val currentSnap = tx.get(sessionRef)
            check(currentSnap.getString("status") == "ON_DUTY") { "Session already closed." }

            tx.update(
                sessionRef,
                mapOf(
                    "status" to "COMPLETED",
                    "endTimeEpochMs" to endMs,
                    "endLatitude" to latitude,
                    "endLongitude" to longitude,
                    "endOdometerKm" to endOdometerKm,
                    "totalKilometers" to totalKm,
                    "actualDutyHours" to breakdown.actualDutyHours,
                    "fixedAmount" to breakdown.fixedAmount,
                    "foodAllowance" to breakdown.foodAllowance,
                    "overtimeHours" to breakdown.overtimeHours,
                    "overtimeAmount" to breakdown.overtimeAmount,
                    "otherEarnings" to breakdown.otherEarnings,
                    "advanceDeduction" to breakdown.advanceDeduction,
                    "grossEarnings" to breakdown.grossEarnings,
                    "netPayable" to breakdown.netPayable,
                    "endPhotoId" to endPhotoId,
                    "notes" to notes.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            tx.update(
                driverRef,
                mapOf(
                    "onDuty" to false,
                    "activeSessionId" to "",
                    "lastLatitude" to latitude,
                    "lastLongitude" to longitude,
                    "lastLocationAtEpochMs" to endMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (tx.get(attendanceRef).exists()) {
                tx.update(
                    attendanceRef,
                    mapOf(
                        "status" to attendanceStatus,
                        "checkOutEpochMs" to endMs,
                        "dutyHours" to breakdown.actualDutyHours,
                        "totalKm" to totalKm,
                        "sessionId" to session.id,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }.await()

        if (!endPhotoBase64.isNullOrBlank()) {
            uploadSpeedometerPhotoInternal(
                photoId = endPhotoId,
                driverUid = uid,
                driverName = driver.fullName,
                vehicleNumber = session.vehicleNumber,
                sessionId = session.id,
                phase = "END",
                odometerKm = endOdometerKm,
                latitude = latitude,
                longitude = longitude,
                capturedAtEpochMs = endMs,
                photoBase64 = endPhotoBase64
            )
        }

        writeAuditLogInternal(uid, driver.fullName, "DRIVER", "DUTY_ENDED", "DutySession", session.id, "Ended duty: $totalKm km, ${breakdown.actualDutyHours}h, Net ₹${breakdown.netPayable}")
        Result.success(breakdown)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "dutySessions/${session.id}")
        Result.failure(e)
    }

    // --- LIVE GPS LOCATIONS ---

    fun observeGpsLocations(isAdmin: Boolean): Flow<List<GpsLocationPoint>> = observeQuery(
        path = "gpsLocations",
        queryProvider = { uid ->
            if (isAdmin) db.collection("gpsLocations")
            else db.collection("gpsLocations").whereEqualTo("driverUid", uid)
        },
        mapper = {
            it.toObjects(GpsLocationPoint::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { p -> p.recordedAtEpochMs }
        }
    )

    suspend fun recordGpsFix(
        driverDocId: String,
        driverUid: String,
        driverName: String,
        vehicleNumber: String,
        sessionId: String,
        latitude: Double,
        longitude: Double,
        speedKmh: Double,
        bearing: Double,
        accuracyMeters: Double,
        moving: Boolean
    ): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == driverUid) { "Cross-user GPS update rejected." }
        val nowMs = System.currentTimeMillis()
        val locId = "gps_${uid.take(8)}_$nowMs"

        db.collection("gpsLocations").document(locId).set(
            mapOf(
                "driverUid" to driverUid,
                "driverName" to driverName,
                "vehicleNumber" to vehicleNumber,
                "sessionId" to sessionId,
                "latitude" to latitude,
                "longitude" to longitude,
                "speedKmh" to speedKmh.coerceIn(0.0, 300.0),
                "bearing" to bearing.coerceIn(0.0, 360.0),
                "accuracyMeters" to accuracyMeters.coerceIn(0.0, 5000.0),
                "recordedAtEpochMs" to nowMs,
                "moving" to moving,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        if (driverDocId.isNotBlank()) {
            db.collection("drivers").document(driverDocId).update(
                mapOf(
                    "lastLatitude" to latitude,
                    "lastLongitude" to longitude,
                    "lastLocationAtEpochMs" to nowMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "gpsLocations")
        Result.failure(e)
    }

    // --- SPEEDOMETER PHOTOS ---

    fun observeSpeedometerPhotos(isAdmin: Boolean): Flow<List<SpeedometerPhoto>> = observeQuery(
        path = "speedometerPhotos",
        queryProvider = { uid ->
            if (isAdmin) db.collection("speedometerPhotos")
            else db.collection("speedometerPhotos").whereEqualTo("driverUid", uid)
        },
        mapper = {
            it.toObjects(SpeedometerPhoto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { p -> p.capturedAtEpochMs }
        }
    )

    suspend fun uploadSpeedometerPhoto(
        driverUid: String,
        driverName: String,
        vehicleNumber: String,
        sessionId: String,
        phase: String,
        odometerKm: Double,
        latitude: Double,
        longitude: Double,
        photoBase64: String
    ): Result<String> = try {
        val uid = requireUserId()
        check(uid == driverUid) { "Cross-user photo upload rejected." }
        val nowMs = System.currentTimeMillis()
        val photoId = "photo_${phase.lowercase(Locale.US)}_${uid.take(8)}_$nowMs"
        uploadSpeedometerPhotoInternal(
            photoId = photoId,
            driverUid = driverUid,
            driverName = driverName,
            vehicleNumber = vehicleNumber,
            sessionId = sessionId,
            phase = phase,
            odometerKm = odometerKm,
            latitude = latitude,
            longitude = longitude,
            capturedAtEpochMs = nowMs,
            photoBase64 = photoBase64
        )
        Result.success(photoId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "speedometerPhotos")
        Result.failure(e)
    }

    private suspend fun uploadSpeedometerPhotoInternal(
        photoId: String,
        driverUid: String,
        driverName: String,
        vehicleNumber: String,
        sessionId: String,
        phase: String,
        odometerKm: Double,
        latitude: Double,
        longitude: Double,
        capturedAtEpochMs: Long,
        photoBase64: String
    ) {
        require(photoBase64.length in 10..750_000) { "Compressed photo size out of bounds." }
        db.collection("speedometerPhotos").document(photoId).set(
            mapOf(
                "driverUid" to driverUid,
                "driverName" to driverName,
                "vehicleNumber" to vehicleNumber.trim().uppercase(Locale.US),
                "sessionId" to sessionId,
                "phase" to phase,
                "odometerKm" to odometerKm,
                "latitude" to latitude,
                "longitude" to longitude,
                "capturedAtEpochMs" to capturedAtEpochMs,
                "photoBase64" to photoBase64,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    // --- PAYMENTS & ADVANCES (IDEMPOTENT TRANSACTIONS) ---

    fun observePayments(isAdmin: Boolean): Flow<List<PaymentRecord>> = observeQuery(
        path = "payments",
        queryProvider = { uid ->
            if (isAdmin) db.collection("payments")
            else db.collection("payments").whereEqualTo("driverUid", uid)
        },
        mapper = {
            it.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { p -> p.paidAtEpochMs }
        }
    )

    fun observeAdvances(isAdmin: Boolean): Flow<List<AdvanceRecord>> = observeQuery(
        path = "advances",
        queryProvider = { uid ->
            if (isAdmin) db.collection("advances")
            else db.collection("advances").whereEqualTo("driverUid", uid)
        },
        mapper = {
            it.toObjects(AdvanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { a -> a.issuedAtEpochMs }
        }
    )

    /**
     * Prevents duplicate payments using deterministic payment IDs inside an atomic Firestore transaction.
     */
    suspend fun processIdempotentPayment(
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
    ): Result<String> = try {
        val adminUid = requireUserId()
        val gross = SalaryCalculatorEngine.round2(baseAmount + foodAllowance + overtimeAmount + otherEarnings)
        val net = SalaryCalculatorEngine.round2((gross - advanceDeducted).coerceAtLeast(0.0))
        require(net > 0.0 || gross > 0.0) { "Payment amount must be greater than ₹0." }

        val paymentId = if (!sessionId.isNullOrBlank()) {
            "pay_sess_$sessionId"
        } else {
            "pay_month_${driverUid}_$monthKey"
        }
        val paymentRef = db.collection("payments").document(paymentId)
        val nowMs = System.currentTimeMillis()

        db.runTransaction { tx ->
            val existing = tx.get(paymentRef)
            if (existing.exists() && existing.getString("status") == "PAID") {
                throw IllegalStateException("Duplicate payment prevented: payout ($paymentId) is already marked PAID.")
            }
            val payload = mapOf(
                "driverUid" to driverUid,
                "driverName" to driverName,
                "monthKey" to monthKey,
                "sessionId" to (sessionId ?: ""),
                "baseAmount" to baseAmount,
                "foodAllowance" to foodAllowance,
                "overtimeAmount" to overtimeAmount,
                "otherEarnings" to otherEarnings,
                "advanceDeducted" to advanceDeducted,
                "netAmount" to net,
                "paymentMethod" to paymentMethod.name,
                "referenceNumber" to referenceNumber.trim().take(100),
                "status" to "PAID",
                "paidAtEpochMs" to nowMs,
                "processedByUid" to adminUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { !(it is String && it.isEmpty() && it == sessionId) }
            tx.set(paymentRef, payload)
        }.await()

        writeAuditLogInternal(adminUid, auth.currentUser?.displayName ?: "Admin", "ADMIN", "PAYMENT_PROCESSED", "Payment", paymentId, "Paid ₹$net to $driverName via ${paymentMethod.name}")
        Result.success(paymentId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "payments")
        Result.failure(e)
    }

    suspend fun createAdvance(
        driverUid: String,
        driverName: String,
        amount: Double,
        reason: String,
        monthKey: String,
        asAdmin: Boolean
    ): Result<String> = try {
        val callerUid = requireUserId()
        require(amount > 0.0 && amount <= 500000.0) { "Advance amount must be between ₹1 and ₹5,00,000." }
        require(reason.trim().length in 2..200) { "Enter a valid reason (2–200 chars)." }

        val nowMs = System.currentTimeMillis()
        val advId = "adv_${driverUid.take(8)}_$nowMs"
        db.collection("advances").document(advId).set(
            mapOf(
                "driverUid" to driverUid,
                "driverName" to driverName,
                "amount" to SalaryCalculatorEngine.round2(amount),
                "reason" to reason.trim(),
                "monthKey" to monthKey,
                "status" to if (asAdmin) "APPROVED" else "PENDING",
                "issuedAtEpochMs" to nowMs,
                "approvedByUid" to if (asAdmin) callerUid else "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        writeAuditLogInternal(callerUid, auth.currentUser?.displayName ?: driverName, if (asAdmin) "ADMIN" else "DRIVER", "ADVANCE_CREATED", "Advance", advId, "₹$amount ($reason)")
        Result.success(advId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "advances")
        Result.failure(e)
    }

    suspend fun updateAdvanceStatusAdmin(advanceId: String, status: String): Result<Unit> = try {
        val adminUid = requireUserId()
        require(status in listOf("APPROVED", "DEDUCTED", "PENDING")) { "Invalid advance status" }
        db.collection("advances").document(advanceId).update(
            mapOf(
                "status" to status,
                "approvedByUid" to adminUid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "advances/$advanceId")
        Result.failure(e)
    }

    // --- MONTHLY REPORTS ---

    fun observeMonthlyReports(isAdmin: Boolean): Flow<List<MonthlyReport>> = observeQuery(
        path = "monthlyReports",
        queryProvider = { uid ->
            if (isAdmin) db.collection("monthlyReports")
            else db.collection("monthlyReports").whereEqualTo("driverUid", uid)
        },
        mapper = {
            it.toObjects(MonthlyReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { r -> r.monthKey }
        }
    )

    suspend fun generateAndSaveMonthlyReport(report: MonthlyReport): Result<Unit> = try {
        val adminUid = requireUserId()
        val reportId = "${report.driverUid}_${report.monthKey}"
        val docRef = db.collection("monthlyReports").document(reportId)
        val exists = docRef.get().await().exists()
        if (exists) {
            docRef.update(
                mapOf(
                    "driverName" to report.driverName,
                    "totalDuties" to report.totalDuties,
                    "presentDays" to report.presentDays,
                    "totalHours" to report.totalHours,
                    "totalOvertimeHours" to report.totalOvertimeHours,
                    "totalKilometers" to report.totalKilometers,
                    "totalFixedAmount" to report.totalFixedAmount,
                    "totalFoodAllowance" to report.totalFoodAllowance,
                    "totalOvertimeAmount" to report.totalOvertimeAmount,
                    "totalOtherEarnings" to report.totalOtherEarnings,
                    "totalAdvances" to report.totalAdvances,
                    "totalPaid" to report.totalPaid,
                    "netBalance" to report.netBalance,
                    "generatedByUid" to adminUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            docRef.set(
                mapOf(
                    "driverUid" to report.driverUid,
                    "driverName" to report.driverName,
                    "monthKey" to report.monthKey,
                    "totalDuties" to report.totalDuties,
                    "presentDays" to report.presentDays,
                    "totalHours" to report.totalHours,
                    "totalOvertimeHours" to report.totalOvertimeHours,
                    "totalKilometers" to report.totalKilometers,
                    "totalFixedAmount" to report.totalFixedAmount,
                    "totalFoodAllowance" to report.totalFoodAllowance,
                    "totalOvertimeAmount" to report.totalOvertimeAmount,
                    "totalOtherEarnings" to report.totalOtherEarnings,
                    "totalAdvances" to report.totalAdvances,
                    "totalPaid" to report.totalPaid,
                    "netBalance" to report.netBalance,
                    "generatedByUid" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        writeAuditLogInternal(adminUid, auth.currentUser?.displayName ?: "Admin", "ADMIN", "MONTHLY_REPORT_SAVED", "MonthlyReport", reportId, "Saved ${report.monthKey} report for ${report.driverName}")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "monthlyReports/${report.driverUid}_${report.monthKey}")
        Result.failure(e)
    }

    // --- AUDIT LOGS ---

    fun observeAuditLogs(isAdmin: Boolean): Flow<List<AuditLogEntry>> = observeQuery(
        path = "auditLogs",
        queryProvider = { uid ->
            if (isAdmin) db.collection("auditLogs")
            else db.collection("auditLogs").whereEqualTo("actorUid", uid)
        },
        mapper = {
            it.toObjects(AuditLogEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { log -> log.createdAt?.toDate()?.time ?: 0L }
        }
    )

    private suspend fun writeAuditLogInternal(
        actorUid: String,
        actorName: String,
        actorRole: String,
        action: String,
        entityType: String,
        entityId: String,
        details: String
    ) {
        try {
            val logId = "log_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
            db.collection("auditLogs").document(logId).set(
                mapOf(
                    "actorUid" to actorUid,
                    "actorName" to actorName.ifBlank { "User" }.take(80),
                    "actorRole" to actorRole,
                    "action" to action.take(80),
                    "entityType" to entityType.take(60),
                    "entityId" to entityId.take(128),
                    "details" to details.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            // Audit log failures should not fail primary transaction
        }
    }
}
