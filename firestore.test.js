const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_tz";
const BOB_UID = "bob_tz";
const BIZ_ID = "biz_main";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write any business data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const base = unauthDb.collection("users").doc(ALICE_UID).collection("businesses").doc(BIZ_ID);
  await assertFails(base.get());
  await assertFails(base.collection("transactions").get());
  await assertFails(
    base.collection("transactions").doc("tx1").set({
      type: "income",
      amount: 150000,
      category: "Mauzo",
      date: "2026-12-12",
      paymentMethod: "M-Pesa",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create business, transactions, capital, assets, liabilities, and settings", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const biz = aliceDb.collection("users").doc(ALICE_UID).collection("businesses").doc(BIZ_ID);

  await assertSucceeds(biz.set({
    ownerId: ALICE_UID,
    name: "Duka la Mama Amina",
    currency: "TZS",
    language: "sw",
    createdAt: now,
    updatedAt: now,
  }));

  // Income TZS 150,000
  await assertSucceeds(biz.collection("transactions").doc("tx_inc").set({
    type: "income",
    amount: 150000,
    category: "Mauzo",
    date: "2026-12-12",
    paymentMethod: "M-Pesa",
    note: "Mauzo ya siku",
    createdAt: now,
    updatedAt: now,
  }));

  // Partial update on transaction
  await assertSucceeds(biz.collection("transactions").doc("tx_inc").update({
    amount: 155000,
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Capital entry
  await assertSucceeds(biz.collection("capitalEntries").doc("cap_1").set({
    entryType: "investment",
    amount: 500000,
    date: "2026-12-01",
    note: "Mtaji wa kuanzia",
    createdAt: now,
    updatedAt: now,
  }));

  // Asset
  await assertSucceeds(biz.collection("assets").doc("asset_1").set({
    name: "Mchele 50kg",
    assetType: "stock",
    value: 120000,
    quantity: 5,
    lowStockThreshold: 2,
    purchaseDate: "2026-12-05",
    createdAt: now,
    updatedAt: now,
  }));

  // Liability
  await assertSucceeds(biz.collection("liabilities").doc("debt_1").set({
    name: "CRDB Bank",
    liabilityType: "loan",
    amount: 300000,
    amountPaid: 100000,
    dueDate: "2027-01-15",
    status: "partly_paid",
    payments: [{ amount: 100000, date: "2026-12-10", note: "Malipo ya kwanza" }],
    createdAt: now,
    updatedAt: now,
  }));

  // Settings
  await assertSucceeds(biz.collection("settings").doc("app").set({
    language: "sw",
    pinEnabled: false,
    lowStockAlertEnabled: true,
    updatedAt: now,
  }));

  // List queries succeed for owner
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("businesses").get());
  await assertSucceeds(biz.collection("transactions").get());
});

test("Reject negative/zero amounts, ghost fields, and immutable field mutation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const biz = aliceDb.collection("users").doc(ALICE_UID).collection("businesses").doc(BIZ_ID);

  // Zero amount rejected
  await assertFails(biz.collection("transactions").doc("tx_zero").set({
    type: "expense",
    amount: 0,
    category: "Vifaa",
    date: "2026-12-12",
    paymentMethod: "Cash",
    createdAt: now,
    updatedAt: now,
  }));

  // Negative amount rejected
  await assertFails(biz.collection("transactions").doc("tx_neg").set({
    type: "expense",
    amount: -5000,
    category: "Vifaa",
    date: "2026-12-12",
    paymentMethod: "Cash",
    createdAt: now,
    updatedAt: now,
  }));

  // Extra @DocumentId 'id' or ghost field rejected
  await assertFails(biz.collection("transactions").doc("tx_ghost").set({
    id: "tx_ghost",
    type: "income",
    amount: 10000,
    category: "Mauzo",
    date: "2026-12-12",
    paymentMethod: "Cash",
    createdAt: now,
    updatedAt: now,
  }));

  // Future timestamp rejected
  await assertFails(biz.collection("transactions").doc("tx_future").set({
    type: "income",
    amount: 10000,
    category: "Mauzo",
    date: "2026-12-12",
    paymentMethod: "Cash",
    createdAt: new Date(Date.now() + 120000),
    updatedAt: now,
  }));
});

test("Cross-user isolation: User A cannot read or modify User B data", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const bobBiz = ctx.firestore().collection("users").doc(BOB_UID).collection("businesses").doc(BIZ_ID);
    await bobBiz.set({
      ownerId: BOB_UID,
      name: "Bob Shop",
      currency: "TZS",
      language: "en",
      createdAt: now,
      updatedAt: now,
    });
    await bobBiz.collection("transactions").doc("bob_tx").set({
      type: "income",
      amount: 200000,
      category: "Mauzo",
      date: "2026-12-12",
      paymentMethod: "Cash",
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobBizAsAlice = aliceDb.collection("users").doc(BOB_UID).collection("businesses").doc(BIZ_ID);
  await assertFails(bobBizAsAlice.get());
  await assertFails(bobBizAsAlice.collection("transactions").get());
  await assertFails(bobBizAsAlice.collection("transactions").doc("bob_tx").delete());
  await assertFails(bobBizAsAlice.collection("transactions").doc("bob_tx").update({
    amount: 1,
    updatedAt: new Date(Date.now() - 1000),
  }));
});

test("webhookRoutes is strictly server-only; owner manages paymentAccounts and senderRules", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertFails(unauthDb.collection("webhookRoutes").doc("r1").get());
  await assertFails(aliceDb.collection("webhookRoutes").doc("r1").get());
  await assertFails(aliceDb.collection("webhookRoutes").doc("r1").set({ uid: ALICE_UID, businessId: BIZ_ID }));

  const biz = aliceDb.collection("users").doc(ALICE_UID).collection("businesses").doc(BIZ_ID);
  await assertSucceeds(biz.collection("paymentAccounts").doc("acc_1").set({
    label: "Duka Mixx",
    provider: "Mixx by Yas",
    accountNumber: "0713000111",
    aggregator: "ClickPesa",
    status: "connected",
    createdAt: now,
    updatedAt: now,
  }));
  await assertSucceeds(biz.collection("senderRules").doc("amina_juma").set({
    sender: "Amina Juma",
    category: "Mauzo",
    updatedAt: now,
  }));
});
