package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class UserRole {
    ADMIN,
    DRIVER;

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DRIVER
    }
}

enum class DutyStatus {
    ON_DUTY,
    COMPLETED;

    companion object {
        fun fromRaw(raw: String?): DutyStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ON_DUTY
    }
}

enum class AttendanceStatus {
    ON_DUTY,
    PRESENT,
    HALF_DAY,
    ABSENT;

    companion object {
        fun fromRaw(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PRESENT
    }
}

enum class PaymentMethod(val label: String) {
    UPI("UPI"),
    CASH("Cash"),
    BANK_TRANSFER("Bank Transfer");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UPI
    }
}

enum class FuelType(val label: String) {
    DIESEL("Diesel"),
    PETROL("Petrol"),
    CNG("CNG"),
    EV("Electric");

    companion object {
        fun fromRaw(raw: String?): FuelType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DIESEL
    }
}

@Keep
@IgnoreExtraProperties
data class AdminProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val name: String = "Akbar Khan",
    val age: Long = 32L,
    val mobile: String = "8144268950",
    val email: String = "akbrkhn143@gmail.com",
    val role: String = "OWNER",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DriverProfile(
    @DocumentId val id: String = "",
    val driverUid: String = "",
    val fullName: String = "",
    val mobile: String = "",
    val email: String = "",
    val licenseNumber: String = "",
    val assignedVehicleNumber: String = "",
    val status: String = "ACTIVE",
    val onDuty: Boolean = false,
    val activeSessionId: String = "",
    val lastLatitude: Double = 0.0,
    val lastLongitude: Double = 0.0,
    val lastLocationAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Vehicle(
    @DocumentId val id: String = "",
    val vehicleNumber: String = "",
    val model: String = "",
    val fuelType: String = "DIESEL",
    val assignedDriverUid: String = "",
    val assignedDriverName: String = "",
    val currentOdometerKm: Double = 0.0,
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SalaryConfiguration(
    @DocumentId val id: String = "",
    val driverUid: String = "",
    val driverName: String = "",
    val fixedDutyHours: Double = 10.0,
    val fixedDutyAmount: Double = 700.0,
    val foodAllowanceEnabled: Boolean = true,
    val foodAllowanceAmount: Double = 100.0,
    val overtimeEnabled: Boolean = true,
    val overtimeRatePerHour: Double = 70.0,
    val halfHourOvertimeEnabled: Boolean = true,
    val otherEarningsDefault: Double = 0.0,
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DutySession(
    @DocumentId val id: String = "",
    val driverUid: String = "",
    val driverName: String = "",
    val vehicleNumber: String = "",
    val status: String = "ON_DUTY",
    val startTimeEpochMs: Long = 0L,
    val endTimeEpochMs: Long = 0L,
    val startLatitude: Double = 0.0,
    val startLongitude: Double = 0.0,
    val endLatitude: Double = 0.0,
    val endLongitude: Double = 0.0,
    val startOdometerKm: Double = 0.0,
    val endOdometerKm: Double = 0.0,
    val totalKilometers: Double = 0.0,
    val actualDutyHours: Double = 0.0,
    val fixedDutyHours: Double = 10.0,
    val fixedAmount: Double = 700.0,
    val foodAllowance: Double = 100.0,
    val overtimeHours: Double = 0.0,
    val overtimeAmount: Double = 0.0,
    val otherEarnings: Double = 0.0,
    val advanceDeduction: Double = 0.0,
    val grossEarnings: Double = 0.0,
    val netPayable: Double = 0.0,
    val startPhotoId: String = "",
    val endPhotoId: String = "",
    val notes: String = "",
    val dateKey: String = "",
    val monthKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val driverUid: String = "",
    val driverName: String = "",
    val dateKey: String = "",
    val monthKey: String = "",
    val status: String = "PRESENT",
    val checkInEpochMs: Long = 0L,
    val checkOutEpochMs: Long = 0L,
    val dutyHours: Double = 0.0,
    val totalKm: Double = 0.0,
    val sessionId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GpsLocationPoint(
    @DocumentId val id: String = "",
    val driverUid: String = "",
    val driverName: String = "",
    val vehicleNumber: String = "",
    val sessionId: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val speedKmh: Double = 0.0,
    val bearing: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val recordedAtEpochMs: Long = 0L,
    val moving: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SpeedometerPhoto(
    @DocumentId val id: String = "",
    val driverUid: String = "",
    val driverName: String = "",
    val vehicleNumber: String = "",
    val sessionId: String = "",
    val phase: String = "START",
    val odometerKm: Double = 0.0,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val capturedAtEpochMs: Long = 0L,
    val photoBase64: String = "",
    val storageUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val driverUid: String = "",
    val driverName: String = "",
    val monthKey: String = "",
    val sessionId: String = "",
    val baseAmount: Double = 0.0,
    val foodAllowance: Double = 0.0,
    val overtimeAmount: Double = 0.0,
    val otherEarnings: Double = 0.0,
    val advanceDeducted: Double = 0.0,
    val netAmount: Double = 0.0,
    val paymentMethod: String = "UPI",
    val referenceNumber: String = "",
    val status: String = "PAID",
    val paidAtEpochMs: Long = 0L,
    val processedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdvanceRecord(
    @DocumentId val id: String = "",
    val driverUid: String = "",
    val driverName: String = "",
    val amount: Double = 0.0,
    val reason: String = "",
    val monthKey: String = "",
    val status: String = "PENDING",
    val issuedAtEpochMs: Long = 0L,
    val approvedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MonthlyReport(
    @DocumentId val id: String = "",
    val driverUid: String = "",
    val driverName: String = "",
    val monthKey: String = "",
    val totalDuties: Long = 0L,
    val presentDays: Long = 0L,
    val totalHours: Double = 0.0,
    val totalOvertimeHours: Double = 0.0,
    val totalKilometers: Double = 0.0,
    val totalFixedAmount: Double = 0.0,
    val totalFoodAllowance: Double = 0.0,
    val totalOvertimeAmount: Double = 0.0,
    val totalOtherEarnings: Double = 0.0,
    val totalAdvances: Double = 0.0,
    val totalPaid: Double = 0.0,
    val netBalance: Double = 0.0,
    val generatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = "DRIVER",
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

object OwnerConstants {
    const val OWNER_NAME = "Akbar Khan"
    const val OWNER_AGE = 32L
    const val OWNER_MOBILE = "8144268950"
    const val OWNER_EMAIL = "akbrkhn143@gmail.com"
}
