package com.example.domain

import com.example.model.AdvanceRecord
import com.example.model.AttendanceRecord
import com.example.model.DutySession
import com.example.model.MonthlyReport
import com.example.model.PaymentRecord
import com.example.model.SalaryConfiguration
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.round

data class SalaryBreakdown(
    val actualDutyHours: Double,
    val fixedDutyHours: Double,
    val fixedAmount: Double,
    val foodAllowance: Double,
    val overtimeHours: Double,
    val overtimeAmount: Double,
    val otherEarnings: Double,
    val advanceDeduction: Double,
    val grossEarnings: Double,
    val netPayable: Double
)

object SalaryCalculatorEngine {

    /**
     * Computes exact duty pay using configured rules:
     * Example: Fixed 10h = ₹700, Food = ₹100, OT = ₹70/hr, Actual = 12h -> ₹700 + ₹100 + ₹140 = ₹940.
     * Supports half-hour overtime increments (e.g., 1.5h OT) when halfHourOvertimeEnabled is true.
     */
    fun calculateDutySalary(
        actualDutyHours: Double,
        config: SalaryConfiguration,
        otherEarnings: Double = config.otherEarningsDefault,
        advanceDeduction: Double = 0.0
    ): SalaryBreakdown {
        val safeHours = actualDutyHours.coerceIn(0.0, 72.0)
        val fixedHours = config.fixedDutyHours.coerceIn(0.5, 24.0)
        val fixedAmount = round2(config.fixedDutyAmount.coerceAtLeast(0.0))
        val food = if (config.foodAllowanceEnabled) round2(config.foodAllowanceAmount.coerceAtLeast(0.0)) else 0.0

        val rawExcess = max(0.0, safeHours - fixedHours)
        val billableOvertimeHours = if (!config.overtimeEnabled || rawExcess <= 0.0) {
            0.0
        } else if (config.halfHourOvertimeEnabled) {
            floor((rawExcess + 1e-6) * 2.0) / 2.0
        } else {
            floor(rawExcess + 1e-6)
        }

        val overtimeAmount = if (config.overtimeEnabled) {
            round2(billableOvertimeHours * config.overtimeRatePerHour.coerceAtLeast(0.0))
        } else {
            0.0
        }

        val safeOther = round2(otherEarnings.coerceAtLeast(0.0))
        val safeDeduction = round2(advanceDeduction.coerceAtLeast(0.0))
        val gross = round2(fixedAmount + food + overtimeAmount + safeOther)
        val net = round2(max(0.0, gross - safeDeduction))

        return SalaryBreakdown(
            actualDutyHours = round2(safeHours),
            fixedDutyHours = fixedHours,
            fixedAmount = fixedAmount,
            foodAllowance = food,
            overtimeHours = billableOvertimeHours,
            overtimeAmount = overtimeAmount,
            otherEarnings = safeOther,
            advanceDeduction = safeDeduction,
            grossEarnings = gross,
            netPayable = net
        )
    }

    fun calculateDurationHours(startEpochMs: Long, endEpochMs: Long): Double {
        if (endEpochMs <= startEpochMs || startEpochMs <= 0L) return 0.0
        val hours = (endEpochMs - startEpochMs) / 3_600_000.0
        return round2(hours.coerceIn(0.0, 72.0))
    }

    fun calculateKilometers(startOdometerKm: Double, endOdometerKm: Double): Double {
        require(startOdometerKm >= 0.0) { "Start odometer cannot be negative." }
        require(endOdometerKm >= startOdometerKm) {
            "Ending odometer ($endOdometerKm km) cannot be less than starting odometer ($startOdometerKm km)."
        }
        val delta = endOdometerKm - startOdometerKm
        require(delta <= 50000.0) { "Trip kilometer delta exceeds 50,000 km safety limit." }
        return round2(delta)
    }

    fun aggregateMonthlyReport(
        driverUid: String,
        driverName: String,
        monthKey: String,
        sessions: List<DutySession>,
        attendance: List<AttendanceRecord>,
        advances: List<AdvanceRecord>,
        payments: List<PaymentRecord>,
        generatedByUid: String
    ): MonthlyReport {
        val monthSessions = sessions.filter { it.driverUid == driverUid && it.monthKey == monthKey && it.status == "COMPLETED" }
        val monthAttendance = attendance.filter { it.driverUid == driverUid && it.monthKey == monthKey }
        val monthAdvances = advances.filter { it.driverUid == driverUid && it.monthKey == monthKey && it.status != "PENDING" }
        val monthPayments = payments.filter { it.driverUid == driverUid && it.monthKey == monthKey && it.status == "PAID" }

        val totalFixed = round2(monthSessions.sumOf { it.fixedAmount })
        val totalFood = round2(monthSessions.sumOf { it.foodAllowance })
        val totalOtAmount = round2(monthSessions.sumOf { it.overtimeAmount })
        val totalOther = round2(monthSessions.sumOf { it.otherEarnings })
        val totalGross = round2(totalFixed + totalFood + totalOtAmount + totalOther)
        val totalAdv = round2(monthAdvances.sumOf { it.amount })
        val totalPaid = round2(monthPayments.sumOf { it.netAmount })
        val netBalance = round2(totalGross - totalAdv - totalPaid)

        val presentDays = monthAttendance.count { it.status == "PRESENT" || it.status == "HALF_DAY" }.toLong()

        return MonthlyReport(
            id = "${driverUid}_${monthKey}",
            driverUid = driverUid,
            driverName = driverName,
            monthKey = monthKey,
            totalDuties = monthSessions.size.toLong(),
            presentDays = max(presentDays, monthSessions.map { it.dateKey }.distinct().size.toLong()),
            totalHours = round2(monthSessions.sumOf { it.actualDutyHours }),
            totalOvertimeHours = round2(monthSessions.sumOf { it.overtimeHours }),
            totalKilometers = round2(monthSessions.sumOf { it.totalKilometers }),
            totalFixedAmount = totalFixed,
            totalFoodAllowance = totalFood,
            totalOvertimeAmount = totalOtAmount,
            totalOtherEarnings = totalOther,
            totalAdvances = totalAdv,
            totalPaid = totalPaid,
            netBalance = netBalance,
            generatedByUid = generatedByUid
        )
    }

    fun round2(value: Double): Double = round(value * 100.0) / 100.0
}

object DomainValidators {
    fun validateDriverRegistration(
        fullName: String,
        mobile: String,
        email: String,
        licenseNumber: String,
        vehicleNumber: String
    ): String? {
        if (fullName.trim().length < 2 || fullName.trim().length > 80) {
            return "Driver name must be between 2 and 80 characters."
        }
        val cleanMobile = mobile.trim()
        if (cleanMobile.length < 7 || cleanMobile.length > 20) {
            return "Enter a valid mobile number (7–20 digits)."
        }
        val cleanEmail = email.trim()
        if (cleanEmail.length < 5 || !cleanEmail.contains("@")) {
            return "Enter a valid Google account email."
        }
        if (licenseNumber.trim().length < 3 || licenseNumber.trim().length > 40) {
            return "Enter a valid driving license number."
        }
        if (vehicleNumber.trim().length > 30) {
            return "Vehicle number cannot exceed 30 characters."
        }
        return null
    }

    fun validateSalaryConfig(config: SalaryConfiguration): String? {
        if (config.fixedDutyHours <= 0.0 || config.fixedDutyHours > 24.0) {
            return "Fixed duty hours must be between 0.5 and 24 hours."
        }
        if (config.fixedDutyAmount < 0.0 || config.fixedDutyAmount > 100000.0) {
            return "Fixed duty amount must be between ₹0 and ₹1,00,000."
        }
        if (config.foodAllowanceAmount < 0.0 || config.foodAllowanceAmount > 10000.0) {
            return "Food allowance must be between ₹0 and ₹10,000."
        }
        if (config.overtimeRatePerHour < 0.0 || config.overtimeRatePerHour > 10000.0) {
            return "Overtime rate must be between ₹0 and ₹10,000/hr."
        }
        return null
    }
}
