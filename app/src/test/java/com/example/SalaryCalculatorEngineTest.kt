package com.example

import com.example.domain.DomainValidators
import com.example.domain.SalaryCalculatorEngine
import com.example.model.AdvanceRecord
import com.example.model.AttendanceRecord
import com.example.model.DutySession
import com.example.model.PaymentRecord
import com.example.model.SalaryConfiguration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class SalaryCalculatorEngineTest {

    @Test
    fun `example salary calculation matches 700 + 100 + 140 = 940`() {
        val config = SalaryConfiguration(
            driverUid = "drv_1",
            driverName = "Rahul",
            fixedDutyHours = 10.0,
            fixedDutyAmount = 700.0,
            foodAllowanceEnabled = true,
            foodAllowanceAmount = 100.0,
            overtimeEnabled = true,
            overtimeRatePerHour = 70.0,
            halfHourOvertimeEnabled = true
        )
        val breakdown = SalaryCalculatorEngine.calculateDutySalary(
            actualDutyHours = 12.0,
            config = config
        )
        assertEquals(700.0, breakdown.fixedAmount, 0.01)
        assertEquals(100.0, breakdown.foodAllowance, 0.01)
        assertEquals(2.0, breakdown.overtimeHours, 0.01)
        assertEquals(140.0, breakdown.overtimeAmount, 0.01)
        assertEquals(940.0, breakdown.grossEarnings, 0.01)
        assertEquals(940.0, breakdown.netPayable, 0.01)
    }

    @Test
    fun `half hour overtime and whole hour overtime modes calculate accurately`() {
        val halfHourCfg = SalaryConfiguration(
            driverUid = "drv_1",
            driverName = "Rahul",
            fixedDutyHours = 10.0,
            fixedDutyAmount = 700.0,
            foodAllowanceEnabled = false,
            overtimeEnabled = true,
            overtimeRatePerHour = 70.0,
            halfHourOvertimeEnabled = true
        )
        val halfRes = SalaryCalculatorEngine.calculateDutySalary(11.75, halfHourCfg)
        assertEquals(1.5, halfRes.overtimeHours, 0.01)
        assertEquals(105.0, halfRes.overtimeAmount, 0.01)
        assertEquals(805.0, halfRes.netPayable, 0.01)

        val wholeHourCfg = halfHourCfg.copy(halfHourOvertimeEnabled = false)
        val wholeRes = SalaryCalculatorEngine.calculateDutySalary(11.75, wholeHourCfg)
        assertEquals(1.0, wholeRes.overtimeHours, 0.01)
        assertEquals(70.0, wholeRes.overtimeAmount, 0.01)
        assertEquals(770.0, wholeRes.netPayable, 0.01)
    }

    @Test
    fun `kilometer calculation validates start and end odometer`() {
        assertEquals(125.5, SalaryCalculatorEngine.calculateKilometers(45120.0, 45245.5), 0.01)
        assertThrows(IllegalArgumentException::class.java) {
            SalaryCalculatorEngine.calculateKilometers(45200.0, 45100.0)
        }
    }

    @Test
    fun `monthly report aggregates completed sessions, advances, and payments`() {
        val sessions = listOf(
            DutySession(
                id = "s1",
                driverUid = "drv_1",
                driverName = "Rahul",
                status = "COMPLETED",
                actualDutyHours = 12.0,
                overtimeHours = 2.0,
                totalKilometers = 100.0,
                fixedAmount = 700.0,
                foodAllowance = 100.0,
                overtimeAmount = 140.0,
                otherEarnings = 0.0,
                dateKey = "2026-12-01",
                monthKey = "2026-12"
            ),
            DutySession(
                id = "s2",
                driverUid = "drv_1",
                driverName = "Rahul",
                status = "COMPLETED",
                actualDutyHours = 10.0,
                overtimeHours = 0.0,
                totalKilometers = 80.0,
                fixedAmount = 700.0,
                foodAllowance = 100.0,
                overtimeAmount = 0.0,
                otherEarnings = 50.0,
                dateKey = "2026-12-02",
                monthKey = "2026-12"
            )
        )
        val attendance = listOf(
            AttendanceRecord(driverUid = "drv_1", dateKey = "2026-12-01", monthKey = "2026-12", status = "PRESENT"),
            AttendanceRecord(driverUid = "drv_1", dateKey = "2026-12-02", monthKey = "2026-12", status = "PRESENT")
        )
        val advances = listOf(
            AdvanceRecord(driverUid = "drv_1", monthKey = "2026-12", amount = 300.0, status = "APPROVED")
        )
        val payments = listOf(
            PaymentRecord(driverUid = "drv_1", monthKey = "2026-12", netAmount = 940.0, status = "PAID")
        )

        val report = SalaryCalculatorEngine.aggregateMonthlyReport(
            driverUid = "drv_1",
            driverName = "Rahul",
            monthKey = "2026-12",
            sessions = sessions,
            attendance = attendance,
            advances = advances,
            payments = payments,
            generatedByUid = "owner_1"
        )

        assertEquals(2L, report.totalDuties)
        assertEquals(2L, report.presentDays)
        assertEquals(22.0, report.totalHours, 0.01)
        assertEquals(180.0, report.totalKilometers, 0.01)
        assertEquals(1400.0, report.totalFixedAmount, 0.01)
        assertEquals(200.0, report.totalFoodAllowance, 0.01)
        assertEquals(140.0, report.totalOvertimeAmount, 0.01)
        assertEquals(50.0, report.totalOtherEarnings, 0.01)
        assertEquals(300.0, report.totalAdvances, 0.01)
        assertEquals(940.0, report.totalPaid, 0.01)
        assertEquals(550.0, report.netBalance, 0.01)
    }

    @Test
    fun `domain validators catch invalid inputs`() {
        assertNull(
            DomainValidators.validateDriverRegistration(
                fullName = "Rahul Sharma",
                mobile = "9876543210",
                email = "rahul@gmail.com",
                licenseNumber = "OD02-1234",
                vehicleNumber = "OD-02-AK-1430"
            )
        )
        assertNotNull(
            DomainValidators.validateDriverRegistration(
                fullName = "R",
                mobile = "12",
                email = "bad",
                licenseNumber = "",
                vehicleNumber = ""
            )
        )
    }
}
