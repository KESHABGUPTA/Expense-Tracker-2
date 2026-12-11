const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_student_1";
const BOB_UID = "bob_student_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, ts) {
  return {
    userId: uid,
    studentName: "Alex Chen",
    universityName: "State University",
    currencyCode: "USD",
    monthlyBudgetLimit: 600.0,
    semesterBudgetLimit: 2400.0,
    budgetPeriodMode: "MONTHLY",
    semesterMonths: 4,
    alertAt80Percent: true,
    alertAt100Percent: true,
    themeMode: "SYSTEM",
    defaultPaymentMode: "UPI",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validCategoryPayload(uid, ts) {
  return {
    userId: uid,
    name: "Food/Canteen",
    iconKey: "food",
    colorHex: 0xff0f766e,
    monthlyBudgetCap: 180.0,
    custom: false,
    sortOrder: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validExpensePayload(uid, ts) {
  return {
    userId: uid,
    amount: 12.5,
    currencyCode: "USD",
    categoryId: "cat_food",
    timestampMillis: Date.now() - 5000,
    paymentMode: "UPI",
    title: "Campus Canteen Lunch",
    notes: "Pasta + coffee",
    tagsCsv: "#canteen,#exam-week",
    recurring: false,
    split: true,
    splitWith: "Maya",
    splitOwedAmount: 6.25,
    splitSettled: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validIncomePayload(uid, ts) {
  return {
    userId: uid,
    amount: 500.0,
    currencyCode: "USD",
    sourceType: "Pocket Money",
    title: "December Allowance",
    notes: "Monthly transfer",
    timestampMillis: Date.now() - 5000,
    recurring: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validSavingsGoalPayload(uid, ts) {
  return {
    userId: uid,
    title: "New Laptop",
    iconKey: "laptop",
    colorHex: 0xff0f766e,
    targetAmount: 1200.0,
    savedAmount: 250.0,
    currencyCode: "USD",
    targetDateMillis: Date.now() + 90 * 24 * 60 * 60 * 1000,
    notes: "For CS projects",
    completed: false,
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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, ts))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("expenses").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .doc("exp_1")
      .set(validExpensePayload(ALICE_UID, ts))
  );
});

test("Authenticated owner: valid profile create and partial update succeed; ghost field and createdAt tamper fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID, created)));
  await assertSucceeds(profileRef.get());

  // Partial update of theme and budget
  await assertSucceeds(
    profileRef.update({
      themeMode: "DARK",
      monthlyBudgetLimit: 750.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field injection (Shadow Update)
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject createdAt mutation
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    profileRef.update({
      studentName: "Future User",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Authenticated owner: categories create, cap update, list, and delete succeed; invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const catRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("categories")
    .doc("cat_food");

  await assertSucceeds(catRef.set(validCategoryPayload(ALICE_UID, created)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("categories").get()
  );

  // Cap-only partial update
  await assertSucceeds(
    catRef.update({
      monthlyBudgetCap: 250.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject negative cap (value poisoning)
  await assertFails(
    catRef.update({
      monthlyBudgetCap: -50.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject forbidden @DocumentId "id" key in payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("categories")
      .doc("cat_bad")
      .set({
        id: "cat_bad",
        ...validCategoryPayload(ALICE_UID, created),
      })
  );

  await assertSucceeds(catRef.delete());
});

test("Authenticated owner: expenses create (with & without receiptUri), split settle, full edit, and query succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const expensesCol = aliceDb.collection("users").doc(ALICE_UID).collection("expenses");

  // Create without optional receiptUri
  await assertSucceeds(expensesCol.doc("exp_1").set(validExpensePayload(ALICE_UID, created)));

  // Create with optional receiptUri
  await assertSucceeds(
    expensesCol.doc("exp_2").set({
      ...validExpensePayload(ALICE_UID, created),
      receiptUri: "file:///data/user/0/app/files/receipts/r1.jpg",
    })
  );

  // List query matching Kotlin repository
  await assertSucceeds(expensesCol.orderBy("timestampMillis", "desc").get());

  // Partial update: settle IOU
  await assertSucceeds(
    expensesCol.doc("exp_1").update({
      splitSettled: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partial update: reassign category
  await assertSucceeds(
    expensesCol.doc("exp_1").update({
      categoryId: "cat_misc",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject non-positive amount
  await assertFails(
    expensesCol.doc("exp_zero").set({
      ...validExpensePayload(ALICE_UID, created),
      amount: 0,
    })
  );

  // Reject invalid payment mode enum
  await assertFails(
    expensesCol.doc("exp_bad_mode").set({
      ...validExpensePayload(ALICE_UID, created),
      paymentMode: "Crypto",
    })
  );
});

test("Authenticated owner: incomes create, update, list, delete succeed; invalid sourceType fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const incomesCol = aliceDb.collection("users").doc(ALICE_UID).collection("incomes");

  await assertSucceeds(incomesCol.doc("inc_1").set(validIncomePayload(ALICE_UID, created)));
  await assertSucceeds(incomesCol.orderBy("timestampMillis", "desc").get());
  await assertSucceeds(
    incomesCol.doc("inc_1").update({
      amount: 650.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    incomesCol.doc("inc_bad").set({
      ...validIncomePayload(ALICE_UID, created),
      sourceType: "Lottery",
    })
  );
  await assertSucceeds(incomesCol.doc("inc_1").delete());
});

test("Cross-user isolation: Bob cannot read, list, create, update, or delete Alice's data", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, ts));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .doc("alice_exp")
      .set(validExpensePayload(ALICE_UID, ts));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("expenses").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("expenses").doc("alice_exp").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .doc("alice_exp")
      .update({ title: "Hijacked", updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .doc("alice_exp")
      .delete()
  );
  // Identity spoofing attempt in own path
  await assertFails(
    bobDb
      .collection("users")
      .doc(BOB_UID)
      .collection("expenses")
      .doc("spoof_1")
      .set(validExpensePayload(ALICE_UID, ts))
  );
});

test("Authenticated owner: savingsGoals create, list, deposit update, full edit, and delete succeed; invalid payloads and cross-user access fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const goalsCol = aliceDb.collection("users").doc(ALICE_UID).collection("savingsGoals");

  await assertSucceeds(goalsCol.doc("goal_1").set(validSavingsGoalPayload(ALICE_UID, created)));
  await assertSucceeds(goalsCol.orderBy("targetDateMillis", "asc").get());

  // Quick deposit partial update
  await assertSucceeds(
    goalsCol.doc("goal_1").update({
      savedAmount: 300.0,
      completed: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Full edit update
  await assertSucceeds(
    goalsCol.doc("goal_1").update({
      title: "MacBook Air",
      targetAmount: 1100.0,
      savedAmount: 1100.0,
      completed: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject negative savedAmount
  await assertFails(
    goalsCol.doc("goal_1").update({
      savedAmount: -10.0,
      completed: false,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject zero targetAmount
  await assertFails(
    goalsCol.doc("goal_zero").set({
      ...validSavingsGoalPayload(ALICE_UID, created),
      targetAmount: 0,
    })
  );

  // Cross-user isolation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("savingsGoals").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("savingsGoals").doc("goal_1").delete()
  );

  await assertSucceeds(goalsCol.doc("goal_1").delete());
});
