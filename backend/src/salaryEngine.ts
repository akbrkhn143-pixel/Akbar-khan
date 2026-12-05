export interface SalaryConfigInput {
  fixedDutyHours: number;
  fixedDutyAmount: number;
  foodAllowanceEnabled: boolean;
  foodAllowanceAmount: number;
  overtimeEnabled: boolean;
  overtimeRatePerHour: number;
  halfHourOvertimeEnabled: boolean;
  otherEarningsDefault: number;
}

export interface SalaryBreakdownResult {
  actualDutyHours: number;
  fixedDutyHours: number;
  fixedAmount: number;
  foodAllowance: number;
  overtimeHours: number;
  overtimeAmount: number;
  otherEarnings: number;
  advanceDeduction: number;
  grossEarnings: number;
  netPayable: number;
}

function round2(n: number): number {
  return Math.round(n * 100) / 100;
}

export function calculateDutySalaryBackend(
  actualDutyHours: number,
  config: SalaryConfigInput,
  otherEarnings = config.otherEarningsDefault,
  advanceDeduction = 0
): SalaryBreakdownResult {
  const safeHours = Math.max(0, Math.min(72, actualDutyHours));
  const fixedHours = Math.max(0.5, Math.min(24, config.fixedDutyHours));
  const fixedAmount = round2(Math.max(0, config.fixedDutyAmount));
  const foodAllowance = config.foodAllowanceEnabled
    ? round2(Math.max(0, config.foodAllowanceAmount))
    : 0;

  const rawExcess = Math.max(0, safeHours - fixedHours);
  let overtimeHours = 0;
  if (config.overtimeEnabled && rawExcess > 0) {
    overtimeHours = config.halfHourOvertimeEnabled
      ? Math.floor((rawExcess + 1e-6) * 2) / 2
      : Math.floor(rawExcess + 1e-6);
  }
  const overtimeAmount = config.overtimeEnabled
    ? round2(overtimeHours * Math.max(0, config.overtimeRatePerHour))
    : 0;

  const safeOther = round2(Math.max(0, otherEarnings));
  const safeDeduction = round2(Math.max(0, advanceDeduction));
  const grossEarnings = round2(fixedAmount + foodAllowance + overtimeAmount + safeOther);
  const netPayable = round2(Math.max(0, grossEarnings - safeDeduction));

  return {
    actualDutyHours: round2(safeHours),
    fixedDutyHours: fixedHours,
    fixedAmount,
    foodAllowance,
    overtimeHours,
    overtimeAmount,
    otherEarnings: safeOther,
    advanceDeduction: safeDeduction,
    grossEarnings,
    netPayable,
  };
}
