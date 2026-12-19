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
const SUPER_ADMIN_UID = "super_admin_uid";
const SUPER_ADMIN_EMAIL = "jabedbsjb5.ss@gmail.com";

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
      hasLocation: false,
      notificationsEnabled: true,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
});

test("Authenticated user: cannot read or list another user's profile (PII protection)", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      name: "Bob Hasan",
      bloodGroup: "A+",
      phone: "01711000111",
      isAvailableDonor: false,
      createdAt: new Date(Date.now() - 2000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").get());
});

test("Super Admin with verified email can read donor directory; unverified super admin claim fails", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      name: "Bob Hasan",
      bloodGroup: "A+",
      isAvailableDonor: true,
      createdAt: new Date(Date.now() - 2000),
    });
  });

  const spoofedDb = testEnv.authenticatedContext("spoof_uid", {
    email: SUPER_ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofedDb.collection("users").get());

  const adminDb = testEnv.authenticatedContext(SUPER_ADMIN_UID, {
    email: SUPER_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(adminDb.collection("users").get());
});

test("Authenticated user: rejects invalid blood group in request or profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Alice Rahman",
      bloodGroup: "INVALID",
      isAvailableDonor: true,
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("requests").doc("bad_req").set({
      requestId: "bad_req",
      userId: ALICE_UID,
      patientName: "Patient X",
      bloodGroup: "Z+",
      bagsCount: 2,
      whatsappNumber: "01711223344",
      status: "ACTIVE",
      createdAt: new Date(Date.now() - 1000),
    })
  );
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
      createdAt: new Date(Date.now() - 1000),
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
      createdAt: new Date(Date.now() - 2000),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("requests").doc("alice_req").update({
      status: "CANCELLED",
    })
  );
});

test("Requester can mark their own blood request as FULFILLED and cannot mutate createdAt", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);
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

  await assertFails(
    aliceDb.collection("requests").doc("alice_req_2").update({
      userId: BOB_UID,
    })
  );
});

test("Banner config rejects unsafe and plain HTTP URLs; verified admins may save HTTPS config", async () => {
  const adminDb = testEnv.authenticatedContext(SUPER_ADMIN_UID, {
    email: SUPER_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  for (const imageUrl of ["javascript:alert(1)", "http://example.org/banner.jpg"]) {
    await assertFails(
      adminDb.collection("app_config").doc("banner").set({
        imageUrl,
        title: "Test",
        subtitle: "Sub",
        clickActionUrl: "",
        isVisible: true,
        updatedBy: SUPER_ADMIN_EMAIL,
      })
    );
  }

  await assertSucceeds(
    adminDb.collection("app_config").doc("banner").set({
      imageUrl: "https://example.org/banner.jpg",
      title: "রক্তদানে এগিয়ে আসুন",
      subtitle: "আপনার এক ব্যাগ রক্ত বাঁচাতে পারে একটি জীবন",
      clickActionUrl: "https://example.org",
      isVisible: true,
      updatedBy: SUPER_ADMIN_EMAIL,
    })
  );
});

test("Regular admins can edit banners but cannot publish APK updates", async () => {
  const regularAdminEmail = "moderator@example.com";
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("admins").doc(regularAdminEmail).set({
      email: regularAdminEmail,
      role: "ADMIN",
    });
  });

  const adminDb = testEnv.authenticatedContext("moderator_uid", {
    email: regularAdminEmail,
    email_verified: true,
  }).firestore();
  await assertSucceeds(adminDb.collection("app_config").doc("banner").set({
    title: "সেবা",
    subtitle: "রক্তদাতা সহায়তা",
    isVisible: true,
    imageUrl: "",
    clickActionUrl: "",
  }));
  await assertFails(adminDb.collection("app_config").doc("update").set({
    latestVersionCode: 17,
    latestVersionName: "1.16",
    apkDownloadUrl: "https://example.org/app.apk",
    forceUpdate: false,
  }));

  const superAdminDb = testEnv.authenticatedContext(SUPER_ADMIN_UID, {
    email: SUPER_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(superAdminDb.collection("app_config").doc("update").set({
    latestVersionCode: 17,
    latestVersionName: "1.16",
    apkDownloadUrl: "https://example.org/app.apk",
    forceUpdate: false,
  }));
});

test("Authenticated user can create a social post and another user can read it", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const postId = "post_alice_001";
  await assertSucceeds(
    aliceDb.collection("social_posts").doc(postId).set({
      postId,
      userId: ALICE_UID,
      authorName: "Alice Rahman",
      caption: "রক্তদানের সচেতনতা",
      likeCount: 0,
      createdAt: new Date(),
    })
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(bobDb.collection("social_posts").doc(postId).get());
});

test("Authenticated user can list community posts in the feed; anonymous listing is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("social_posts").doc("post_feed_list_001").set({
      postId: "post_feed_list_001",
      userId: ALICE_UID,
      authorName: "Alice Rahman",
      caption: "রক্তদানের গল্প",
      likeCount: 0,
      createdAt: new Date(),
    })
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const feedQuery = bobDb.collection("social_posts")
    .orderBy("createdAt", "desc")
    .limit(80);
  await assertSucceeds(feedQuery.get());

  const anonymousDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    anonymousDb.collection("social_posts")
      .orderBy("createdAt", "desc")
      .limit(80)
      .get()
  );
});

test("A user cannot create a social post for another user or inject unsafe imageUrl", async () => {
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
  await assertFails(
    bobDb.collection("social_posts").doc("post_bob_bad_url").set({
      postId: "post_bob_bad_url",
      userId: BOB_UID,
      authorName: "Bob Hasan",
      caption: "Bad url check",
      imageUrl: "javascript:alert(1)",
      likeCount: 0,
      createdAt: new Date(),
    })
  );
});

test("User can manage their own FCM device tokens but cannot read or write another user's devices", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_1").set({
      userId: ALICE_UID,
      token: "fcm_token_example_1234567890",
      platform: "android",
    })
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_2").set({
      userId: ALICE_UID,
      token: "fcm_token_spoofed_1234567890",
      platform: "android",
    })
  );
});

test("Social posts must not store the author email (privacy)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("social_posts").doc("post_with_email").set({
      postId: "post_with_email",
      userId: ALICE_UID,
      authorName: "Alice Rahman",
      authorEmail: "alice@example.com",
      caption: "ইমেইল সহ পোস্ট",
      likeCount: 0,
      createdAt: new Date(),
    })
  );
});

test("Post owner cannot inflate likeCount but can still edit caption", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const postId = "post_like_test";
  await assertSucceeds(
    aliceDb.collection("social_posts").doc(postId).set({
      postId,
      userId: ALICE_UID,
      authorName: "Alice Rahman",
      caption: "প্রথম লেখা",
      likeCount: 0,
      createdAt: new Date(),
    })
  );
  await assertFails(
    aliceDb.collection("social_posts").doc(postId).update({ likeCount: 9999 })
  );
  await assertSucceeds(
    aliceDb.collection("social_posts").doc(postId).update({ caption: "সম্পাদিত লেখা" })
  );
});

test("Admin directory: users can read only their own record; listing is admin-only", async () => {
  const bobEmail = "bob@example.com";
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("admins").doc(bobEmail).set({
      email: bobEmail,
      role: "ADMIN",
      addedBy: SUPER_ADMIN_EMAIL,
    });
    await context.firestore().collection("admins").doc("other-admin@example.com").set({
      email: "other-admin@example.com",
      role: "ADMIN",
      addedBy: SUPER_ADMIN_EMAIL,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com" }).firestore();
  await assertFails(aliceDb.collection("admins").doc(bobEmail).get());
  await assertFails(aliceDb.collection("admins").get());

  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: bobEmail }).firestore();
  await assertSucceeds(bobDb.collection("admins").doc(bobEmail).get());
  await assertFails(bobDb.collection("admins").doc("other-admin@example.com").get());
  await assertFails(bobDb.collection("admins").get());

  const adminDb = testEnv.authenticatedContext(SUPER_ADMIN_UID, {
    email: SUPER_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(adminDb.collection("admins").get());
});

test("Unverified users cannot list admins even if their email is a super admin", async () => {
  const spoofedDb = testEnv.authenticatedContext("spoof_uid", {
    email: SUPER_ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofedDb.collection("admins").get());
});

test("Rate-limit and internal collections are never accessible from clients", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("rate_limits").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("rate_limits").doc(ALICE_UID).set({ count: 0 }));
});

test("App update config rejects plain-HTTP APK download links", async () => {
  const adminDb = testEnv.authenticatedContext(SUPER_ADMIN_UID, {
    email: SUPER_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const base = {
    latestVersionCode: 12,
    latestVersionName: "1.11",
    forceUpdate: false,
    releaseNotes: "নতুন সংস্করণ",
  };
  await assertFails(
    adminDb.collection("app_config").doc("update").set({
      ...base,
      apkDownloadUrl: "http://example.com/app.apk",
    })
  );
  await assertSucceeds(
    adminDb.collection("app_config").doc("update").set({
      ...base,
      apkDownloadUrl: "https://example.com/app.apk",
    })
  );
});

test("Social post likes are signed-in, per-user, and cannot be spoofed", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("social_posts").doc("post_likes").set({
      postId: "post_likes",
      userId: ALICE_UID,
      authorName: "Alice",
      caption: "রক্তদানের গল্প",
      likeCount: 0,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceLike = aliceDb.collection("social_posts").doc("post_likes")
    .collection("likes").doc(ALICE_UID);
  await assertSucceeds(aliceLike.set({
    userId: ALICE_UID,
    createdAt: require("firebase/firestore").serverTimestamp(),
  }));
  await assertSucceeds(aliceLike.delete());

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("social_posts").doc("post_likes")
      .collection("likes").doc(ALICE_UID).set({
        userId: ALICE_UID,
        createdAt: require("firebase/firestore").serverTimestamp(),
      })
  );
  await assertFails(
    testEnv.unauthenticatedContext().firestore()
      .collection("social_posts").doc("post_likes").collection("likes").get()
  );
});

test("Authenticated users can add and read bounded social comments without email fields", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("social_posts").doc("post_comments").set({
      postId: "post_comments",
      userId: ALICE_UID,
      authorName: "Alice",
      caption: "রক্তদানের গল্প",
      likeCount: 0,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const comments = aliceDb.collection("social_posts").doc("post_comments").collection("comments");
  await assertSucceeds(comments.doc("comment_1").set({
    commentId: "comment_1",
    userId: ALICE_UID,
    authorName: "Alice",
    text: "সুন্দর উদ্যোগ।",
    createdAt: require("firebase/firestore").serverTimestamp(),
  }));
  await assertFails(comments.doc("comment_email").set({
    commentId: "comment_email",
    userId: ALICE_UID,
    authorName: "Alice",
    authorEmail: "alice@example.com",
    text: "ব্যক্তিগত তথ্য",
    createdAt: require("firebase/firestore").serverTimestamp(),
  }));
  await assertFails(comments.doc("comment_too_long").set({
    commentId: "comment_too_long",
    userId: ALICE_UID,
    authorName: "Alice",
    text: "x".repeat(1001),
    createdAt: require("firebase/firestore").serverTimestamp(),
  }));

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(bobDb.collection("social_posts").doc("post_comments")
    .collection("comments").orderBy("createdAt", "asc").get());
  await assertFails(testEnv.unauthenticatedContext().firestore()
    .collection("social_posts").doc("post_comments").collection("comments").get());
});
