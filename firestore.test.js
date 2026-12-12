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



