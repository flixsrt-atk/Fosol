#!/usr/bin/env node
/**
 * Phase 4.6 Debug Eval Set Exporter
 *
 * Exports a diagnostic evaluation dataset strictly from user feedback documents
 * where `photoConsent === true`. Scans without explicit consent are never exported.
 *
 * Usage (with Firebase Admin credentials via GOOGLE_APPLICATION_CREDENTIALS or emulator):
 *   node scripts/export_consented_eval.mjs --out eval_dataset.json [--database healthy-cropping-db]
 */

import fs from "node:fs";
import path from "node:path";

async function main() {
  const args = process.argv.slice(2);
  let outPath = "consented_eval_dataset.json";
  let databaseId = "(default)";

  for (let i = 0; i < args.length; i++) {
    if (args[i] === "--out" && args[i + 1]) outPath = args[++i];
    if (args[i] === "--database" && args[i + 1]) databaseId = args[++i];
  }

  let admin;
  try {
    admin = await import("firebase-admin");
  } catch (err) {
    console.error("firebase-admin is required to run this export script: npm i -D firebase-admin");
    process.exit(1);
  }

  if (admin.apps.length === 0) {
    admin.initializeApp();
  }
  const db = admin.firestore();
  if (databaseId && databaseId !== "(default)" && typeof db.settings === "function") {
    db.settings({ databaseId });
  }

  // Query ONLY feedback documents with explicit opt-in photoConsent === true
  const feedbackSnap = await db
    .collectionGroup("feedback")
    .where("photoConsent", "==", true)
    .get();

  const evalRows = [];
  for (const fbDoc of feedbackSnap.docs) {
    const fb = fbDoc.data();
    if (fb.photoConsent !== true) continue; // strict double guard
    const userId = fb.userId;
    const scanId = fb.scanId;
    if (!userId || !scanId) continue;

    const scanRef = db.collection("users").doc(userId).collection("scans").doc(scanId);
    const [scanSnap, mediaSnap] = await Promise.all([
      scanRef.get(),
      scanRef.collection("media").doc("main").get(),
    ]);
    if (!scanSnap.exists) continue;
    const scan = scanSnap.data() || {};
    const imageBase64 =
      (mediaSnap.exists ? mediaSnap.data()?.imageBase64 : null) ||
      scan.imageBase64 ||
      scan.thumbBase64 ||
      null;

    if (!imageBase64) continue;

    evalRows.push({
      feedbackId: fbDoc.id,
      scanId,
      predictedCropType: scan.cropType || null,
      predictedDiseaseName: scan.diseaseName || null,
      predictedStatus: scan.healthStatus || null,
      verdict: fb.verdict,
      correctCropId: fb.correctCropId || null,
      correctDiseaseId: fb.correctDiseaseId || null,
      photoConsent: true,
      imageBase64,
    });
  }

  const resolvedOut = path.resolve(outPath);
  fs.writeFileSync(
    resolvedOut,
    JSON.stringify(
      {
        exportedAt: new Date().toISOString(),
        consentedCount: evalRows.length,
        items: evalRows,
      },
      null,
      2
    ),
    "utf8"
  );

  console.log(`Exported ${evalRows.length} consented eval items to ${resolvedOut}`);
}

main().catch((err) => {
  console.error("Eval export failed:", err);
  process.exit(1);
});
