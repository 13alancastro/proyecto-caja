const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

test("Unauthenticated user: cannot read or write any user profile, daily record, or wallet entry", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("daily_records").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("wallet_entries").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      themeMode: "LIGHT",
      pinEnabled: false,
      pinHash: "",
      pinSalt: "",
      biometricEnabled: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner UserProfile: valid create & partial update succeed; ghost keys, immutable fields & cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Carlos",
      themeMode: "DARK",
      pinEnabled: true,
      pinHash: "abc123hash",
      pinSalt: "salt123",
      biometricEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update allowed fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Carlos M.",
      themeMode: "LIGHT",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("DailyRecord: valid Kotlin-aligned create, partial update & list succeed; invalid IDs, negative cents & @DocumentId 'id' fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_records").doc("2026-12-17").set({
      userId: ALICE_UID,
      dateKey: "2026-12-17",
      cashCents: 150000,
      coinsCents: 3500,
      walletCents: 50000,
      coinCounts: { c1000: 2, c500: 3, c200: 0, c100: 0, c50: 0, c20: 0, c10: 0 },
      savedToHistory: true,
      note: "Cierre del día",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_records").doc("2026-12-17").update({
      cashCents: 175000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner list query
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_records").get()
  );

  // Reject extra 'id' field (@DocumentId guard)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_records").doc("2026-12-18").set({
      id: "2026-12-18",
      userId: ALICE_UID,
      dateKey: "2026-12-18",
      cashCents: 1000,
      coinsCents: 0,
      walletCents: 0,
      coinCounts: { c1000: 0, c500: 0, c200: 0, c100: 0, c50: 0, c20: 0, c10: 0 },
      savedToHistory: false,
      note: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject bad dateKey format
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_records").doc("invalid-date").set({
      userId: ALICE_UID,
      dateKey: "invalid-date",
      cashCents: 1000,
      coinsCents: 0,
      walletCents: 0,
      coinCounts: {},
      savedToHistory: false,
      note: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject negative amount
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_records").doc("2026-12-17").update({
      cashCents: -500,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject cross-user list/read/write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("daily_records").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("daily_records").doc("2026-12-17").get());
});

test("WalletEntry: valid create, update, list & delete succeed; invalid category & cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallet_entries").doc("entry_1").set({
      userId: ALICE_UID,
      dateKey: "2026-12-17",
      title: "Tarjeta Débito",
      amountCents: 45000,
      category: "CARD",
      note: "Cobro con terminal",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallet_entries").doc("entry_1").update({
      amountCents: 60000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallet_entries").get()
  );

  // Reject invalid category
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallet_entries").doc("entry_2").set({
      userId: ALICE_UID,
      dateKey: "2026-12-17",
      title: "Crypto",
      amountCents: 1000,
      category: "CRYPTO",
      note: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallet_entries").doc("entry_3").set({
      userId: ALICE_UID,
      dateKey: "2026-12-17",
      title: "Futuro",
      amountCents: 1000,
      category: "DIGITAL",
      note: "",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user delete denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("wallet_entries").doc("entry_1").delete());

  // Owner delete succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("wallet_entries").doc("entry_1").delete());
});
