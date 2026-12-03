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

test("Unauthenticated user: cannot read or write leaderboard or user scores", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(
    unauthDb
      .collection("leaderboard")
      .where("score", ">=", 0)
      .orderBy("score", "desc")
      .limit(50)
      .get()
  );

  await assertFails(
    unauthDb.collection("leaderboard").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      score: 1200,
      lines: 10,
      level: 2,
      gamesPlayed: 1,
      mode: "MARATHON",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("scores").get()
  );
});

test("Authenticated owner: valid leaderboard create, partial update, and filtered list query succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      score: 2400,
      lines: 18,
      level: 3,
      gamesPlayed: 1,
      mode: "MARATHON",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update: higher score and gamesPlayed, preserving createdAt
  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).update({
      displayName: "Alice Pro",
      score: 4800,
      lines: 34,
      level: 5,
      gamesPlayed: 2,
      mode: "MARATHON",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Exact Kotlin query: whereGreaterThanOrEqualTo("score", 0).orderBy("score", DESC).limit(50)
  await assertSucceeds(
    aliceDb
      .collection("leaderboard")
      .where("score", ">=", 0)
      .orderBy("score", "desc")
      .limit(50)
      .get()
  );

  // Unfiltered leaderboard query must fail
  await assertFails(aliceDb.collection("leaderboard").get());
});

test("Leaderboard security bounds: reject ghost fields, @DocumentId id, future timestamps, score regression, and cross-user writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Seed Bob's leaderboard entry
  await assertSucceeds(
    bobDb.collection("leaderboard").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      score: 5000,
      lines: 40,
      level: 5,
      gamesPlayed: 3,
      mode: "SPRINT",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Alice cannot update Bob's leaderboard entry
  await assertFails(
    aliceDb.collection("leaderboard").doc(BOB_UID).update({
      score: 999999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice cannot inject @DocumentId `id` or ghost field
  await assertFails(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set({
      id: ALICE_UID,
      userId: ALICE_UID,
      displayName: "Alice",
      score: 1000,
      lines: 5,
      level: 1,
      gamesPlayed: 1,
      mode: "MARATHON",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      score: 1000,
      lines: 5,
      level: 1,
      gamesPlayed: 1,
      mode: "MARATHON",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Score regression rejected on update
  await assertFails(
    bobDb.collection("leaderboard").doc(BOB_UID).update({
      score: 100,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User scores subcollection: owner can create/list own runs; cross-user read/write and updates denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scores").doc("run_1").set({
      userId: ALICE_UID,
      score: 3600,
      lines: 24,
      level: 4,
      durationSec: 185,
      mode: "MARATHON",
      createdAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scores").get()
  );

  // Update is immutable/denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("scores").doc("run_1").update({
      score: 9999,
    })
  );

  // Bob cannot read or write Alice's scores
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("scores").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("scores").doc("run_2").set({
      userId: ALICE_UID,
      score: 100,
      lines: 1,
      level: 1,
      durationSec: 10,
      mode: "MARATHON",
      createdAt: past,
    })
  );
});
