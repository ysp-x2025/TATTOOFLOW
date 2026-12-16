const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_alice_123";
const STAFF_UID = "staff_bob_456";
const INTRUDER_UID = "intruder_eve_789";
const STUDIO_A = "studio_obsidian_a";
const STUDIO_B = "studio_rival_b";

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

async function seedStudioA() {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("studios").doc(STUDIO_A).set({
      ownerId: OWNER_UID,
      memberUids: [OWNER_UID, STAFF_UID],
      name: "Obsidian Ink Atelier",
      currency: "USD",
      timezone: "America/Los_Angeles",
      defaultLanguage: "en",
      defaultDepositPercent: 30,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("studios").doc(STUDIO_A).collection("members").doc(OWNER_UID).set({
      studioId: STUDIO_A,
      userId: OWNER_UID,
      memberUids: [OWNER_UID, STAFF_UID],
      displayName: "Alice Owner",
      role: "OWNER",
      active: true,
      createdBy: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("studios").doc(STUDIO_A).collection("members").doc(STAFF_UID).set({
      studioId: STUDIO_A,
      userId: STAFF_UID,
      memberUids: [OWNER_UID, STAFF_UID],
      displayName: "Bob Artist",
      role: "ARTIST",
      active: true,
      createdBy: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    });
  });
}

test("Unauthenticated access is denied across users and studios", async () => {
  await seedStudioA();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("studios").get());
  await assertFails(unauthDb.collection("studios").doc(STUDIO_A).get());
  await assertFails(unauthDb.collection("users").doc(OWNER_UID).get());
  await assertFails(unauthDb.collection("studios").doc(STUDIO_A).collection("customers").get());
});

test("User profile isolation and strict schema enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const bobDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Alice",
      email: "alice@studio.com",
      preferredLanguage: "en",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(OWNER_UID).get());
  await assertFails(
    bobDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Hijacked",
      preferredLanguage: "en",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Shadow field rejected
  await assertFails(
    aliceDb.collection("users").doc(OWNER_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(OWNER_UID).update({
      preferredLanguage: "my",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Atomic studio onboarding batch succeeds and blocks spoofed owner", async () => {
  const aliceDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("studios").doc(STUDIO_A), {
    ownerId: OWNER_UID,
    memberUids: [OWNER_UID],
    name: "Obsidian Ink",
    currency: "THB",
    timezone: "Asia/Bangkok",
    defaultLanguage: "th",
    defaultDepositPercent: 25,
    createdAt: now,
    updatedAt: now,
  });
  batch.set(aliceDb.collection("studios").doc(STUDIO_A).collection("members").doc(OWNER_UID), {
    studioId: STUDIO_A,
    userId: OWNER_UID,
    memberUids: [OWNER_UID],
    displayName: "Alice",
    role: "OWNER",
    active: true,
    createdBy: OWNER_UID,
    createdAt: now,
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());

  // Spoofed ownerId rejected
  await assertFails(
    aliceDb.collection("studios").doc(STUDIO_B).set({
      ownerId: STAFF_UID,
      memberUids: [OWNER_UID, STAFF_UID],
      name: "Spoofed Studio",
      currency: "USD",
      timezone: "UTC",
      defaultLanguage: "en",
      defaultDepositPercent: 20,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Multi-studio data isolation: intruder cannot list, read, or write Studio A records", async () => {
  await seedStudioA();
  const aliceDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const eveDb = testEnv.authenticatedContext(INTRUDER_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice creates a customer in Studio A (mirrors Kotlin CustomerRepository payload without 'id')
  await assertSucceeds(
    aliceDb.collection("studios").doc(STUDIO_A).collection("customers").doc("cust_1").set({
      studioId: STUDIO_A,
      memberUids: [OWNER_UID, STAFF_UID],
      createdBy: OWNER_UID,
      name: "Nadia Chen",
      phone: "+66812345678",
      referenceImageUris: [],
      totalSpent: 0,
      visitCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Aligned list query succeeds for member, fails for unfiltered or intruder
  await assertSucceeds(
    aliceDb.collection("studios").doc(STUDIO_A).collection("customers")
      .where("memberUids", "array-contains", OWNER_UID)
      .get()
  );
  await assertFails(
    aliceDb.collection("studios").doc(STUDIO_A).collection("customers").get()
  );
  await assertFails(
    eveDb.collection("studios").doc(STUDIO_A).collection("customers")
      .where("memberUids", "array-contains", OWNER_UID)
      .get()
  );
  const eveSnap = await assertSucceeds(
    eveDb.collection("studios").doc(STUDIO_A).collection("customers")
      .where("memberUids", "array-contains", INTRUDER_UID)
      .get()
  );
  if (eveSnap.size !== 0) {
    throw new Error("Expected 0 Studio A documents for intruder");
  }
  await assertFails(
    eveDb.collection("studios").doc(STUDIO_A).collection("customers").doc("cust_1").get()
  );
  await assertFails(
    eveDb.collection("studios").doc(STUDIO_A).collection("customers").doc("cust_2").set({
      studioId: STUDIO_A,
      memberUids: [INTRUDER_UID],
      createdBy: INTRUDER_UID,
      name: "Intruder Inject",
      phone: "000",
      referenceImageUris: [],
      totalSpent: 0,
      visitCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Booking terminal state lock & payment immutability", async () => {
  await seedStudioA();
  const bobDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const bookingRef = bobDb.collection("studios").doc(STUDIO_A).collection("bookings").doc("book_1");
  await assertSucceeds(
    bookingRef.set({
      studioId: STUDIO_A,
      memberUids: [OWNER_UID, STAFF_UID],
      createdBy: STAFF_UID,
      customerId: "cust_1",
      customerName: "Nadia Chen",
      artistId: "art_1",
      artistName: "Bob",
      tattooTitle: "Fine-line Lotus",
      placement: "Inner Forearm",
      startEpochMillis: Date.now() + 86400000,
      durationMinutes: 120,
      totalPrice: 350,
      depositRequired: 100,
      paidAmount: 100,
      status: "CONFIRMED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Complete booking
  await assertSucceeds(
    bookingRef.update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Staff cannot edit completed booking title/price; owner can
  await assertFails(
    bookingRef.update({
      tattooTitle: "Tampered Title",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("studios").doc(STUDIO_A).collection("bookings").doc("book_1").update({
      notes: "Owner finalized",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Payment create succeeds, payment update fails (immutable ledger)
  const payRef = bobDb.collection("studios").doc(STUDIO_A).collection("payments").doc("pay_1");
  await assertSucceeds(
    payRef.set({
      studioId: STUDIO_A,
      memberUids: [OWNER_UID, STAFF_UID],
      createdBy: STAFF_UID,
      bookingId: "book_1",
      customerName: "Nadia Chen",
      amount: 100,
      paymentType: "DEPOSIT",
      paymentMethod: "CARD",
      recordedEpochMillis: Date.now() - 1000,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    payRef.update({
      amount: 9999,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Inventory, designs, expenses, and future timestamp rejection", async () => {
  await seedStudioA();
  const aliceDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("studios").doc(STUDIO_A).collection("designs").doc("des_future").set({
      studioId: STUDIO_A,
      memberUids: [OWNER_UID, STAFF_UID],
      createdBy: OWNER_UID,
      title: "Botanical Dagger",
      category: "Fine Line",
      tags: ["dagger", "floral"],
      favorite: true,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );

  // Valid design, inventory item, and expense
  await assertSucceeds(
    aliceDb.collection("studios").doc(STUDIO_A).collection("designs").doc("des_1").set({
      studioId: STUDIO_A,
      memberUids: [OWNER_UID, STAFF_UID],
      createdBy: OWNER_UID,
      title: "Botanical Dagger",
      category: "Fine Line",
      tags: ["dagger", "floral"],
      favorite: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("studios").doc(STUDIO_A).collection("inventory_items").doc("inv_1").set({
      studioId: STUDIO_A,
      memberUids: [OWNER_UID, STAFF_UID],
      createdBy: OWNER_UID,
      name: "3RL Cartridges",
      category: "Needles",
      quantity: 20,
      minStockAlert: 5,
      unit: "box",
      unitCost: 24.5,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("studios").doc(STUDIO_A).collection("expenses").doc("exp_1").set({
      studioId: STUDIO_A,
      memberUids: [OWNER_UID, STAFF_UID],
      createdBy: OWNER_UID,
      category: "SUPPLIES",
      title: "Dynamic Black Ink",
      amount: 48.0,
      expenseEpochMillis: Date.now() - 1000,
      createdAt: now,
      updatedAt: now,
    })
  );
});
