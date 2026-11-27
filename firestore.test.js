const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_atelier_01";
const BOB_UID = "bob_atelier_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Elena Conti",
    email: "elena@example.com",
    season: "WINTER",
    silhouette: "TAILORED",
    mannequinModel: "FEMME",
    city: "Milano",
    dailyReminderEnabled: true,
    dailyReminderHour: 8,
    dailyReminderMinute: 0,
    fiberRestAlertsEnabled: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validGarment(uid, ts) {
  return {
    userId: uid,
    name: "Cappotto Doppiopetto in Cashmere",
    category: "OUTERWEAR",
    subcategory: "Cappotto",
    fabric: "Cashmere",
    brand: "Loro Piana",
    colorHex: "#1E2229",
    colorName: "Blu Notte",
    season: "AUTUMN_WINTER",
    formality: 8,
    thermalWeight: 5,
    careGuide: "Arieggiare 48 ore su gruccia sagomata in cedro.",
    editorialNotes: "Spalla morbida e revers a lancia.",
    styleTags: ["FORMAL", "WINTER", "BUSINESS"],
    archived: false,
    wearCount: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validOutfit(uid, ts) {
  return {
    userId: uid,
    title: "Riunione in Brera",
    occasion: "Business Sartoriale",
    garmentIds: ["garment_1", "garment_2"],
    harmonyScore: 94,
    harmonyType: "Neutro Architettonico",
    weatherSummary: "12 C, Cielo sereno",
    stylistNote: "Contrasto pulito tra cashmere blu notte e popeline avorio.",
    wornCount: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validNotification(uid, ts) {
  return {
    userId: uid,
    title: "Look del Giorno pronto",
    body: "14 C a Milano: consigliato blazer in lana vergine.",
    kind: "DAILY_LOOK",
    read: false,
    createdAt: ts,
    updatedAt: ts,
  };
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

test("Unauthenticated user: denied across profiles, garments, outfits, and notifications", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("garments").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("garments")
      .doc("g1")
      .set(validGarment(ALICE_UID, ts))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("outfits").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notifications")
      .get()
  );
});

test("UserStyleProfile: owner CRUD succeeds; cross-user PII read, shadow field, and future timestamp fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update of style & notification settings
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      season: "AUTUMN",
      city: "Firenze",
      dailyReminderHour: 7,
      dailyReminderMinute: 30,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user PII read and write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      city: "Roma",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // List on /users denied
  await assertFails(aliceDb.collection("users").get());

  // Shadow field injection rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      city: "Torino",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Garments: owner create, list, wear-count update, archive, and delete succeed; invalid payloads & cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Empty subcollection list succeeds for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("garments").get()
  );

  // Valid Kotlin-mirrored create (no "id" field)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("garments")
      .doc("g_cashmere_1")
      .set(validGarment(ALICE_UID, ts))
  );

  // Record garment worn action
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("garments")
      .doc("g_cashmere_1")
      .update({
        wearCount: 1,
        lastWornAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Archive action
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("garments")
      .doc("g_cashmere_1")
      .update({
        archived: true,
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Reject extra @DocumentId "id" key on create
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("garments")
      .doc("g_bad_id")
      .set({ ...validGarment(ALICE_UID, ts), id: "g_bad_id" })
  );

  // Photo + ML auto-tag update action
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("garments")
      .doc("g_cashmere_1")
      .update({
        photoUri: "file:///data/user/0/com.aistudio.vestia.qrxmzk/files/cutouts/g1.png",
        styleTags: ["FORMAL", "WINTER", "EVENING"],
        updatedAt: new Date(Date.now() - 400),
      })
  );

  // Reject oversized styleTags (> 8 entries)
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("garments")
      .doc("g_too_many_tags")
      .set({
        ...validGarment(ALICE_UID, ts),
        styleTags: ["T1", "T2", "T3", "T4", "T5", "T6", "T7", "T8", "T9"],
      })
  );

  // Reject invalid colorHex
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("garments")
      .doc("g_bad_hex")
      .set({ ...validGarment(ALICE_UID, ts), colorHex: "navy" })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("garments")
      .doc("g_cashmere_1")
      .update({
        createdAt: new Date(Date.now() - 500),
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Cross-user read/list/delete denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("garments").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("garments")
      .doc("g_cashmere_1")
      .delete()
  );

  // Owner delete succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("garments")
      .doc("g_cashmere_1")
      .delete()
  );
});

test("Outfits and Notifications: owner create/update/list succeed; bounds & isolation enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("outfits")
      .doc("outfit_1")
      .set(validOutfit(ALICE_UID, ts))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("outfits").get()
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("outfits")
      .doc("outfit_1")
      .update({
        wornCount: 1,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Reject empty garmentIds list
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("outfits")
      .doc("outfit_empty")
      .set({ ...validOutfit(ALICE_UID, ts), garmentIds: [] })
  );

  // Notifications create & mark-as-read
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notifications")
      .doc("notif_1")
      .set(validNotification(ALICE_UID, ts))
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notifications")
      .doc("notif_1")
      .update({
        read: true,
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Bob cannot list Alice's outfits or notifications
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("outfits").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").get()
  );
});
