# Google Play Release, Staged Rollout, Pre-Launch Report & Low-RAM Verification Guide

## 1. Release Build, R8 Shrinking & Size Budget (< 30 MB)
- `app/build.gradle.kts` enables `isMinifyEnabled = true` and `isShrinkResources = true` on `release`, plus App Bundle splits (`language`, `density`, `abi`).
- Build the signed Android App Bundle (`.aab`) cleanly in CI (`/.github/workflows/release-aab.yml`) or locally when signing environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) are configured:
  ```bash
  ./gradlew :app:bundleRelease
  ```
- Inspect per-device download size with `bundletool` (target **<= 30 MB** per ABI/density split):
  ```bash
  bundletool build-apks --bundle=app/build/outputs/bundle/release/app-release.aab --output=/tmp/hc.apks --mode=default
  bundletool get-size total --apks=/tmp/hc.apks
  ```
- Verify bundled assets & fonts remain compact:
  - `app/src/main/res/font/`: ~64 KB total (`hind_siliguri.ttf` 35 KB, `plus_jakarta_sans.ttf` 29 KB)
  - `app/src/main/assets/`: ~103 KB total (`disease_knowledge_base.json`, `approved_products.json`, `weather_risk_rules.json`, etc.)

---

## 2. Baseline Profiles & Macrobenchmark
- Static/curated startup rules live in `app/src/main/baseline-prof.txt` and are packaged via `androidx.profileinstaller:profileinstaller:1.4.1`.
- Macrobenchmark module `:benchmark` (`benchmark/src/main/java/com/example/benchmark/ColdStartAndHistoryBenchmark.kt`) benchmarks:
  - `startupCompilationNone` vs `startupBaselineProfile` (`StartupTimingMetric`)
  - `historyScrollBaselineProfile` (`FrameTimingMetric` over `history_list`)
  - `BaselineProfileGenerator.generate` (`@BaselineProfileRule`)
- Run on a rooted/API 33+ physical device or emulator:
  ```bash
  ./gradlew :benchmark:connectedBenchmarkAndroidTest
  ```

---

## 3. Remote Config Safety Nets (Kill Switches)
All production safety flags in `RemoteConfigRepository.kt` have safe in-app defaults and live realtime listeners:
1. `ai_use_templates` (`Boolean`, default `false`): toggles template-backed Gemini prompts if prompt schema drift occurs.
2. `weather_alerts_enabled` (`Boolean`, default `true`): remotely disables daily weather alerts & live weather fetching if MET Norway or scoring rules need emergency throttling.
3. `new_ui_enabled` (`Boolean`, default `true`): remotely disables the enhanced Home `Today` card (`HomeTodayCard`) and falls back to the classic compact scan/history layout if a regression surfaces in production.
4. `ai_primary_model` / `ai_fallback_model`: allow instant server-side Gemini model switching without shipping an APK update.

Play In-App Updates (`InAppUpdateCoordinator.kt` backed by `com.google.android.play:app-update-ktx`) prompts users non-blockingly (`FLEXIBLE`) after staleness/priority thresholds or via `IMMEDIATE` for `updatePriority >= 4`.

---

## 4. Staged Rollout Plan
1. **Internal Testing Track** (team devices + 2–3 GB RAM phone): verify Google Sign-In with Play App Signing SHA-1/SHA-256, Firebase App Check Play Integrity/reCAPTCHA token exchange, CameraX capture, Offline Queue + Sync, and Account Deletion.
2. **Closed Track + Play Pre-Launch Report**:
   - Upload signed `.aab` to Closed Testing; inspect automated **Play Pre-Launch Report** across Android API 24–36 devices (crashes, ANRs, accessibility scanner, security warnings).
   - Provide Play Console test credentials or Robo script if automated crawler must pass Google Sign-In.
3. **Production Staged Rollout**:
   - **Stage 1 (5% for 48h):** Monitor Crashlytics crash-free users (>= 99.5%), ANR rate (< 0.47%), and cold-start metrics.
   - **Stage 2 (20% for 48h):** Verify WorkManager sync & daily weather alerts across carriers/low-end OEMs.
   - **Stage 3 (50% for 24h):** Confirm Firestore read/write quotas & Gemini error rates remain healthy.
   - **Stage 4 (100%):** Full release; for urgent hotfixes, push new version with `inAppUpdatePriority = 4` to trigger Play In-App Update prompt.

---

## 5. Low-RAM (2–3 GB) Device Verification Checklist
- Launch cold start with cleared app data & kill process from recents -> measure TTID < 1.5s, memory PSS steady under 180 MB.
- Scroll `History` (50+ cached scans with 200px thumbnails) and `Farms & Guide` -> verify smooth 60fps scrolling & bounded 50 MB disk image LRU cache (`ScanImageCodec`).
- Open CameraX Guided Capture + trigger AI Scan + switch to Nearby OSM Map -> verify `inSampleSize` bitmap decode & tile eviction prevent `OutOfMemoryError` on 2–3 GB RAM phones.
- Test Bangla font scale `1.0x`, `1.3x`, and `2.0x` in Light and Dark themes.
