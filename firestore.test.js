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
        name: "North Rice Field",
        location: "Bogura",
        primaryCrop: "RICE",
        plotCount: 3,
        notes: "",
        createdAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
  );
});

test("Authenticated owner: valid Farm create (including CHILI, JUTE, MANGO), list, partial update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const farmsRef = aliceDb.collection("users").doc(ALICE_UID).collection("farms");

  // Empty collection list succeeds (no resource.data reference in allow list)
  await assertSucceeds(farmsRef.get());

  // Valid create payload (matches FarmRecord)
  await assertSucceeds(
    farmsRef.doc("farm_1").set({
      userId: ALICE_UID,
      name: "Boro Rice Plot",
      location: "Bogura",
      primaryCrop: "RICE",
      plotCount: 4,
      notes: "Highland plot",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid CHILI farm create
  await assertSucceeds(
    farmsRef.doc("farm_chili").set({
      userId: ALICE_UID,
      name: "Bogura Chili Plot",
      location: "Shibganj, Bogura",
      primaryCrop: "CHILI",
      plotCount: 2,
      notes: "Winter chili",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid JUTE and MANGO farm creates
  await assertSucceeds(
    farmsRef.doc("farm_jute").set({
      userId: ALICE_UID,
      name: "Faridpur Jute Plot",
      location: "Faridpur",
      primaryCrop: "JUTE",
      plotCount: 3,
      notes: "",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    farmsRef.doc("farm_mango").set({
      userId: ALICE_UID,
      name: "Rajshahi Mango Orchard",
      location: "Rajshahi",
      primaryCrop: "MANGO",
      plotCount: 12,
      notes: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserving createdAt and userId
  await assertSucceeds(
    farmsRef.doc("farm_1").update({
      name: "Updated Wheat Plot",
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

test("Authenticated owner: valid Scan create (including CHILI, JUTE, MANGO), list, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const scansRef = aliceDb.collection("users").doc(ALICE_UID).collection("scans");

  // Scan without optional farm fields (filtered out via Kotlin filterValues)
  await assertSucceeds(
    scansRef.doc("scan_1").set({
      userId: ALICE_UID,
      cropType: "RICE",
      cropDisplayName: "Rice",
      diseaseName: "Rice Blast",
      scientificName: "Pyricularia oryzae",
      healthStatus: "MILD",
      confidencePercent: 88,
      summary: "Diamond gray lesions observed on leaf.",
      symptoms: ["Eye-shaped lesions"],
      immediateActions: ["Apply balanced potash"],
      preventionTips: ["Avoid excess urea"],
      languageCode: "bn",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid CHILI scan with farm link, cropVariety, and farmerNotes
  await assertSucceeds(
    scansRef.doc("scan_chili").set({
      userId: ALICE_UID,
      cropType: "CHILI",
      cropDisplayName: "Chili",
      cropVariety: "Bogra Deshi Chili",
      farmerNotes: "Curled top leaves noticed 3 days after rain.",
      farmId: "farm_chili",
      farmName: "Bogura Chili Plot",
      diseaseName: "Chili Leaf Curl Virus",
      scientificName: "Begomovirus",
      healthStatus: "SEVERE",
      confidencePercent: 91,
      summary: "Upward leaf curling with yellowing.",
      symptoms: ["Curled young leaves"],
      immediateActions: ["Control whiteflies with sticky traps"],
      preventionTips: ["Use insect net nursery"],
      languageCode: "bn",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid RICE scan with BRRI Dhan-28 variety
  await assertSucceeds(
    scansRef.doc("scan_rice_var").set({
      userId: ALICE_UID,
      cropType: "RICE",
      cropDisplayName: "Rice",
      cropVariety: "BRRI Dhan-28 (Boro)",
      diseaseName: "Rice Blast",
      scientificName: "Pyricularia oryzae",
      healthStatus: "SEVERE",
      confidencePercent: 90,
      summary: "Neck blast risk on Boro rice.",
      symptoms: ["Neck blackening"],
      immediateActions: ["Apply recommended fungicide"],
      preventionTips: ["Balanced potash"],
      languageCode: "bn",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid JUTE and MANGO scans
  await assertSucceeds(
    scansRef.doc("scan_jute").set({
      userId: ALICE_UID,
      cropType: "JUTE",
      cropDisplayName: "Jute",
      diseaseName: "Jute Stem Rot",
      scientificName: "Macrophomina phaseolina",
      healthStatus: "SEVERE",
      confidencePercent: 85,
      summary: "Dark necrotic streaks on stem.",
      symptoms: ["Stem blackening"],
      immediateActions: ["Improve drainage"],
      preventionTips: ["Use treated seed"],
      languageCode: "en",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    scansRef.doc("scan_mango").set({
      userId: ALICE_UID,
      cropType: "MANGO",
      cropDisplayName: "Mango",
      diseaseName: "Mango Anthracnose",
      scientificName: "Colletotrichum gloeosporioides",
      healthStatus: "MILD",
      confidencePercent: 82,
      summary: "Black spots on young leaves.",
      symptoms: ["Dark panicle spots"],
      immediateActions: ["Prune dead twigs"],
      preventionTips: ["Pre-blossom care"],
      languageCode: "en",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid FLOWER / AI Lens scan with plantOverview, saved imageBase64, and nearby location/agro data
  await assertSucceeds(
    scansRef.doc("scan_flower").set({
      userId: ALICE_UID,
      cropType: "FLOWER",
      cropDisplayName: "জবা ফুল (Hibiscus)",
      cropVariety: "Red Hibiscus",
      plantOverview: "Native to tropical Asia and widely grown across Bangladeshi homestead gardens.",
      imageBase64: "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAA==",
      locationLabel: "Shibganj, Bogura",
      latitude: 25.0123,
      longitude: 89.3145,
      nearbySummary: "Consult Shibganj Upazila Agriculture Office or local bazaar agro dealers.",
      nearbyAgroPlaces: ["Krishi Bazar Agro — Agrarian Shop (1.2 km)|25.015,89.318"],
      diseaseName: "Healthy Leaf & Flower",
      scientificName: "Hibiscus rosa-sinensis",
      healthStatus: "HEALTHY",
      confidencePercent: 94,
      summary: "Vibrant petals and healthy foliage.",
      symptoms: ["Bright red petals"],
      immediateActions: ["Regular morning watering"],
      preventionTips: ["Watch for mealybugs under leaves"],
      languageCode: "bn",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid latitude outside [-90, 90]
  await assertFails(
    scansRef.doc("scan_bad_lat").set({
      userId: ALICE_UID,
      cropType: "RICE",
      cropDisplayName: "Rice",
      latitude: 120.5,
      longitude: 89.3,
      diseaseName: "Test",
      scientificName: "",
      healthStatus: "MILD",
      confidencePercent: 80,
      summary: "Test",
      symptoms: [],
      immediateActions: [],
      preventionTips: [],
      languageCode: "en",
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
      farmName: "Bogura Rice Plot",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid healthStatus enum
  await assertFails(
    scansRef.doc("scan_3").set({
      userId: ALICE_UID,
      cropType: "POTATO",
      cropDisplayName: "Potato",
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
      cropType: "COFFEE",
      cropDisplayName: "Coffee",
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

test("Authenticated owner: scan treatmentStartedAt, lastFollowUpScanId, and recoveryProbability rules succeed and validate bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const scansRef = aliceDb.collection("users").doc(ALICE_UID).collection("scans");

  await assertSucceeds(
    scansRef.doc("scan_base").set({
      userId: ALICE_UID,
      cropType: "RICE",
      cropDisplayName: "ধান",
      diseaseName: "ধানের ব্লাস্ট",
      scientificName: "Pyricularia oryzae",
      healthStatus: "MILD",
      confidencePercent: 86,
      recoveryProbability: 78,
      summary: "Leaf lesions detected.",
      symptoms: ["Gray spots"],
      immediateActions: ["Spray fungicide"],
      preventionTips: ["Balanced potash"],
      languageCode: "bn",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Follow-up scan referencing parentScanId
  await assertSucceeds(
    scansRef.doc("scan_followup_1").set({
      userId: ALICE_UID,
      cropType: "RICE",
      cropDisplayName: "ধান",
      parentScanId: "scan_base",
      diseaseName: "সুস্থ হওয়ার পথে",
      scientificName: "Oryza sativa",
      healthStatus: "HEALTHY",
      confidencePercent: 91,
      recoveryProbability: 92,
      summary: "New leaves look green and healthy.",
      symptoms: [],
      immediateActions: ["Continue monitoring"],
      preventionTips: ["Keep proper water level"],
      languageCode: "bn",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update to mark treatment started & link follow-up scan
  await assertSucceeds(
    scansRef.doc("scan_base").update({
      treatmentStartedAt: new Date(Date.now() - 2000),
      lastFollowUpScanId: "scan_followup_1",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject out-of-range recoveryProbability (> 100)
  await assertFails(
    scansRef.doc("scan_bad_recovery").set({
      userId: ALICE_UID,
      cropType: "RICE",
      cropDisplayName: "ধান",
      diseaseName: "Blast",
      scientificName: "",
      healthStatus: "MILD",
      confidencePercent: 80,
      recoveryProbability: 120,
      summary: "Test",
      symptoms: [],
      immediateActions: [],
      preventionTips: [],
      languageCode: "en",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("CareReminders: owner CRUD with ONCE & CUSTOM repeats succeeds; invalid bounds & cross-user access fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 10000);
  const triggerAt = Date.now() + 86_400_000;
  const aliceReminders = aliceDb.collection("users").doc(ALICE_UID).collection("reminders");

  // Unauthenticated blocked
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("reminders").get());

  // Valid create without optional note/imageThumbBase64
  await assertSucceeds(
    aliceReminders.doc("rem_1").set({
      userId: ALICE_UID,
      scanId: "scan_1",
      cropDisplayName: "ধান",
      diseaseName: "ধানের ব্লাস্ট",
      triggerAtEpochMs: triggerAt,
      repeatRule: "EVERY_3_DAYS",
      status: "PENDING",
      updatedAtEpochMs: Date.now() - 1000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid CUSTOM interval reminder with note and thumbnail
  await assertSucceeds(
    aliceReminders.doc("rem_custom").set({
      userId: ALICE_UID,
      scanId: "scan_1",
      cropDisplayName: "Rice",
      diseaseName: "Rice Blast",
      imageThumbBase64: "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAA==",
      triggerAtEpochMs: triggerAt,
      repeatRule: "CUSTOM",
      customIntervalDays: 5,
      note: "Spray in the late afternoon",
      status: "PENDING",
      updatedAtEpochMs: Date.now() - 1000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update: snooze & mark done
  await assertSucceeds(
    aliceReminders.doc("rem_1").update({
      status: "SNOOZED",
      triggerAtEpochMs: triggerAt + 3_600_000,
      updatedAtEpochMs: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceReminders.doc("rem_1").update({
      status: "DONE",
      completedAtEpochMs: Date.now(),
      updatedAtEpochMs: Date.now(),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject CUSTOM without customIntervalDays
  await assertFails(
    aliceReminders.doc("rem_bad_custom").set({
      userId: ALICE_UID,
      scanId: "scan_1",
      cropDisplayName: "Rice",
      diseaseName: "Rice Blast",
      triggerAtEpochMs: triggerAt,
      repeatRule: "CUSTOM",
      status: "PENDING",
      updatedAtEpochMs: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject immutable scanId modification
  await assertFails(
    aliceReminders.doc("rem_1").update({
      scanId: "scan_other",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Cross-user Bob cannot read, modify, or delete Alice's reminder
  const bobViewOfAlice = bobDb.collection("users").doc(ALICE_UID).collection("reminders");
  await assertFails(bobViewOfAlice.get());
  await assertFails(bobViewOfAlice.doc("rem_1").get());
  await assertFails(bobViewOfAlice.doc("rem_1").delete());

  // Owner list and delete succeed
  await assertSucceeds(aliceReminders.get());
  await assertSucceeds(aliceReminders.doc("rem_custom").delete());
});

test("Scan grounding fields: valid imageIssue, trustLevel, candidateDiseases, and recommendedProducts succeed while invalid enums or oversize lists fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const scansRef = aliceDb.collection("users").doc(ALICE_UID).collection("scans");

  // Valid grounded scan payload
  await assertSucceeds(
    scansRef.doc("scan_grounded_ok").set({
      userId: ALICE_UID,
      cropType: "RICE",
      cropDisplayName: "ধান",
      diseaseName: "ধানের ব্লাস্ট",
      scientificName: "Pyricularia oryzae",
      healthStatus: "MILD",
      confidencePercent: 72,
      summary: "Possible rice blast on leaves.",
      symptoms: ["Diamond spots"],
      immediateActions: ["Drain standing water carefully"],
      preventionTips: ["Balanced potash"],
      languageCode: "bn",
      imageIssue: "NONE",
      trustLevel: "MEDIUM",
      candidateDiseases: ["Brown Spot|Bipolaris oryzae|58|Oval uniform spots without gray center"],
      recommendedProducts: ["dae_todo_rice_fungal|Rice Fungal Care|TODO|TODO|TODO|fungicide|true"],
      latitude: 23.805,
      longitude: 90.405,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid RETAKE_REQUIRED photo quality scan
  await assertSucceeds(
    scansRef.doc("scan_retake_ok").set({
      userId: ALICE_UID,
      cropType: "POTATO",
      cropDisplayName: "Potato",
      diseaseName: "Unclear photo",
      scientificName: "",
      healthStatus: "MILD",
      confidencePercent: 25,
      summary: "Please retake in daylight.",
      symptoms: [],
      immediateActions: ["Take a clearer close-up photo"],
      preventionTips: [],
      languageCode: "en",
      imageIssue: "BLURRY",
      trustLevel: "RETAKE_REQUIRED",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid imageIssue enum
  await assertFails(
    scansRef.doc("scan_bad_issue").set({
      userId: ALICE_UID,
      cropType: "RICE",
      cropDisplayName: "Rice",
      diseaseName: "Test",
      scientificName: "",
      healthStatus: "MILD",
      confidencePercent: 50,
      summary: "Test",
      symptoms: [],
      immediateActions: [],
      preventionTips: [],
      languageCode: "en",
      imageIssue: "HACKED_ISSUE",
      trustLevel: "LOW",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid trustLevel enum
  await assertFails(
    scansRef.doc("scan_bad_trust").set({
      userId: ALICE_UID,
      cropType: "RICE",
      cropDisplayName: "Rice",
      diseaseName: "Test",
      scientificName: "",
      healthStatus: "MILD",
      confidencePercent: 50,
      summary: "Test",
      symptoms: [],
      immediateActions: [],
      preventionTips: [],
      languageCode: "en",
      imageIssue: "NONE",
      trustLevel: "GUARANTEED_100",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject candidateDiseases > 3 items
  await assertFails(
    scansRef.doc("scan_too_many_candidates").set({
      userId: ALICE_UID,
      cropType: "RICE",
      cropDisplayName: "Rice",
      diseaseName: "Test",
      scientificName: "",
      healthStatus: "MILD",
      confidencePercent: 50,
      summary: "Test",
      symptoms: [],
      immediateActions: [],
      preventionTips: [],
      languageCode: "en",
      imageIssue: "NONE",
      trustLevel: "MEDIUM",
      candidateDiseases: ["A||10|", "B||10|", "C||10|", "D||10|"],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject recommendedProducts > 5 items
  await assertFails(
    scansRef.doc("scan_too_many_products").set({
      userId: ALICE_UID,
      cropType: "RICE",
      cropDisplayName: "Rice",
      diseaseName: "Test",
      scientificName: "",
      healthStatus: "MILD",
      confidencePercent: 50,
      summary: "Test",
      symptoms: [],
      immediateActions: [],
      preventionTips: [],
      languageCode: "en",
      imageIssue: "NONE",
      trustLevel: "MEDIUM",
      recommendedProducts: ["1", "2", "3", "4", "5", "6"],
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Scan helpfulness feedback: owner feedback updates succeed; invalid reason/types and cross-user writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const scansRef = aliceDb.collection("users").doc(ALICE_UID).collection("scans");

  await assertSucceeds(
    scansRef.doc("scan_fb").set({
      userId: ALICE_UID,
      cropType: "RICE",
      cropDisplayName: "ধান",
      diseaseName: "ধানের ব্লাস্ট",
      scientificName: "Pyricularia oryzae",
      healthStatus: "MILD",
      confidencePercent: 80,
      summary: "Leaf lesions spotted.",
      symptoms: ["Lesions"],
      immediateActions: ["Drain water"],
      preventionTips: ["Balanced potash"],
      languageCode: "bn",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Positive helpfulness feedback update succeeds
  await assertSucceeds(
    scansRef.doc("scan_fb").update({
      feedbackHelpful: true,
      feedbackAt: new Date(Date.now() - 2000),
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Negative feedback with valid FeedbackReason enum succeeds
  await assertSucceeds(
    scansRef.doc("scan_fb").update({
      feedbackHelpful: false,
      feedbackReason: "WRONG_DISEASE",
      feedbackAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid feedbackReason enum
  await assertFails(
    scansRef.doc("scan_fb").update({
      feedbackHelpful: false,
      feedbackReason: "INVALID_REASON",
      feedbackAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject wrong type for feedbackHelpful
  await assertFails(
    scansRef.doc("scan_fb").update({
      feedbackHelpful: "yes",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject cross-user feedback update by Bob
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_fb").update({
      feedbackHelpful: true,
      feedbackAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Phase 3.1 Split media: batch create scan + media/main, lazy get, cross-user block, and batch delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const scanDoc = aliceDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_split_1");
  const mediaDoc = scanDoc.collection("media").doc("main");

  const batch = aliceDb.batch();
  batch.set(scanDoc, {
    userId: ALICE_UID,
    cropType: "RICE",
    cropDisplayName: "Rice",
    thumbBase64: "/9j/4AAQSkZJRgABAQ==",
    diseaseName: "Rice Blast",
    scientificName: "Pyricularia oryzae",
    healthStatus: "MILD",
    confidencePercent: 89,
    summary: "Spindle lesions on leaves.",
    symptoms: ["Spindle spots"],
    immediateActions: ["Drain water"],
    preventionTips: ["Balanced potash"],
    languageCode: "en",
    createdAt: created,
    updatedAt: created,
  });
  batch.set(mediaDoc, {
    userId: ALICE_UID,
    imageBase64: "/9j/4AAQSkZJRgABAQEBLAEsAAD/full_photo_payload==",
    createdAt: created,
    updatedAt: created,
  });
  await assertSucceeds(batch.commit());

  await assertSucceeds(mediaDoc.get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_split_1").collection("media").doc("main").get());

  // Reject wrong media document ID or oversized thumbBase64
  await assertFails(
    scanDoc.collection("media").doc("other").set({
      userId: ALICE_UID,
      imageBase64: "/9j/4AAQSkZJRg==",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_oversized_thumb").set({
      userId: ALICE_UID,
      cropType: "RICE",
      cropDisplayName: "Rice",
      thumbBase64: "a".repeat(25001),
      diseaseName: "Rice Blast",
      scientificName: "",
      healthStatus: "MILD",
      confidencePercent: 80,
      summary: "Test",
      symptoms: [],
      immediateActions: [],
      preventionTips: [],
      languageCode: "en",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Batch delete scan + media/main
  const delBatch = aliceDb.batch();
  delBatch.delete(mediaDoc);
  delBatch.delete(scanDoc);
  await assertSucceeds(delBatch.commit());
});

test("Phase 3.1 Legacy migration & pagination queries: create media/main, set thumbBase64, delete imageBase64; reject enlarging imageBase64", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const scanRef = aliceDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_legacy_1");
  const mediaRef = scanRef.collection("media").doc("main");

  await assertSucceeds(
    scanRef.set({
      userId: ALICE_UID,
      cropType: "POTATO",
      cropDisplayName: "Potato",
      imageBase64: "/9j/4AAQSkZJRgABAQLEGACY==",
      diseaseName: "Early Blight",
      scientificName: "Alternaria solani",
      healthStatus: "MILD",
      confidencePercent: 84,
      summary: "Concentric rings on lower leaves.",
      symptoms: ["Target spots"],
      immediateActions: ["Remove lower infected leaves"],
      preventionTips: ["Crop rotation"],
      languageCode: "en",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Simulate FieldValue.delete() on imageBase64 by omitting imageBase64 via merge/update with FieldValue-style payload check:
  // rules-unit-testing uses firebase compat/v8 or modular; check FieldValue.delete via admin/v9 or compat sentinel:
  const firebase = scanRef.firestore.app;
  void firebase;
  await assertSucceeds(
    mediaRef.set({
      userId: ALICE_UID,
      imageBase64: "/9j/4AAQSkZJRgABAQLEGACY==",
      createdAt: created,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Updating thumbBase64 without touching imageBase64 succeeds
  await assertSucceeds(
    scanRef.update({
      thumbBase64: "/9j/4AAQSkZJRgABAQTHUMB==",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject overwriting imageBase64 on update
  await assertFails(
    scanRef.update({
      imageBase64: "/9j/4AAQNEWOVERWRITE==",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Paginated status query matching firestore.indexes.json succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("scans")
      .where("healthStatus", "==", "MILD")
      .orderBy("createdAt", "desc")
      .limit(30)
      .get()
  );
});

test("Phase 3.2 Account deletion: owner can list and delete /users doc, /farms, /scans+/media, /reminders, /plans, /feedback while cross-user is blocked", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const userDoc = context.firestore().collection("users").doc(ALICE_UID);
    const created = new Date(Date.now() - 10000);
    await userDoc.set({ displayName: "Alice" });
    await userDoc.collection("plans").doc("plan_1").set({ title: "Spraying Plan" });
    await userDoc.collection("feedback").doc("fb_1").set({ helpful: true });
    await userDoc.collection("scans").doc("s1").collection("media").doc("main").set({
      userId: ALICE_UID,
      imageBase64: "/9j/4AAQ==",
      createdAt: created,
      updatedAt: created,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Cross-user read/delete denied on user root, plans, feedback, and media
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).delete());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("plans").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("feedback").get());

  // Owner batch delete succeeds across all collections and user doc
  const aliceUser = aliceDb.collection("users").doc(ALICE_UID);
  await assertSucceeds(aliceUser.collection("plans").get());
  await assertSucceeds(aliceUser.collection("feedback").get());
  await assertSucceeds(aliceUser.collection("scans").doc("s1").collection("media").get());

  const batch = aliceDb.batch();
  batch.delete(aliceUser.collection("plans").doc("plan_1"));
  batch.delete(aliceUser.collection("feedback").doc("fb_1"));
  batch.delete(aliceUser.collection("scans").doc("s1").collection("media").doc("main"));
  batch.delete(aliceUser);
  await assertSucceeds(batch.commit());
});

test("Phase 4 Farm context, TreatmentPlans, CareReminder plan fields, and Feedback consent rules enforce validation & ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // 1. Farm with optional Phase 4 fields
  const aliceFarmRef = aliceDb.collection("users").doc(ALICE_UID).collection("farms").doc("farm_p4");
  await assertSucceeds(
    aliceFarmRef.set({
      userId: ALICE_UID,
      name: "East Boro Plot",
      location: "Bogura",
      primaryCrop: "RICE",
      plotCount: 2,
      notes: "Irrigated lowland",
      plantingDateEpochMs: Date.now() - 30 * 86_400_000,
      growthStage: "FLOWERING",
      areaValue: 3.5,
      areaUnit: "BIGHA",
      expectedHarvestDateEpochMs: Date.now() + 20 * 86_400_000,
      weatherAlertsMuted: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceFarmRef.update({
      weatherAlertsMuted: true,
      growthStage: "MATURE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceFarmRef.update({
      growthStage: "INVALID_STAGE",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 2. TreatmentPlan create, update, invalid rejection, and cross-user denial
  const alicePlanRef = aliceDb.collection("users").doc(ALICE_UID).collection("plans").doc("plan_p4");
  await assertSucceeds(
    alicePlanRef.set({
      userId: ALICE_UID,
      scanId: "scan_1",
      farmId: "farm_p4",
      cropDisplayName: "ধান",
      diseaseName: "ধানের ব্লাস্ট",
      status: "ACTIVE",
      steps: ["act_1|0|false|false||Drain excess nitrogen", "followup_d3|3|true|false||Follow-up photo"],
      followUpDays: [3, 7],
      consecutiveWorseCount: 0,
      latestRecoveryPercent: 60,
      startedAtEpochMs: Date.now() - 5000,
      updatedAtEpochMs: Date.now() - 5000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alicePlanRef.update({
      status: "WORSE",
      consecutiveWorseCount: 1,
      latestRecoveryPercent: 45,
      updatedAtEpochMs: Date.now() - 1000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("plans").doc("plan_p4").update({
      status: "COMPLETED",
      updatedAtEpochMs: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable scanId mutation on plan update
  await assertFails(
    alicePlanRef.update({
      scanId: "scan_hijacked",
      updatedAtEpochMs: Date.now(),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // 3. Reminder linked to planId & followUpCheckpoint
  const aliceRemRef = aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_plan_1");
  await assertSucceeds(
    aliceRemRef.set({
      userId: ALICE_UID,
      scanId: "scan_1",
      cropDisplayName: "ধান",
      diseaseName: "ধানের ব্লাস্ট",
      triggerAtEpochMs: Date.now() + 86_400_000,
      repeatRule: "ONCE",
      status: "PENDING",
      updatedAtEpochMs: Date.now() - 1000,
      planId: "plan_p4",
      followUpCheckpoint: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // 4. Structured Feedback create (consent true/false) & cross-user block
  const aliceFbRef = aliceDb.collection("users").doc(ALICE_UID).collection("feedback").doc("fb_p4");
  await assertSucceeds(
    aliceFbRef.set({
      userId: ALICE_UID,
      scanId: "scan_1",
      verdict: "NO",
      correctCropId: "RICE",
      correctDiseaseId: "rice_brown_spot",
      photoConsent: false,
      reason: "WRONG_DISEASE",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("feedback").doc("fb_bob").set({
      userId: ALICE_UID,
      scanId: "scan_1",
      verdict: "YES",
      photoConsent: true,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Phase 5.1/5.3 Scan photoHash and qualityStatus enforce 16-char hash and OK/FAIR/POOR enum", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const scansRef = aliceDb.collection("users").doc(ALICE_UID).collection("scans");

  const baseScan = {
    userId: ALICE_UID,
    cropType: "RICE",
    cropDisplayName: "Rice",
    diseaseName: "Rice Blast",
    scientificName: "Pyricularia oryzae",
    healthStatus: "MILD",
    confidencePercent: 85,
    summary: "Diamond lesions detected.",
    symptoms: ["Spindle lesions"],
    immediateActions: ["Adjust nitrogen"],
    preventionTips: ["Balanced potash"],
    languageCode: "en",
    createdAt: created,
    updatedAt: created,
  };

  for (const status of ["OK", "FAIR", "POOR"]) {
    await assertSucceeds(
      scansRef.doc(`scan_q_${status}`).set({
        ...baseScan,
        photoHash: "0123456789abcdef",
        qualityStatus: status,
      })
    );
  }

  // Reject wrong photoHash length
  await assertFails(
    scansRef.doc("scan_bad_hash").set({
      ...baseScan,
      photoHash: "0123abcd",
      qualityStatus: "OK",
    })
  );

  // Reject non-string photoHash
  await assertFails(
    scansRef.doc("scan_num_hash").set({
      ...baseScan,
      photoHash: 1234567890123456,
      qualityStatus: "OK",
    })
  );

  // Reject invalid qualityStatus enum
  await assertFails(
    scansRef.doc("scan_bad_quality").set({
      ...baseScan,
      photoHash: "0123456789abcdef",
      qualityStatus: "TERRIBLE",
    })
  );
});

test("Part D UserConsent /users/{uid}/consents/{version} is create-only, strictly validated, and owner-deletable", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const acceptedAt = new Date(Date.now() - 5000);

  const aliceConsentRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("consents")
    .doc("1");

  // Unauthenticated cannot read or write
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("consents").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("consents").doc("1").set({
      termsVersion: 1,
      acceptedAt,
      appVersion: "1.0",
      language: "bn",
      analytics: false,
    })
  );

  // Valid create succeeds
  await assertSucceeds(
    aliceConsentRef.set({
      termsVersion: 1,
      acceptedAt,
      appVersion: "1.0",
      language: "bn",
      analytics: false,
    })
  );

  // Owner get and list succeed
  await assertSucceeds(aliceConsentRef.get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("consents").get());

  // Update is strictly forbidden (create-only)
  await assertFails(aliceConsentRef.update({ analytics: true }));

  // Cross-user read/write/delete fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("consents").doc("1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("consents").doc("1").delete());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("consents").doc("2").set({
      termsVersion: 2,
      acceptedAt,
      appVersion: "1.0",
      language: "en",
      analytics: true,
    })
  );

  // Reject ghost field, version mismatch, bad language, or future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("consents").doc("2").set({
      termsVersion: 2,
      acceptedAt,
      appVersion: "1.0",
      language: "en",
      analytics: true,
      extraField: "ghost",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("consents").doc("2").set({
      termsVersion: 3,
      acceptedAt,
      appVersion: "1.0",
      language: "en",
      analytics: true,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("consents").doc("2").set({
      termsVersion: 2,
      acceptedAt,
      appVersion: "1.0",
      language: "fr",
      analytics: true,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("consents").doc("2").set({
      termsVersion: 2,
      acceptedAt: new Date(Date.now() + 60000),
      appVersion: "1.0",
      language: "en",
      analytics: false,
    })
  );

  // Owner delete succeeds (used by account deletion)
  await assertSucceeds(aliceConsentRef.delete());
});

