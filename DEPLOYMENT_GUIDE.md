# AKBAR DRIVER PRO — Architecture, Setup & Deployment Guide

Owner: **Akbar Khan** (Age 32, Mobile: `8144268950`)

## 1. Architecture Overview
- **Android Client (`app/`)**: Kotlin + Jetpack Compose + Material 3 adaptive UI (mobile, foldable, tablet/desktop `NavigationRail`), CameraX speedometer capture, `FusedLocationProviderClient` + `LocationTrackingService` foreground GPS tracking, offline-enabled Cloud Firestore SDK (`PersistentCacheSettings`), and Jetpack Credential Manager Google Sign-In.
- **Cloud Database & Security (`firestore.rules`, `firebase-blueprint.json`)**: Zero-trust Firestore Security Rules protecting all 12 collections: `admins`, `drivers`, `vehicles`, `salaryConfigurations`, `dutySessions`, `attendance`, `gpsLocations`, `speedometerPhotos`, `payments`, `advances`, `monthlyReports`, `auditLogs`.
- **Cloud Functions Backend (`backend/`)**: TypeScript Express REST API (`asia-southeast1`) implementing Admin/Driver RBAC middleware, Duty Start/End transactions, server-side salary & overtime calculations, GPS ingestion, and duplicate-payment prevention.

## 2. Firebase & Google Maps Configuration
1. **Firebase Project**: Provisioned via AI Studio (`gen-lang-client-0611267468`, database ID `ai-studio-android-akbardri-ef4d8fa5-efc3-4980-9ec0-d5f5d182a036` in `app/src/main/res/values/firebase_applet_config.xml`).
2. **Firebase Storage (Optional for Full-Resolution Archives)**:
   - Speedometer photos are compressed to `< 400 KB` JPEG and stored directly in Firestore (`speedometerPhotos.photoBase64`) so capture & Admin display work out of the box.
   - To also archive raw full-resolution images in Firebase Storage, enable **Storage** in the Firebase Console (`https://console.firebase.google.com/project/gen-lang-client-0611267468/storage`).
3. **Google Maps API Key**:
   - The app includes a built-in interactive Jetpack Compose Live GPS Telemetry Canvas + one-tap external Google Maps coordinate launcher.
   - To configure a Google Maps Platform API key without exposing it in source code, open the **Secrets panel in AI Studio** and set `MAPS_API_KEY` (documented in `.env.example`).

## 3. Deploying Cloud Functions & Security Rules
```bash
# 1. Deploy Firestore security rules
firebase deploy --only firestore:rules

# 2. Build & deploy the Node.js TypeScript backend API
cd backend
npm install
npm run build
firebase deploy --only functions
```

## 4. REST API Endpoints (`backend/src/index.ts`)
All endpoints require `Authorization: Bearer <Firebase_ID_Token>`:
- `GET /auth/me` — Returns verified user profile & admin status
- `POST /drivers/register` — Registers a driver profile
- `POST /duty/start` — Atomically starts a duty session & marks driver ON DUTY
- `POST /duty/end` — Validates odometer, computes hours/overtime/salary, and closes duty
- `POST /gps/update` — Records real timestamped GPS telemetry
- `POST /salary/calculate` — Server-side salary, food allowance, and half-hour overtime calculation
- `POST /payments/process` — Admin-only idempotent payout creation (blocks duplicate payments)

## 5. Android Packaging & Testing
```bash
# Run Firestore security rules unit tests (with Firestore emulator on port 8085)
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js

# Run Kotlin & Robolectric unit tests
gradle :app:testDebugUnitTest

# Build Debug APK / Release AAB
gradle :app:assembleDebug
gradle :app:bundleRelease
```
