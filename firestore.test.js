const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_uid_1164";
const OWNER_EMAIL = "creatoradda1164@gmail.com";
const ALICE_UID = "alice_real_uid";
const ALICE_EMAIL = "alice.real@gmail.com";
const BOB_UID = "bob_real_uid";
const BOB_EMAIL = "bob.real@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function ownerDb() {
  return testEnv
    .authenticatedContext(OWNER_UID, {
      email: OWNER_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function aliceDb() {
  return testEnv
    .authenticatedContext(ALICE_UID, {
      email: ALICE_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function bobDb() {
  return testEnv
    .authenticatedContext(BOB_UID, {
      email: BOB_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function validGymConfigPayload() {
  const now = pastTime();
  return {
    gymName: "IronForge Fitness Club",
    gymBranch: "Indiranagar, Bengaluru",
    qrPayload: "GYMPULSE://CHECKIN/IRONFORGE-BLR-01",
    maxCapacity: 35,
    rate1M: 1200,
    rate3M: 3200,
    rate6M: 5800,
    activeOccupancy: 0,
    todayCheckIns: 0,
    activityEpochDay: 20819,
    createdAt: now,
    updatedAt: now,
  };
}

function validMemberCreatePayload(uid, email, name, phone) {
  const now = pastTime();
  return {
    userId: uid,
    email,
    name,
    phone,
    planType: "NONE",
    startEpochDay: 20819,
    expiryEpochDay: 20818,
    hasMembershipAccess: false,
    checkedInFloor: false,
    lastCheckInMillis: 0,
    lastCheckInEpochDay: 0,
    checkInCountToday: 0,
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

test("Unauthenticated users are blocked from all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("gym_config").doc("main").get());
  await assertFails(unauth.collection("members").get());
  await assertFails(
    unauth
      .collection("members")
      .doc(ALICE_UID)
      .set(validMemberCreatePayload(ALICE_UID, ALICE_EMAIL, "Alice", "+91 98765 43210"))
  );
});

test("Email spoofing defense: unverified owner email cannot assume admin access", async () => {
  const spoofOwnerDb = testEnv
    .authenticatedContext("attacker_uid", {
      email: OWNER_EMAIL,
      email_verified: false,
    })
    .firestore();

  await assertFails(
    spoofOwnerDb.collection("gym_config").doc("main").set(validGymConfigPayload())
  );
  await assertFails(spoofOwnerDb.collection("members").get());
});

test("Owner initializes gym_config/main, reads all members, grants plans, and removes member", async () => {
  const oDb = ownerDb();
  const aDb = aliceDb();

  // Owner initializes gym_config/main with zero fake occupancy
  await assertSucceeds(oDb.collection("gym_config").doc("main").set(validGymConfigPayload()));

  // Non-owner cannot overwrite global gym rates or list gym_config
  await assertFails(aDb.collection("gym_config").doc("main").update({ rate1M: 1 }));
  await assertFails(aDb.collection("gym_config").doc("main").update({ rate1M: 100 }));
  await assertFails(aDb.collection("gym_config").get());

  // Real member signs up with NONE plan and no access
  await assertSucceeds(
    aDb
      .collection("members")
      .doc(ALICE_UID)
      .set(validMemberCreatePayload(ALICE_UID, ALICE_EMAIL, "Alice Sharma", "+91 98765 43210"))
  );

  // Member cannot self-assign a plan or grant access
  await assertFails(
    aDb.collection("members").doc(ALICE_UID).update({
      planType: "6M",
      hasMembershipAccess: true,
      expiryEpochDay: 20999,
      updatedAt: pastTime(1000),
    })
  );

  // Member cannot self-delete; only Owner can delete members
  await assertFails(aDb.collection("members").doc(ALICE_UID).delete());

  // Owner lists all members & assigns 3M plan + access
  await assertSucceeds(oDb.collection("members").get());
  await assertSucceeds(
    oDb.collection("members").doc(ALICE_UID).update({
      planType: "3M",
      customRateInr: 3500,
      startEpochDay: 20819,
      expiryEpochDay: 20909,
      hasMembershipAccess: true,
      updatedAt: pastTime(1000),
    })
  );

  // Owner removes member
  await assertSucceeds(oDb.collection("members").doc(ALICE_UID).delete());
});

test("Strict PII isolation: Bob cannot read or query Alice's membership", async () => {
  const aDb = aliceDb();
  const bDb = bobDb();

  await assertSucceeds(
    aDb
      .collection("members")
      .doc(ALICE_UID)
      .set(validMemberCreatePayload(ALICE_UID, ALICE_EMAIL, "Alice Sharma", "+91 98765 43210"))
  );

  await assertSucceeds(aDb.collection("members").doc(ALICE_UID).get());
  await assertSucceeds(aDb.collection("members").where("userId", "==", ALICE_UID).get());

  // Cross-user get, unfiltered list, and spoofed query all fail
  await assertFails(bDb.collection("members").doc(ALICE_UID).get());
  await assertFails(bDb.collection("members").get());
  await assertFails(bDb.collection("members").where("userId", "==", ALICE_UID).get());
});

test("Member can edit their own workout exercises and diet meals, but not Bob's", async () => {
  const aDb = aliceDb();
  const bDb = bobDb();
  const now = pastTime();

  await assertSucceeds(
    aDb
      .collection("members")
      .doc(ALICE_UID)
      .set(validMemberCreatePayload(ALICE_UID, ALICE_EMAIL, "Alice Sharma", "+91 98765 43210"))
  );

  // Alice adds, edits, toggles, and deletes her own exercise (NO "id" field in payload)
  const exRef = aDb.collection("members").doc(ALICE_UID).collection("exercises").doc("ex_1");
  await assertSucceeds(
    exRef.set({
      userId: ALICE_UID,
      dayIndex: 1,
      dayTitle: "Day 1 - Push",
      exerciseName: "Incline Dumbbell Press",
      sets: 4,
      reps: "10-12",
      completedSets: 0,
      aiGenerated: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    exRef.update({
      exerciseName: "Barbell Bench Press",
      sets: 5,
      completedSets: 2,
      updatedAt: pastTime(1000),
    })
  );

  // Shadow field or @DocumentId 'id' inside payload must fail
  await assertFails(
    aDb.collection("members").doc(ALICE_UID).collection("exercises").doc("ex_bad").set({
      id: "ex_bad",
      userId: ALICE_UID,
      dayIndex: 1,
      dayTitle: "Day 1",
      exerciseName: "Bad",
      sets: 3,
      reps: "10",
      completedSets: 0,
      aiGenerated: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read or mutate Alice's exercises or meals
  await assertFails(bDb.collection("members").doc(ALICE_UID).collection("exercises").get());
  await assertFails(bDb.collection("members").doc(ALICE_UID).collection("exercises").doc("ex_1").delete());

  // Alice adds & updates her dietMeta and dietMeals
  const metaRef = aDb.collection("members").doc(ALICE_UID).collection("dietMeta").doc("current");
  await assertSucceeds(
    metaRef.set({
      userId: ALICE_UID,
      planTitle: "Custom Indian Plan",
      goal: "Muscle Gain",
      dietPreference: "Pure Veg",
      budgetTier: "Student Budget",
      totalCalories: 520,
      totalProteinGrams: 30,
      createdAt: now,
      updatedAt: now,
    })
  );
  const mealRef = aDb.collection("members").doc(ALICE_UID).collection("dietMeals").doc("meal_1");
  await assertSucceeds(
    mealRef.set({
      userId: ALICE_UID,
      mealOrder: 1,
      mealSlot: "Breakfast",
      foodItems: "Moong Dal Chilla + Paneer",
      calories: 520,
      proteinGrams: 30,
      carbsGrams: 48,
      fatsGrams: 16,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    mealRef.update({
      foodItems: "Besan Chilla + Curd",
      calories: 480,
      proteinGrams: 26,
      updatedAt: pastTime(1000),
    })
  );
  await assertSucceeds(mealRef.delete());
  await assertSucceeds(exRef.delete());
});

test("Active member can check in & update floor activity counters; non-active member cannot", async () => {
  const oDb = ownerDb();
  const aDb = aliceDb();

  await assertSucceeds(oDb.collection("gym_config").doc("main").set(validGymConfigPayload()));
  await assertSucceeds(
    aDb
      .collection("members")
      .doc(ALICE_UID)
      .set(validMemberCreatePayload(ALICE_UID, ALICE_EMAIL, "Alice Sharma", "+91 98765 43210"))
  );

  // Without Owner access, check-in is rejected
  await assertFails(
    aDb.collection("members").doc(ALICE_UID).update({
      checkedInFloor: true,
      lastCheckInMillis: Date.now(),
      lastCheckInEpochDay: 20819,
      checkInCountToday: 1,
      updatedAt: pastTime(1000),
    })
  );
  await assertFails(
    aDb.collection("gym_config").doc("main").update({
      activeOccupancy: 1,
      todayCheckIns: 1,
      activityEpochDay: 20819,
      updatedAt: pastTime(1000),
    })
  );

  // Owner grants active plan & access
  await assertSucceeds(
    oDb.collection("members").doc(ALICE_UID).update({
      planType: "1M",
      startEpochDay: 20819,
      expiryEpochDay: 20849,
      hasMembershipAccess: true,
      updatedAt: pastTime(1000),
    })
  );

  // Active member checks in & updates live floor counters
  await assertSucceeds(
    aDb.collection("members").doc(ALICE_UID).update({
      checkedInFloor: true,
      lastCheckInMillis: Date.now(),
      lastCheckInEpochDay: 20819,
      checkInCountToday: 1,
      updatedAt: pastTime(500),
    })
  );
  await assertSucceeds(
    aDb.collection("gym_config").doc("main").update({
      activeOccupancy: 1,
      todayCheckIns: 1,
      activityEpochDay: 20819,
      updatedAt: pastTime(500),
    })
  );
});
