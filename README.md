# SyncFlow

**Package / Application ID:** `com.aistudio.vestia.qrxmzk`  
**Platform:** Android (Kotlin, Jetpack Compose, Material 3, Room SQLite, Google Filament 3D, Firebase)

SyncFlow is a privacy-first digital wardrobe and 3D styling application designed with a hybrid local-first and cloud-synced architecture. Garment photographs and daily catalogs remain stored privately on the user's device, while account identity, style preferences, and saved outfit combinations are securely synchronized via Firebase.

---

## Privacy Policy

This **Privacy Policy** outlines how **SyncFlow** collects, processes, stores, and protects user information in compliance with App Store Privacy Nutrition Labels, Google Play Data Safety requirements, and GDPR. A standalone end-user HTML policy ready for web hosting is also provided in [`play_store/privacy_policy.html`](play_store/privacy_policy.html).

### 1. Google Sign-In & Authentication

- **How SyncFlow Uses Google Sign-In:** SyncFlow uses official Google Sign-In via Android Jetpack `CredentialManager` (`GetSignInWithGoogleOption` and `GetGoogleIdOption`) federated with **Firebase Authentication**.
- **Information Collected:**
  - Display Name
  - Email Address
  - Unique Firebase User ID (`uid`)
- **Purpose of Processing:** Used solely to authenticate the user session, personalize the user's profile, and enforce strict per-user access isolation on cloud-synced records.
- **No Ad Tracking or Sale of Data:** SyncFlow does not contain advertising SDKs, does not collect Advertising IDs, and never sells, rents, or shares identity data with third-party marketers or data brokers.

### 2. Cloud Firestore Data Storage

- **What SyncFlow Stores in Firestore:** Only lightweight, structured text metadata scoped strictly under the authenticated user's path (`users/{uid}`):
  - **Style Profile (`users/{uid}`):** Display name, email, color-season profile, silhouette preference, mannequin model, manually selected weather city name, and notification reminder preferences.
  - **Saved Outfit Combinations (`users/{uid}/outfits/{outfitId}`):** Outfit title, occasion, constituent garment IDs, CIEDE2000 color harmony score, weather summary, and wear count.
  - **Notification Log (`users/{uid}/notifications/{notificationId}`):** Title, message body, category, and read status for Daily Look and garment-care alerts.
- **What SyncFlow Never Uploads to Firestore:** Garment photographs, segmented cutout images, full-body try-on photos, and local wear-diary entries are **never** uploaded to Firestore or cloud file storage.

### 3. Local Photo Management & On-Device Storage

- **100% On-Device Photo Storage:**
  - All garment records (`local_garments`) and calendar wear-diary entries (`outfit_calendar_entries`) are persisted exclusively on the user's device using **Room SQLite**.
  - Garment cutout PNGs (`filesDir/cutouts/`) and optional full-body try-on images (`filesDir/atelier/`) are stored inside SyncFlow's private application sandbox directory, inaccessible to other apps.
  - Deleting a garment or deleting an account immediately removes the associated local image files and SQLite records from device storage.
- **On-Device Image Processing:**
  - Automatic background removal is executed locally on-device using **Google ML Kit Subject Segmentation**, with optional manual refinement via the built-in touch eraser. Photos are never sent to external servers for cutout generation.
- **Zero Broad Storage Permissions:**
  - SyncFlow does **not** request `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, or `READ_MEDIA_VIDEO`.
  - Image selection uses the privacy-preserving Android Photo Picker (`PickVisualMedia` and `PickMultipleVisualMedia`).
  - Camera capture uses the system camera intent (`TakePicture`) scoped via a private `FileProvider`.
  - Local ZIP backup and restore uses the Android Storage Access Framework (`CreateDocument` / `OpenDocument`) with strict Zip Slip path-traversal protection.

### 4. AI API & External Service Usage

- **On-Demand AI Processing (Firebase AI Logic / Gemini API):**
  - SyncFlow invokes cloud AI **strictly on-demand** only when the user explicitly triggers an AI-assisted feature:
    1. **Auto-Cataloging & Batch Photo Tagging:** Transmits the user-selected garment image over encrypted HTTPS solely to extract structured metadata (category, fabric, color, formality, and style/season tags).
    2. **In-Store Shopping Verdict:** Transmits a user-captured store garment photo alongside a text-only summary of existing wardrobe metadata to evaluate styling compatibility.
    3. **Personal Stylist AI Chat:** Transmits the user's text prompt and text-only wardrobe attributes (never wardrobe images) to generate tailored outfit advice.
  - No passive background image scanning occurs; all core wardrobe, 3D mannequin, and calendar features operate without requiring AI photo transmission.
- **Weather Forecasts (Open-Meteo API):**
  - Sends only the manually selected city name/coordinates to retrieve weather forecasts for daily look and travel packing recommendations. SyncFlow does **not** request or collect GPS or device location permissions.

### 5. Data Security Practices & App Store Compliance

- **Encryption in Transit:** All network communication with Firebase Authentication, Cloud Firestore, Firebase AI Logic, and Open-Meteo is encrypted in transit using HTTPS/TLS.
- **Zero-Trust Access Control:** Cloud Firestore is locked down with strict default-deny security rules (`firestore.rules`) requiring `request.auth != null && request.auth.uid == userId`, document ID validation, and field-level schema enforcement on every read, write, and delete.
- **App Attestation & Abuse Prevention:** **Firebase App Check** is initialized at application launch to ensure backend requests originate only from authentic SyncFlow installations.
- **Release Hardening:** Production release builds enforce R8 code shrinking and resource optimization (`isMinifyEnabled = true`, `isShrinkResources = true`) with dedicated keep rules (`app/proguard-rules.pro`) and zero debug/preview authentication bypasses.
- **Data Portability & Immediate In-App Account Deletion:**
  - **Export / Backup:** Users can export and restore their complete local wardrobe, cutouts, and calendar at any time as a `.zip` archive via **Atelier → Backup & Portabilità**.
  - **Permanent Account Deletion:** In full compliance with App Store and Google Play account deletion policies, users can permanently delete their account and all associated data inside the app via **Atelier → Privacy & Gestione Account → Elimina Account e Tutti i Dati**. This irreversibly deletes all local Room SQLite rows, local cutout/body image files, Firestore subcollections (`outfits`, `notifications`, `garments`), the root `users/{uid}` document, and the Firebase Authentication account.
  - **In-App Disclosure:** Users can inspect SyncFlow's Privacy Policy both prior to authentication on the sign-in screen and at any time within app settings.

---

## App Store / Play Store Privacy Summary

| Data Type | Purpose | Storage Location | Shared w/ 3rd Parties | Encrypted in Transit | User Control |
| --- | --- | --- | --- | --- | --- |
| **Name, Email, User ID** | Google Sign-In & account management | Firebase Auth & Firestore (`users/{uid}`) | No | Yes (TLS) | In-app account deletion |
| **Garment & Try-On Photos** | Local wardrobe catalog, 3D textures, optional on-demand AI tagging | **Local device sandbox only** (transient encrypted call only on explicit AI request) | No | Yes (TLS) | Local delete, ZIP export, or account deletion |
| **Style Profile & Saved Outfits** | Personalization & cross-session sync | Firestore (`users/{uid}/outfits`) | No | Yes (TLS) | Editable & deletable in-app |
| **Precise / Coarse Location (GPS)** | Not collected | N/A | No | N/A | Manual city name selection only |
| **Advertising / Tracking Data** | Not collected | N/A | No | N/A | Zero ad SDKs or trackers |

---

## Store Submission Resources

Prepared store-compliance materials in `/play_store/`:
- [`play_store/privacy_policy.html`](play_store/privacy_policy.html) — Standalone HTML Privacy Policy ready for public hosting.
- [`play_store/DATA_SAFETY_GUIDE.md`](play_store/DATA_SAFETY_GUIDE.md) — Questionnaire guide for Data Safety, Play App Signing SHA-1/SHA-256 setup, and Closed Testing.
- [`play_store/STORE_LISTING_IT.md`](play_store/STORE_LISTING_IT.md) — Policy-compliant store metadata and screenshot storyboard.
- [`play_store/feature_graphic_1024x500.png`](play_store/feature_graphic_1024x500.png) — Store Feature Graphic (1024×500 px).
