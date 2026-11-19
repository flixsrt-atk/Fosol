const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_farmer_123";
const BOB_UID = "bob_farmer_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated user cannot read or write farms or scans", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("farms").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("scans").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("farms")
      .doc("farm_1")
      .set({
        userId: ALICE_UID,
        name: "উত্তর ধানের জমি",
        location: "বগুড়া",
        primaryCrop: "RICE",
        plotCount: 3,
        notes: "",
        createdAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
  );
});

test("Authenticated owner: valid Farm create, list, partial update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const farmsRef = aliceDb.collection("users").doc(ALICE_UID).collection("farms");

  // Empty collection list succeeds (no resource.data reference in allow list)
  await assertSucceeds(farmsRef.get());

  // Valid create payload (matches FarmRepository)
  await assertSucceeds(
    farmsRef.doc("farm_1").set({
      userId: ALICE_UID,
      name: "সবুজ বোরো ধানের জমি",
      location: "বগুড়া",
      primaryCrop: "RICE",
      plotCount: 4,
      notes: "উঁচু জমি",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserving createdAt and userId
  await assertSucceeds(
    farmsRef.doc("farm_1").update({
      name: "নতুন গমের জমি",
      primaryCrop: "WHEAT",
      plotCount: 5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / @DocumentId id field on create
  await assertFails(
    farmsRef.doc("farm_2").set({
      id: "farm_2",
      userId: ALICE_UID,
      name: "Ghost Field Farm",
      location: "Bogura",
      primaryCrop: "POTATO",
      plotCount: 1,
      notes: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject immutable createdAt mutation on update
  await assertFails(
    farmsRef.doc("farm_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp (> request.time)
  await assertFails(
    farmsRef.doc("farm_3").set({
      userId: ALICE_UID,
      name: "Future Farm",
      location: "Rajshahi",
      primaryCrop: "WHEAT",
      plotCount: 2,
      notes: "",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Owner delete succeeds
  await assertSucceeds(farmsRef.doc("farm_1").delete());
});

test("Authenticated owner: valid Scan create (with and without optional farm fields), list, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const scansRef = aliceDb.collection("users").doc(ALICE_UID).collection("scans");

  // Scan without optional farm fields (filtered out via Kotlin filterValues)
  await assertSucceeds(
    scansRef.doc("scan_1").set({
      userId: ALICE_UID,
      cropType: "RICE",
      cropDisplayName: "ধান",
      diseaseName: "ধানের ব্লাস্ট রোগ",
      scientificName: "Pyricularia oryzae",
      healthStatus: "MILD",
      confidencePercent: 88,
      summary: "পাতায় চোখের আকৃতির ছাই রঙের দাগ দেখা যাচ্ছে।",
      symptoms: ["পাতায় চোখের মতো দাগ"],
      immediateActions: ["সুষম পটাশ সার ব্যবহার করুন"],
      preventionTips: ["ইউরিয়া সার পরিমিত দিন"],
      languageCode: "bn",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Scan with optional farmId and farmName
  await assertSucceeds(
    scansRef.doc("scan_2").set({
      userId: ALICE_UID,
      cropType: "WHEAT",
      cropDisplayName: "গম",
      farmId: "farm_1",
      farmName: "দিনাজপুর গমের মাঠ",
      diseaseName: "সুস্থ শীষ",
      scientificName: "",
      healthStatus: "HEALTHY",
      confidencePercent: 95,
      summary: "গম গাছ সম্পূর্ণ সুস্থ আছে।",
      symptoms: [],
      immediateActions: ["নিয়মিত পরিচর্যা চালিয়ে যান"],
      preventionTips: ["পানি নিষ্কাশন ঠিক রাখুন"],
      languageCode: "bn",
      createdAt: created,
      updatedAt: created,
    })
  );

  // List scans succeeds
  await assertSucceeds(scansRef.get());

  // Update farm link on scan
  await assertSucceeds(
    scansRef.doc("scan_1").update({
      farmId: "farm_1",
      farmName: "বগুড়া ধানের জমি",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid healthStatus enum
  await assertFails(
    scansRef.doc("scan_3").set({
      userId: ALICE_UID,
      cropType: "POTATO",
      cropDisplayName: "আলু",
      diseaseName: "Test",
      scientificName: "",
      healthStatus: "CRITICAL_UNKNOWN",
      confidencePercent: 80,
      summary: "Test",
      symptoms: [],
      immediateActions: [],
      preventionTips: [],
      languageCode: "bn",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid cropType enum
  await assertFails(
    scansRef.doc("scan_4").set({
      userId: ALICE_UID,
      cropType: "UNKNOWN_CROP",
      cropDisplayName: "Unknown",
      diseaseName: "Test",
      scientificName: "",
      healthStatus: "MILD",
      confidencePercent: 80,
      summary: "Test",
      symptoms: [],
      immediateActions: [],
      preventionTips: [],
      languageCode: "bn",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(scansRef.doc("scan_1").delete());
});

test("Cross-user isolation: Alice cannot read, list, create, update, or delete Bob's farms or scans", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const bobDb = context.firestore().collection("users").doc(BOB_UID);
    const created = new Date(Date.now() - 10000);
    await bobDb.collection("farms").doc("bob_farm").set({
      userId: BOB_UID,
      name: "Bob Farm",
      location: "Rangpur",
      primaryCrop: "POTATO",
      plotCount: 2,
      notes: "",
      createdAt: created,
      updatedAt: created,
    });
    await bobDb.collection("scans").doc("bob_scan").set({
      userId: BOB_UID,
      cropType: "VEGETABLES",
      cropDisplayName: "Vegetables",
      diseaseName: "Healthy",
      scientificName: "",
      healthStatus: "HEALTHY",
      confidencePercent: 92,
      summary: "Looks healthy.",
      symptoms: [],
      immediateActions: [],
      preventionTips: [],
      languageCode: "en",
      createdAt: created,
      updatedAt: created,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobFarms = aliceDb.collection("users").doc(BOB_UID).collection("farms");
  const bobScans = aliceDb.collection("users").doc(BOB_UID).collection("scans");

  await assertFails(bobFarms.get());
  await assertFails(bobFarms.doc("bob_farm").get());
  await assertFails(bobFarms.doc("bob_farm").update({ name: "Hijacked", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(bobFarms.doc("bob_farm").delete());

  await assertFails(bobScans.get());
  await assertFails(bobScans.doc("bob_scan").get());
  await assertFails(bobScans.doc("bob_scan").delete());
});
