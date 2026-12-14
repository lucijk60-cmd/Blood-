const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = "demo-no-project";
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

test("Unauthenticated user: cannot read users or requests", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc("any_user").get());
  await assertFails(unauthDb.collection("requests").get());
});

test("Authenticated user: can create and read their own user profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Alice Rahman",
      bloodGroup: "O+",
      isAvailableDonor: true,
      createdAt: new Date(),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
});

test("Authenticated user: cannot read another user's profile", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      name: "Bob Hasan",
      bloodGroup: "A+",
      isAvailableDonor: false,
      createdAt: new Date(),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
});

test("Authenticated user: can create an active blood request and list active requests", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const reqId = "req_001";
  await assertSucceeds(
    aliceDb.collection("requests").doc(reqId).set({
      requestId: reqId,
      userId: ALICE_UID,
      patientName: "Patient X",
      bloodGroup: "B+",
      bagsCount: 2,
      whatsappNumber: "01711223344",
      status: "ACTIVE",
      createdAt: new Date(),
    })
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(
    bobDb.collection("requests").where("status", "==", "ACTIVE").get()
  );
});

test("Authenticated user: cannot modify another user's blood request", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("requests").doc("alice_req").set({
      requestId: "alice_req",
      userId: ALICE_UID,
      patientName: "Patient Alice",
      bloodGroup: "O-",
      bagsCount: 1,
      whatsappNumber: "01811223344",
      status: "ACTIVE",
      createdAt: new Date(),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("requests").doc("alice_req").update({
      status: "CANCELLED",
    })
  );
});

test("Requester can mark their own blood request as FULFILLED", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date();
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("requests").doc("alice_req_2").set({
      requestId: "alice_req_2",
      userId: ALICE_UID,
      patientName: "Patient Alice 2",
      bloodGroup: "O+",
      bagsCount: 1,
      whatsappNumber: "01811223344",
      status: "ACTIVE",
      createdAt: now,
    });
  });

  await assertSucceeds(
    aliceDb.collection("requests").doc("alice_req_2").update({
      status: "FULFILLED",
    })
  );
});

test("Authenticated user can create a social post and another user can read it", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const postId = "post_alice_001";
  await assertSucceeds(
    aliceDb.collection("social_posts").doc(postId).set({
      postId,
      userId: ALICE_UID,
      authorName: "Alice Rahman",
      authorEmail: "alice@example.com",
      caption: "রক্তদানের সচেতনতা",
      likeCount: 0,
      createdAt: new Date(),
    })
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(bobDb.collection("social_posts").doc(postId).get());
});

test("A user cannot create a social post for another user", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("social_posts").doc("post_alice_002").set({
      postId: "post_alice_002",
      userId: ALICE_UID,
      authorName: "Alice Rahman",
      caption: "অন্যের নামে পোস্ট",
      likeCount: 0,
      createdAt: new Date(),
    })
  );
});

test("Blood request with an invalid blood group is rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("requests").doc("req_bad_group").set({
      requestId: "req_bad_group",
      userId: ALICE_UID,
      patientName: "Patient X",
      bloodGroup: "Z+",
      bagsCount: 1,
      whatsappNumber: "01711223344",
      status: "ACTIVE",
      createdAt: new Date(),
    })
  );
});

test("Blood request with an absurd bag count is rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("requests").doc("req_bad_bags").set({
      requestId: "req_bad_bags",
      userId: ALICE_UID,
      patientName: "Patient X",
      bloodGroup: "B+",
      bagsCount: 5000,
      whatsappNumber: "01711223344",
      status: "ACTIVE",
      createdAt: new Date(),
    })
  );
});

test("Request owner cannot reassign the request to another user", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("requests").doc("req_own").set({
      requestId: "req_own",
      userId: ALICE_UID,
      patientName: "Patient X",
      bloodGroup: "B+",
      bagsCount: 1,
      whatsappNumber: "01711223344",
      status: "ACTIVE",
    });
  });
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("requests").doc("req_own").update({ userId: BOB_UID })
  );
});

test("Social post owner cannot reassign the post to another user", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("social_posts").doc("post_own").set({
      postId: "post_own",
      userId: ALICE_UID,
      caption: "hello",
    });
  });
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("social_posts").doc("post_own").update({ userId: BOB_UID })
  );
});

test("Regular users cannot read the admin list", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com" }).firestore();
  await assertFails(aliceDb.collection("admins").get());
});

test("Super admin can read the admin list", async () => {
  const adminDb = testEnv
    .authenticatedContext("super_1", { email: "jabedbsjb5.ss@gmail.com" })
    .firestore();
  await assertSucceeds(adminDb.collection("admins").get());
});

test("App update config must use an https download link", async () => {
  const adminDb = testEnv
    .authenticatedContext("super_1", { email: "jabedbsjb5.ss@gmail.com" })
    .firestore();
  await assertFails(
    adminDb.collection("app_config").doc("update").set({
      latestVersionCode: 7,
      latestVersionName: "1.6",
      apkDownloadUrl: "http://example.com/app.apk",
    })
  );
  await assertSucceeds(
    adminDb.collection("app_config").doc("update").set({
      latestVersionCode: 7,
      latestVersionName: "1.6",
      apkDownloadUrl: "https://example.com/app.apk",
    })
  );
});
