const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { serverTimestamp } = require("firebase/firestore");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_atelier_01";
const ALICE_EMAIL = "elena@example.com";
const BOB_UID = "bob_atelier_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts = serverTimestamp(), email = ALICE_EMAIL) {
  return {
    userId: uid,
    displayName: "Elena Conti",
    email,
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

function validGarment(uid, ts = serverTimestamp()) {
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
    inLaundry: false,
    wearCount: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validOutfit(uid, ts = serverTimestamp()) {
  return {
    userId: uid,
    title: "Riunione in Brera",
    occasion: "Business Sartoriale",
    garmentIds: ["garment_1", "garment_2"],
    harmonyScore: 94,
    harmonyType: "Neutro Architettonico",
    weatherSummary: "12°C, Cielo sereno",
    stylistNote: "Contrasto pulito tra cashmere blu notte e popeline avorio.",
    wornCount: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validNotification(uid, ts = serverTimestamp()) {
  return {
    userId: uid,
    title: "Look del Giorno pronto",
    body: "14°C a Milano: consigliato blazer in lana vergine.",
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

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID))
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
      .set(validGarment(ALICE_UID))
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

test("UserStyleProfile: owner CRUD succeeds; cross-user PII, spoofed email, backdated ts, and shadow field fail", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: ALICE_EMAIL })
    .firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update of style & notification settings
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      season: "AUTUMN",
      city: "Firenze",
      dailyReminderHour: 7,
      dailyReminderMinute: 30,
      updatedAt: serverTimestamp(),
    })
  );

  // Reject invalid reminder bounds
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyReminderHour: 25,
      updatedAt: serverTimestamp(),
    })
  );

  // Reject spoofed email mutation not matching auth token
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      email: "spoofed@evil.example",
      updatedAt: serverTimestamp(),
    })
  );

  // Cross-user PII read and write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      city: "Roma",
      updatedAt: serverTimestamp(),
    })
  );

  // List on /users denied
  await assertFails(aliceDb.collection("users").get());

  // Shadow field injection rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: serverTimestamp(),
    })
  );

  // Client backdated and future timestamps rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      city: "Torino",
      updatedAt: new Date(Date.now() - 60000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      city: "Torino",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Garments: owner CRUD, inLaundry toggle, monotonic wearCount, and full list validation enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("garments").get()
  );

  const gRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("garments")
    .doc("g_cashmere_1");

  await assertSucceeds(gRef.set(validGarment(ALICE_UID)));

  // Monotonic wearCount (+1) succeeds
  await assertSucceeds(
    gRef.update({
      wearCount: 1,
      lastWornAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Non-monotonic wearCount jump (+5 or reset) rejected
  await assertFails(
    gRef.update({
      wearCount: 5,
      lastWornAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    gRef.update({
      wearCount: 0,
      lastWornAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // inLaundry toggle succeeds
  await assertSucceeds(
    gRef.update({
      inLaundry: true,
      updatedAt: serverTimestamp(),
    })
  );

  // Archive action
  await assertSucceeds(
    gRef.update({
      archived: true,
      updatedAt: serverTimestamp(),
    })
  );

  // Reject extra @DocumentId "id" key on create
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("garments")
      .doc("g_bad_id")
      .set({ ...validGarment(ALICE_UID), id: "g_bad_id" })
  );

  // Photo + ML auto-tag update action
  await assertSucceeds(
    gRef.update({
      photoUri: "file:///data/user/0/com.aistudio.vestia.qrxmzk/files/cutouts/g1.png",
      styleTags: ["FORMAL", "WINTER", "EVENING"],
      updatedAt: serverTimestamp(),
    })
  );

  // Reject bad element at index > 0 in styleTags
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("garments")
      .doc("g_bad_tag_el")
      .set({
        ...validGarment(ALICE_UID),
        styleTags: ["FORMAL", 12345],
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
        ...validGarment(ALICE_UID),
        styleTags: ["T1", "T2", "T3", "T4", "T5", "T6", "T7", "T8", "T9"],
      })
  );

  // Reject invalid colorHex & photoUri > 500 chars
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("garments")
      .doc("g_bad_hex")
      .set({ ...validGarment(ALICE_UID), colorHex: "navy" })
  );
  await assertFails(
    gRef.update({
      photoUri: "https://example.com/" + "a".repeat(500),
      updatedAt: serverTimestamp(),
    })
  );

  // Reject immutable createdAt / userId mutation
  await assertFails(
    gRef.update({
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    gRef.update({
      userId: BOB_UID,
      updatedAt: serverTimestamp(),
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

  await assertSucceeds(gRef.delete());
});

test("Outfits and Notifications: owner CRUD, monotonic wornCount, element checks, and isolation enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const outfitRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("outfits")
    .doc("outfit_1");

  await assertSucceeds(outfitRef.set(validOutfit(ALICE_UID)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("outfits").get()
  );

  // Monotonic wornCount (+1) succeeds, jump fails
  await assertSucceeds(
    outfitRef.update({
      wornCount: 1,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    outfitRef.update({
      wornCount: 10,
      updatedAt: serverTimestamp(),
    })
  );

  // Reject empty garmentIds, > 10 garmentIds, and invalid ID element at index > 0
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("outfits")
      .doc("outfit_empty")
      .set({ ...validOutfit(ALICE_UID), garmentIds: [] })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("outfits")
      .doc("outfit_too_many")
      .set({
        ...validOutfit(ALICE_UID),
        garmentIds: ["g1", "g2", "g3", "g4", "g5", "g6", "g7", "g8", "g9", "g10", "g11"],
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("outfits")
      .doc("outfit_bad_el")
      .set({
        ...validOutfit(ALICE_UID),
        garmentIds: ["valid_1", "bad/slash"],
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("outfits")
      .doc("outfit_bad_score")
      .set({ ...validOutfit(ALICE_UID), harmonyScore: 150 })
  );

  // Notifications create, mark-as-read, reject invalid kind, delete
  const notifRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("notifications")
    .doc("notif_1");
  await assertSucceeds(notifRef.set(validNotification(ALICE_UID)));
  await assertSucceeds(
    notifRef.update({
      read: true,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notifications")
      .doc("notif_bad_kind")
      .set({ ...validNotification(ALICE_UID), kind: "MARKETING" })
  );

  // Bob cannot list or delete Alice's outfits or notifications
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("outfits").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("outfits")
      .doc("outfit_1")
      .delete()
  );

  await assertSucceeds(outfitRef.delete());
  await assertSucceeds(notifRef.delete());
});
