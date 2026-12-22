# Google Play Data Safety Form Answers — সুস্থ ফসল (`com.aistudio.applet.ogpivl`)

This document maps the exact codebase data flows in `সুস্থ ফসল` directly to the Google Play Console **Data safety** declaration fields.

---

## 1. Overview Questions

| Question | Answer | Evidence in Code |
|---|---|---|
| Does your app collect or share any of the required user data types? | **Yes** | Google Sign-In, Firestore user records, Gemini AI image analysis, Analytics/Crashlytics, optional coarse location. |
| Is all of the user data collected by your app encrypted in transit? | **Yes** | All network endpoints use HTTPS/TLS (Firebase SDK, MET Norway `https://api.met.no`, Overpass `https://overpass-api.de`, OSM tiles `https://tile.openstreetmap.org`). |
| Which of the following methods of account creation does your app support? | **OAuth (Google Sign-In)** | `CredentialManager` + `GetSignInWithGoogleOption` -> Firebase Authentication (`AuthHelpers.kt`). |
| Delete account URL (in-app + web link required) | **Yes** (In-app + Web: `https://healthycropping.app/account-deletion.html`) | In-app `"Account & data"` deletes Firestore `/farms`, `/scans` + `/media`, `/reminders`, `/plans`, `/feedback`, Room/DataStore/cache, and Firebase Auth account after re-auth. |

---

## 2. Data Types Collected

### A. Personal Info
- **Name** & **Email address** & **User IDs (Firebase UID)**
  - **Collected**: Yes
  - **Shared**: No (isolated per `uid` via `firestore.rules`)
  - **Ephemeral**: No (stored in Firebase Auth; UID keys Firestore/Room records)
  - **Required / Optional**: Required for signed-in cloud features (`Account management`, `App functionality`)
  - **Purposes**: App functionality, Account management, Fraud prevention & security (App Check + security rules)

### B. Photos and Videos
- **Photos (Crop & leaf images)**
  - **Collected**: Yes (User-initiated capture via CameraX / Photo Picker)
  - **Shared**: Processed transiently by **Google Gemini via Firebase AI Logic** (`CropAiRepository.kt`) for diagnosis/follow-up; stored in user's private Firestore subcollection (`/users/{uid}/scans/{scanId}/media/main`) and thumbnail in scan doc. Feedback photos are stored in `/feedback` *only* when the farmer explicitly checks photo consent.
  - **Ephemeral**: No (saved in user Scan History until deleted by scan delete or account deletion)
  - **Required / Optional**: Optional (app only analyzes photos when user initiates a scan)
  - **Purposes**: App functionality (Crop disease diagnosis & recovery comparison)

### C. Location
- **Approximate location** (and optional runtime **Precise location** if farmer grants `ACCESS_FINE_LOCATION` on Nearby screen; coordinates are coarsened via `LocationPrivacy.coarsenLatLon` before persisting or querying weather)
  - **Collected**: Yes (only when user opens Nearby or enables farm weather checks; coarsened to ~1 km)
  - **Shared**: Coarsened lat/lon (max 4 decimal places) sent to **MET Norway** (`https://api.met.no`, `WeatherRepository.kt`) for forecast and **OpenStreetMap Overpass API** (`NearbyLocatorService.kt`) for nearby agro dealers / DAE offices.
  - **Ephemeral**: Weather/nearby queries are ephemeral server calls; coarsened label/coordinates saved only inside user's farm/scan records if user saves a farm/scan.
  - **Required / Optional**: Optional (farmers can manually type District/Upazila without granting GPS permission)
  - **Purposes**: App functionality (Weather spray-risk advisories & nearby agriculture support locator)

### D. App Activity & App Info and Performance
- **Crash logs** & **Diagnostics** & **App interactions** (Firebase Crashlytics & PII-free Firebase Analytics `AnalyticsEvents.kt` — e.g., `scan_completed`, `trust_level_logged` with no PII/photos)
  - **Collected**: Yes
  - **Shared**: No third-party ad/broker sharing; processed by Google Firebase on behalf of developer.
  - **Ephemeral**: No
  - **Required / Optional**: Collected automatically (can be paired with Consent Mode if expanding jurisdictions).
  - **Purposes**: Analytics, Fraud prevention / security / compliance (Crashlytics & App Check).

---

## 3. Items Explicitly NOT Collected / NOT Shared
- **No Financial info, Contacts, Calendar, Messages, Health/Fitness, Web browsing, or Advertising IDs (`AD_ID`)**.
- **No Data Sold** to third parties or used for **Advertising / Marketing**.
- **No Broad Storage Permissions**: Uses `ActivityResultContracts.PickVisualMedia` (zero-permission Android Photo Picker) and app-private `FileProvider` URIs—never requests `READ_EXTERNAL_STORAGE` or `READ_MEDIA_IMAGES`.
