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

// --- 1. USER PROFILE RULES ---

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      title: "نانوایی",
      amount: 50000,
      type: "EXPENSE",
      categoryId: "food",
      accountId: "acc_1",
      yearMonth: "1405-09",
      dateEpochMillis: Date.now(),
      recurring: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("UserProfile: owner can create, read, and update; cannot list all users or inject ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "علی",
      currency: "TOMAN",
      monthlySavingsGoal: 5000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get()); // list users forbidden
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get()); // cross-user denied

  // Partial update allowed fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currency: "RIAL",
      monthlySavingsGoal: 10000000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt change
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

// --- 2. ACCOUNTS SUBCOLLECTION RULES ---

test("Accounts: owner CRUD and query alignment succeed; cross-user and invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Empty subcollection list succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").get()
  );

  // Valid create (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_main").set({
      userId: ALICE_UID,
      name: "کارت بانکی اصلی",
      accountType: "BANK",
      initialBalance: 15000000,
      colorHex: "#0D5C4D",
      iconKey: "bank",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_main").update({
      name: "کارت بانک ملت",
      initialBalance: 20000000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject @DocumentId `id` inside payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_bad").set({
      id: "acc_bad",
      userId: ALICE_UID,
      name: "کیف پول",
      accountType: "CASH",
      initialBalance: 0,
      colorHex: "#0D5C4D",
      iconKey: "wallet",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("accounts").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_main").delete()
  );
});

// --- 3. TRANSACTIONS SUBCOLLECTION RULES ---

test("Transactions: Kotlin-mirrored create/update/list/delete succeed; bounds & spoofing fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Valid create without optional note
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      title: "خرید سوپرمارکت",
      amount: 450000,
      type: "EXPENSE",
      categoryId: "groceries",
      accountId: "acc_main",
      yearMonth: "1405-09",
      dateEpochMillis: Date.now() - 5000,
      recurring: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid create with optional note
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_2").set({
      userId: ALICE_UID,
      title: "حقوق آذرماه",
      amount: 35000000,
      type: "INCOME",
      categoryId: "salary",
      accountId: "acc_main",
      yearMonth: "1405-09",
      dateEpochMillis: Date.now() - 4000,
      note: "واریز حقوق شرکت",
      recurring: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // List query matching Kotlin repository
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );

  // Partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").update({
      amount: 520000,
      note: "افزودن میوه",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject negative/zero amount
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_zero").set({
      userId: ALICE_UID,
      title: "نامعتبر",
      amount: 0,
      type: "EXPENSE",
      categoryId: "food",
      accountId: "acc_main",
      yearMonth: "1405-09",
      dateEpochMillis: Date.now(),
      recurring: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_future").set({
      userId: ALICE_UID,
      title: "آینده",
      amount: 10000,
      type: "EXPENSE",
      categoryId: "food",
      accountId: "acc_main",
      yearMonth: "1405-09",
      dateEpochMillis: Date.now(),
      recurring: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject invalid yearMonth format
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_bad_ym").set({
      userId: ALICE_UID,
      title: "ماه نامعتبر",
      amount: 10000,
      type: "EXPENSE",
      categoryId: "food",
      accountId: "acc_main",
      yearMonth: "1405/9",
      dateEpochMillis: Date.now(),
      recurring: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject cross-user access
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").get()
  );

  // Owner delete succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").delete()
  );
});

// --- 4. BUDGETS SUBCOLLECTION RULES ---

test("Budgets: owner create, update limitAmount, list, delete succeed; immutable fields guarded", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").doc("1405-09_food").set({
      userId: ALICE_UID,
      categoryId: "food",
      yearMonth: "1405-09",
      limitAmount: 6000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").get()
  );

  // Update limitAmount succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").doc("1405-09_food").update({
      limitAmount: 7500000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Mutating immutable categoryId fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").doc("1405-09_food").update({
      categoryId: "transport",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("budgets").doc("1405-09_food").get()
  );

  // Delete succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").doc("1405-09_food").delete()
  );
});
