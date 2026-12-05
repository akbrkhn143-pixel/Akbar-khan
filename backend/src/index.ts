import * as admin from "firebase-admin";
import * as functions from "firebase-functions";
import express, { Request, Response, NextFunction } from "express";
import cors from "cors";
import { calculateDutySalaryBackend, SalaryConfigInput } from "./salaryEngine";

admin.initializeApp();

const DATABASE_ID = "ai-studio-android-akbardri-ef4d8fa5-efc3-4980-9ec0-d5f5d182a036";
const OWNER_EMAIL = "akbrkhn143@gmail.com";

const db = admin.firestore();
db.settings({ databaseId: DATABASE_ID });

interface AuthenticatedRequest extends Request {
  user?: admin.auth.DecodedIdToken;
  isAdmin?: boolean;
}

const app = express();
app.use(cors({ origin: true }));
app.use(express.json({ limit: "2mb" }));

async function requireAuth(req: AuthenticatedRequest, res: Response, next: NextFunction): Promise<void> {
  const authHeader = req.headers.authorization || "";
  if (!authHeader.startsWith("Bearer ")) {
    res.status(401).json({ error: "Missing Bearer Firebase ID token" });
    return;
  }
  const token = authHeader.slice(7);
  try {
    const decoded = await admin.auth().verifyIdToken(token);
    req.user = decoded;
    const isOwner = decoded.email_verified === true && decoded.email === OWNER_EMAIL;
    const adminSnap = await db.collection("admins").doc(decoded.uid).get();
    req.isAdmin = isOwner || adminSnap.exists;
    next();
  } catch (err) {
    res.status(401).json({ error: "Invalid Firebase ID token" });
  }
}

function requireAdmin(req: AuthenticatedRequest, res: Response, next: NextFunction): void {
  if (!req.isAdmin) {
    res.status(403).json({ error: "Admin privileges required" });
    return;
  }
  next();
}

// 1. Admin & Driver Auth Status
app.get("/auth/me", requireAuth, (req: AuthenticatedRequest, res: Response) => {
  res.json({
    uid: req.user?.uid,
    email: req.user?.email,
    isAdmin: Boolean(req.isAdmin),
    owner: { name: "Akbar Khan", age: 32, mobile: "8144268950" },
  });
});

// 2. Driver Registration API
app.post("/drivers/register", requireAuth, async (req: AuthenticatedRequest, res: Response) => {
  const { fullName, mobile, email, licenseNumber, assignedVehicleNumber } = req.body || {};
  if (!fullName || String(fullName).trim().length < 2) {
    res.status(400).json({ error: "Invalid fullName" });
    return;
  }
  if (!mobile || String(mobile).trim().length < 7) {
    res.status(400).json({ error: "Invalid mobile" });
    return;
  }
  if (!licenseNumber || String(licenseNumber).trim().length < 3) {
    res.status(400).json({ error: "Invalid licenseNumber" });
    return;
  }
  const uid = req.user!.uid;
  const docId = req.isAdmin && req.body.asAdminRegistration ? `drv_${Date.now()}` : uid;
  const driverUid = req.isAdmin && req.body.asAdminRegistration ? "" : uid;
  const now = admin.firestore.FieldValue.serverTimestamp();
  await db.collection("drivers").doc(docId).set({
    driverUid,
    fullName: String(fullName).trim(),
    mobile: String(mobile).trim(),
    email: String(email || req.user?.email || "").trim(),
    licenseNumber: String(licenseNumber).trim().toUpperCase(),
    assignedVehicleNumber: String(assignedVehicleNumber || "").trim().toUpperCase(),
    status: "ACTIVE",
    onDuty: false,
    activeSessionId: "",
    lastLatitude: 0,
    lastLongitude: 0,
    lastLocationAtEpochMs: 0,
    createdAt: now,
    updatedAt: now,
  });
  res.status(201).json({ id: docId });
});

// 3. Duty Start API
app.post("/duty/start", requireAuth, async (req: AuthenticatedRequest, res: Response) => {
  const uid = req.user!.uid;
  const { vehicleNumber, startOdometerKm, latitude = 0, longitude = 0, notes = "" } = req.body || {};
  if (!vehicleNumber || typeof startOdometerKm !== "number" || startOdometerKm < 0) {
    res.status(400).json({ error: "Valid vehicleNumber and non-negative startOdometerKm required" });
    return;
  }
  const nowMs = Date.now();
  const dateKey = new Date(nowMs).toISOString().slice(0, 10);
  const monthKey = dateKey.slice(0, 7);
  const sessionId = `sess_${uid.slice(0, 8)}_${nowMs}`;

  const cfgSnap = await db.collection("salaryConfigurations").doc(uid).get();
  const cfg = (cfgSnap.data() as SalaryConfigInput | undefined) || {
    fixedDutyHours: 10,
    fixedDutyAmount: 700,
    foodAllowanceEnabled: true,
    foodAllowanceAmount: 100,
    overtimeEnabled: true,
    overtimeRatePerHour: 70,
    halfHourOvertimeEnabled: true,
    otherEarningsDefault: 0,
  };
  const initial = calculateDutySalaryBackend(cfg.fixedDutyHours, cfg);
  const now = admin.firestore.FieldValue.serverTimestamp();

  await db.runTransaction(async (tx) => {
    const driverRef = db.collection("drivers").doc(uid);
    const drvSnap = await tx.get(driverRef);
    const driverName = drvSnap.get("fullName") || req.user?.name || "Driver";
    if (drvSnap.get("onDuty") === true) {
      throw new Error("Driver already has an active duty session");
    }
    tx.set(db.collection("dutySessions").doc(sessionId), {
      driverUid: uid,
      driverName,
      vehicleNumber: String(vehicleNumber).trim().toUpperCase(),
      status: "ON_DUTY",
      startTimeEpochMs: nowMs,
      endTimeEpochMs: 0,
      startLatitude: Number(latitude),
      startLongitude: Number(longitude),
      endLatitude: 0,
      endLongitude: 0,
      startOdometerKm,
      endOdometerKm: startOdometerKm,
      totalKilometers: 0,
      actualDutyHours: 0,
      fixedDutyHours: cfg.fixedDutyHours,
      fixedAmount: initial.fixedAmount,
      foodAllowance: initial.foodAllowance,
      overtimeHours: 0,
      overtimeAmount: 0,
      otherEarnings: initial.otherEarnings,
      advanceDeduction: 0,
      grossEarnings: initial.grossEarnings,
      netPayable: initial.netPayable,
      notes: String(notes).slice(0, 500),
      dateKey,
      monthKey,
      createdAt: now,
      updatedAt: now,
    });
    tx.update(driverRef, {
      onDuty: true,
      activeSessionId: sessionId,
      lastLatitude: Number(latitude),
      lastLongitude: Number(longitude),
      lastLocationAtEpochMs: nowMs,
      updatedAt: now,
    });
  });

  res.status(201).json({ sessionId });
});

// 4. Duty End + Automatic Salary Calculation API
app.post("/duty/end", requireAuth, async (req: AuthenticatedRequest, res: Response) => {
  const uid = req.user!.uid;
  const { sessionId, endOdometerKm, latitude = 0, longitude = 0, otherEarnings = 0, advanceDeduction = 0, manualHoursOverride } = req.body || {};
  if (!sessionId || typeof endOdometerKm !== "number") {
    res.status(400).json({ error: "sessionId and numeric endOdometerKm required" });
    return;
  }

  const result = await db.runTransaction(async (tx) => {
    const sessionRef = db.collection("dutySessions").doc(sessionId);
    const snap = await tx.get(sessionRef);
    if (!snap.exists) throw new Error("Session not found");
    const data = snap.data()!;
    if (data.driverUid !== uid && !req.isAdmin) throw new Error("Unauthorized");
    if (data.status !== "ON_DUTY") throw new Error("Session already completed");
    if (endOdometerKm < data.startOdometerKm) throw new Error("Ending odometer cannot be less than start odometer");

    const endMs = Date.now();
    const totalKm = Math.round((endOdometerKm - data.startOdometerKm) * 100) / 100;
    const hours = typeof manualHoursOverride === "number"
      ? manualHoursOverride
      : Math.max(0.1, (endMs - data.startTimeEpochMs) / 3600000);

    const cfgSnap = await tx.get(db.collection("salaryConfigurations").doc(data.driverUid));
    const cfg = (cfgSnap.data() as SalaryConfigInput | undefined) || {
      fixedDutyHours: 10,
      fixedDutyAmount: 700,
      foodAllowanceEnabled: true,
      foodAllowanceAmount: 100,
      overtimeEnabled: true,
      overtimeRatePerHour: 70,
      halfHourOvertimeEnabled: true,
      otherEarningsDefault: 0,
    };
    const breakdown = calculateDutySalaryBackend(hours, cfg, Number(otherEarnings), Number(advanceDeduction));
    const now = admin.firestore.FieldValue.serverTimestamp();

    tx.update(sessionRef, {
      status: "COMPLETED",
      endTimeEpochMs: endMs,
      endLatitude: Number(latitude),
      endLongitude: Number(longitude),
      endOdometerKm,
      totalKilometers: totalKm,
      ...breakdown,
      updatedAt: now,
    });
    tx.update(db.collection("drivers").doc(data.driverUid), {
      onDuty: false,
      activeSessionId: "",
      lastLatitude: Number(latitude),
      lastLongitude: Number(longitude),
      lastLocationAtEpochMs: endMs,
      updatedAt: now,
    });
    return { totalKm, breakdown };
  });

  res.json(result);
});

// 5. GPS Location Update API
app.post("/gps/update", requireAuth, async (req: AuthenticatedRequest, res: Response) => {
  const uid = req.user!.uid;
  const { sessionId, vehicleNumber, latitude, longitude, speedKmh = 0, bearing = 0, accuracyMeters = 10 } = req.body || {};
  if (!sessionId || typeof latitude !== "number" || typeof longitude !== "number") {
    res.status(400).json({ error: "sessionId, latitude, longitude required" });
    return;
  }
  const nowMs = Date.now();
  const now = admin.firestore.FieldValue.serverTimestamp();
  await db.collection("gpsLocations").add({
    driverUid: uid,
    driverName: req.user?.name || "Driver",
    vehicleNumber: String(vehicleNumber || "FLEET").toUpperCase(),
    sessionId,
    latitude,
    longitude,
    speedKmh,
    bearing,
    accuracyMeters,
    recordedAtEpochMs: nowMs,
    moving: speedKmh >= 2,
    createdAt: now,
  });
  await db.collection("drivers").doc(uid).update({
    lastLatitude: latitude,
    lastLongitude: longitude,
    lastLocationAtEpochMs: nowMs,
    updatedAt: now,
  });
  res.status(201).json({ ok: true });
});

// 6. Salary Calculation Preview API
app.post("/salary/calculate", requireAuth, (req: AuthenticatedRequest, res: Response) => {
  const { actualDutyHours, config, otherEarnings = 0, advanceDeduction = 0 } = req.body || {};
  if (typeof actualDutyHours !== "number" || !config) {
    res.status(400).json({ error: "actualDutyHours and config are required" });
    return;
  }
  res.json(calculateDutySalaryBackend(actualDutyHours, config, otherEarnings, advanceDeduction));
});

// 7. Idempotent Payment API (Prevents duplicate payments)
app.post("/payments/process", requireAuth, requireAdmin, async (req: AuthenticatedRequest, res: Response) => {
  const {
    driverUid,
    driverName,
    monthKey,
    sessionId = "",
    baseAmount = 0,
    foodAllowance = 0,
    overtimeAmount = 0,
    otherEarnings = 0,
    advanceDeducted = 0,
    paymentMethod = "UPI",
    referenceNumber = "",
  } = req.body || {};

  if (!driverUid || !monthKey) {
    res.status(400).json({ error: "driverUid and monthKey are required" });
    return;
  }

  const paymentId = sessionId ? `pay_sess_${sessionId}` : `pay_month_${driverUid}_${monthKey}`;
  const paymentRef = db.collection("payments").doc(paymentId);
  const netAmount = Math.max(0, baseAmount + foodAllowance + overtimeAmount + otherEarnings - advanceDeducted);
  const now = admin.firestore.FieldValue.serverTimestamp();

  await db.runTransaction(async (tx) => {
    const snap = await tx.get(paymentRef);
    if (snap.exists && snap.get("status") === "PAID") {
      throw new Error("Duplicate payment prevented");
    }
    tx.set(paymentRef, {
      driverUid,
      driverName: String(driverName || "Driver"),
      monthKey,
      sessionId,
      baseAmount,
      foodAllowance,
      overtimeAmount,
      otherEarnings,
      advanceDeducted,
      netAmount,
      paymentMethod,
      referenceNumber,
      status: "PAID",
      paidAtEpochMs: Date.now(),
      processedByUid: req.user!.uid,
      createdAt: now,
      updatedAt: now,
    });
  });

  res.status(201).json({ paymentId, netAmount });
});

export const api = functions.region("asia-southeast1").https.onRequest(app);
