const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_akbar_uid";
const OWNER_EMAIL = "akbrkhn143@gmail.com";
const DRIVER_A_UID = "driver_rahul_uid";
const DRIVER_A_EMAIL = "rahul.driver@example.com";
const DRIVER_B_UID = "driver_suresh_uid";
const DRIVER_B_EMAIL = "suresh.driver@example.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 1000) {
  return new Date(Date.now() - msOffset);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("admins").get());
  await assertFails(unauth.collection("drivers").get());
  await assertFails(unauth.collection("dutySessions").get());
  await assertFails(unauth.collection("payments").get());
  await assertFails(
    unauth.collection("drivers").doc(DRIVER_A_UID).set({
      driverUid: DRIVER_A_UID,
      fullName: "Hacker",
      mobile: "9999999999",
      email: "hacker@example.com",
      licenseNumber: "DL-0001",
      assignedVehicleNumber: "OD-02-AA-0001",
      status: "ACTIVE",
      onDuty: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Owner Akbar Khan verified email can bootstrap admin doc; spoofed unverified email fails", async () => {
  const spoofed = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: false })
    .firestore();
  await assertFails(
    spoofed.collection("admins").doc(OWNER_UID).set({
      uid: OWNER_UID,
      name: "Akbar Khan",
      age: 32,
      mobile: "8144268950",
      email: OWNER_EMAIL,
      role: "OWNER",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  const owner = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  await assertSucceeds(
    owner.collection("admins").doc(OWNER_UID).set({
      uid: OWNER_UID,
      name: "Akbar Khan",
      age: 32,
      mobile: "8144268950",
      email: OWNER_EMAIL,
      role: "OWNER",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Driver registration, profile claim, and cross-driver isolation", async () => {
  const driverA = testEnv
    .authenticatedContext(DRIVER_A_UID, { email: DRIVER_A_EMAIL, email_verified: true })
    .firestore();
  const driverB = testEnv
    .authenticatedContext(DRIVER_B_UID, { email: DRIVER_B_EMAIL, email_verified: true })
    .firestore();
  const owner = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();

  const created = pastDate(5000);
  // Driver A self-registers
  await assertSucceeds(
    driverA.collection("drivers").doc(DRIVER_A_UID).set({
      driverUid: DRIVER_A_UID,
      fullName: "Rahul Sharma",
      mobile: "9876543210",
      email: DRIVER_A_EMAIL,
      licenseNumber: "OD02-2022001234",
      assignedVehicleNumber: "OD-02-AK-1430",
      status: "ACTIVE",
      onDuty: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Driver A cannot escalate status to SUSPENDED or write extra 'id' field
  await assertFails(
    driverA.collection("drivers").doc(DRIVER_A_UID).update({
      status: "SUSPENDED",
      updatedAt: pastDate(),
    })
  );
  await assertFails(
    driverA.collection("drivers").doc("ghost_doc").set({
      id: "ghost_doc",
      driverUid: "ghost_doc",
      fullName: "Ghost",
      mobile: "9876543210",
      email: DRIVER_A_EMAIL,
      licenseNumber: "DL-123",
      assignedVehicleNumber: "OD-02",
      status: "ACTIVE",
      onDuty: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Driver B cannot read or list Driver A's profile
  await assertFails(driverB.collection("drivers").doc(DRIVER_A_UID).get());
  await assertFails(driverB.collection("drivers").get());

  // Driver A filtered query succeeds
  await assertSucceeds(
    driverA.collection("drivers").where("driverUid", "==", DRIVER_A_UID).get()
  );

  // Admin can list all drivers
  await assertSucceeds(owner.collection("drivers").get());
});

test("Duty session lifecycle, terminal state locking, GPS logging, and Speedometer upload", async () => {
  const driverA = testEnv
    .authenticatedContext(DRIVER_A_UID, { email: DRIVER_A_EMAIL, email_verified: true })
    .firestore();
  const driverB = testEnv
    .authenticatedContext(DRIVER_B_UID, { email: DRIVER_B_EMAIL, email_verified: true })
    .firestore();
  const owner = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();

  const created = pastDate(10000);
  const sessionId = "sess_001";

  // Start duty session
  await assertSucceeds(
    driverA.collection("dutySessions").doc(sessionId).set({
      driverUid: DRIVER_A_UID,
      driverName: "Rahul Sharma",
      vehicleNumber: "OD-02-AK-1430",
      status: "ON_DUTY",
      startTimeEpochMs: Date.now() - 3600000,
      endTimeEpochMs: 0,
      startLatitude: 20.2961,
      startLongitude: 85.8245,
      startOdometerKm: 45120.5,
      endOdometerKm: 45120.5,
      totalKilometers: 0,
      actualDutyHours: 0,
      fixedDutyHours: 10,
      fixedAmount: 700,
      foodAllowance: 100,
      overtimeHours: 0,
      overtimeAmount: 0,
      otherEarnings: 0,
      advanceDeduction: 0,
      grossEarnings: 800,
      netPayable: 800,
      dateKey: "2026-12-03",
      monthKey: "2026-12",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Log valid GPS location for own session
  await assertSucceeds(
    driverA.collection("gpsLocations").doc("loc_1").set({
      driverUid: DRIVER_A_UID,
      driverName: "Rahul Sharma",
      vehicleNumber: "OD-02-AK-1430",
      sessionId,
      latitude: 20.298,
      longitude: 85.826,
      speedKmh: 42.5,
      bearing: 90,
      accuracyMeters: 8.5,
      recordedAtEpochMs: Date.now() - 1000,
      moving: true,
      createdAt: pastDate(),
    })
  );

  // Driver B cannot inject GPS into Driver A's session
  await assertFails(
    driverB.collection("gpsLocations").doc("loc_hijack").set({
      driverUid: DRIVER_B_UID,
      driverName: "Suresh",
      vehicleNumber: "OD-02-AK-1430",
      sessionId,
      latitude: 20.3,
      longitude: 85.8,
      speedKmh: 10,
      bearing: 0,
      accuracyMeters: 5,
      recordedAtEpochMs: Date.now() - 1000,
      moving: false,
      createdAt: pastDate(),
    })
  );

  // Driver A uploads start speedometer photo
  await assertSucceeds(
    driverA.collection("speedometerPhotos").doc("photo_start_1").set({
      driverUid: DRIVER_A_UID,
      driverName: "Rahul Sharma",
      vehicleNumber: "OD-02-AK-1430",
      sessionId,
      phase: "START",
      odometerKm: 45120.5,
      latitude: 20.2961,
      longitude: 85.8245,
      capturedAtEpochMs: Date.now() - 2000,
      photoBase64: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQEASABIAAD/2w==",
      createdAt: pastDate(),
    })
  );

  // Complete duty session (12h actual, 2h OT = ₹140, total = ₹940)
  await assertSucceeds(
    driverA.collection("dutySessions").doc(sessionId).update({
      status: "COMPLETED",
      endTimeEpochMs: Date.now(),
      endLatitude: 20.31,
      endLongitude: 85.84,
      endOdometerKm: 45245.5,
      totalKilometers: 125.0,
      actualDutyHours: 12.0,
      overtimeHours: 2.0,
      overtimeAmount: 140.0,
      grossEarnings: 940.0,
      netPayable: 940.0,
      updatedAt: pastDate(),
    })
  );

  // Terminal state locking: Driver A cannot edit session after COMPLETED
  await assertFails(
    driverA.collection("dutySessions").doc(sessionId).update({
      overtimeAmount: 5000.0,
      netPayable: 5800.0,
      updatedAt: pastDate(),
    })
  );

  // Admin can still update/adjust a completed session
  await assertSucceeds(
    owner.collection("dutySessions").doc(sessionId).update({
      otherEarnings: 50.0,
      grossEarnings: 990.0,
      netPayable: 990.0,
      updatedAt: pastDate(),
    })
  );
});

test("Salary configurations, payments, advances, monthly reports, and audit logs RBAC", async () => {
  const driverA = testEnv
    .authenticatedContext(DRIVER_A_UID, { email: DRIVER_A_EMAIL, email_verified: true })
    .firestore();
  const owner = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();

  const created = pastDate(5000);

  // Driver cannot create SalaryConfiguration or Payment
  await assertFails(
    driverA.collection("salaryConfigurations").doc(DRIVER_A_UID).set({
      driverUid: DRIVER_A_UID,
      driverName: "Rahul Sharma",
      fixedDutyHours: 10,
      fixedDutyAmount: 700,
      foodAllowanceEnabled: true,
      foodAllowanceAmount: 100,
      overtimeEnabled: true,
      overtimeRatePerHour: 70,
      halfHourOvertimeEnabled: true,
      otherEarningsDefault: 0,
      updatedByUid: DRIVER_A_UID,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    driverA.collection("payments").doc("pay_1").set({
      driverUid: DRIVER_A_UID,
      driverName: "Rahul Sharma",
      monthKey: "2026-12",
      baseAmount: 700,
      foodAllowance: 100,
      overtimeAmount: 140,
      otherEarnings: 0,
      advanceDeducted: 0,
      netAmount: 940,
      paymentMethod: "UPI",
      status: "PAID",
      paidAtEpochMs: Date.now(),
      processedByUid: DRIVER_A_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Admin creates SalaryConfiguration & Payment
  await assertSucceeds(
    owner.collection("salaryConfigurations").doc(DRIVER_A_UID).set({
      driverUid: DRIVER_A_UID,
      driverName: "Rahul Sharma",
      fixedDutyHours: 10,
      fixedDutyAmount: 700,
      foodAllowanceEnabled: true,
      foodAllowanceAmount: 100,
      overtimeEnabled: true,
      overtimeRatePerHour: 70,
      halfHourOvertimeEnabled: true,
      otherEarningsDefault: 0,
      updatedByUid: OWNER_UID,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    owner.collection("payments").doc("pay_1").set({
      driverUid: DRIVER_A_UID,
      driverName: "Rahul Sharma",
      monthKey: "2026-12",
      baseAmount: 700,
      foodAllowance: 100,
      overtimeAmount: 140,
      otherEarnings: 0,
      advanceDeducted: 0,
      netAmount: 940,
      paymentMethod: "UPI",
      status: "PAID",
      paidAtEpochMs: Date.now(),
      processedByUid: OWNER_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Driver can read own salary config and own payment with filtered query
  await assertSucceeds(
    driverA.collection("salaryConfigurations").where("driverUid", "==", DRIVER_A_UID).get()
  );
  await assertSucceeds(
    driverA.collection("payments").where("driverUid", "==", DRIVER_A_UID).get()
  );

  // Driver can request PENDING advance but not APPROVED
  await assertSucceeds(
    driverA.collection("advances").doc("adv_1").set({
      driverUid: DRIVER_A_UID,
      driverName: "Rahul Sharma",
      amount: 500,
      reason: "Fuel & highway toll",
      monthKey: "2026-12",
      status: "PENDING",
      issuedAtEpochMs: Date.now(),
      approvedByUid: "",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    driverA.collection("advances").doc("adv_2").set({
      driverUid: DRIVER_A_UID,
      driverName: "Rahul Sharma",
      amount: 5000,
      reason: "Self approved",
      monthKey: "2026-12",
      status: "APPROVED",
      issuedAtEpochMs: Date.now(),
      approvedByUid: DRIVER_A_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Audit log is append-only
  await assertSucceeds(
    driverA.collection("auditLogs").doc("log_1").set({
      actorUid: DRIVER_A_UID,
      actorName: "Rahul Sharma",
      actorRole: "DRIVER",
      action: "DUTY_STARTED",
      entityType: "DutySession",
      entityId: "sess_001",
      details: "Started shift on OD-02-AK-1430",
      createdAt: created,
    })
  );
  await assertFails(
    owner.collection("auditLogs").doc("log_1").update({ details: "Tampered" })
  );
});
