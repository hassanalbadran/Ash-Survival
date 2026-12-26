const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_survivor_1";
const BOB_UID = "bob_survivor_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(userId, now) {
  return {
    userId,
    displayName: "Lyra",
    selectedOutfit: "VANGUARD",
    selectedHairStyle: "HIGH_PONYTAIL",
    selectedHairColor: "#261C18",
    selectedSkinTone: "#E4B89B",
    qualityPreset: "BALANCED",
    totalKills: 0,
    bestDaySurvived: 1,
    level: 1,
    xp: 0,
    createdAt: now,
    updatedAt: now,
  };
}

function validWorld(userId, now) {
  return {
    userId,
    name: "Dead City",
    seed: 123456,
    width: 180,
    height: 72,
    dayCount: 1,
    timeOfDay: 0.25,
    playerX: 90.0,
    playerY: 20.0,
    health: 100.0,
    maxHealth: 100.0,
    hunger: 100.0,
    energy: 100.0,
    kills: 0,
    score: 0,
    inventoryCsv: "PICKAXE_IRON:1,KATANA:1,PISTOL:1,AMMO:24,TORCH:8,WOOD:12,BANDAGE:3",
    equippedSlot: 1,
    unlockedOutfitsCsv: "VANGUARD,CRIMSON",
    exploredZonesCsv: "4,5",
    worldDeltasCsv: "",
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated user cannot read or write profiles or worlds", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, now)));
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("worlds").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("worlds").doc("world_1").set(validWorld(ALICE_UID, now))
  );
});

test("Owner can create, read, partially update profile and rejects ghost/invalid fields", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const profileRef = alice.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfile(ALICE_UID, created)));
  await assertSucceeds(profileRef.get());

  // Partial update matching Kotlin repository
  await assertSucceeds(
    profileRef.update({
      selectedOutfit: "CRIMSON",
      qualityPreset: "ULTRA",
      totalKills: 15,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid enum
  await assertFails(
    profileRef.update({
      qualityPreset: "EXTREME_INVALID",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    profileRef.update({
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("Owner can create, list, update, delete worlds; cross-user is denied", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const worldsCol = alice.collection("users").doc(ALICE_UID).collection("worlds");
  // Empty list query succeeds (no resource.data reference)
  await assertSucceeds(worldsCol.get());

  const worldRef = worldsCol.doc("world_alpha");
  await assertSucceeds(worldRef.set(validWorld(ALICE_UID, created)));

  // Mirror Kotlin list query
  await assertSucceeds(worldsCol.orderBy("updatedAt", "desc").get());

  // Partial save update matching Kotlin repository
  await assertSucceeds(
    worldRef.update({
      dayCount: 2,
      timeOfDay: 0.65,
      playerX: 102.5,
      playerY: 18.0,
      kills: 7,
      score: 350,
      worldDeltasCsv: "90:22:0;91:22:11",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject id field injection on create
  await assertFails(
    worldsCol.doc("world_bad").set({
      ...validWorld(ALICE_UID, created),
      id: "world_bad",
    })
  );

  // Reject seed tampering on update
  await assertFails(
    worldRef.update({
      seed: 999999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write/delete strictly denied
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("worlds").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("worlds").doc("world_alpha").get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("worlds").doc("world_alpha").update({
      kills: 999,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("worlds").doc("world_alpha").delete());

  // Owner can delete
  await assertSucceeds(worldRef.delete());
});
