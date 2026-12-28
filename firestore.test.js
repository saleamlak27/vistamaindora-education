const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_123";
const ADMIN_EMAIL = "smdy12212722@gmail.com";
const BUYER_UID = "buyer_456";
const OTHER_UID = "other_789";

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

function sampleCourse(now) {
  return {
    title: "Java Core Foundations",
    description: "Master core language concepts, OOP patterns, and hands-on projects.",
    category: "JAVA",
    instructorName: "Lead Instructor",
    instructorRole: "Senior Engineer",
    priceUsd: 25,
    priceEtb: 3000,
    rating: 4.9,
    durationHours: 12,
    assetFileName: "java_core.pdf",
    assetMimeType: "application/pdf",
    assetSizeBytes: 1024,
    chunkCount: 1,
    published: true,
    createdByEmail: ADMIN_EMAIL,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users cannot read or write courses or profiles", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("courses").where("published", "==", true).get());
  await assertFails(unauthDb.collection("users").doc(BUYER_UID).get());
});

test("Verified admin can create course and chunk; unverified email spoofing is blocked", async () => {
  const now = new Date(Date.now() - 2000);
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const spoofDb = testEnv
    .authenticatedContext("spoof_1", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();

  await assertFails(spoofDb.collection("courses").doc("course_1").set(sampleCourse(now)));
  await assertSucceeds(adminDb.collection("courses").doc("course_1").set(sampleCourse(now)));
  await assertSucceeds(
    adminDb.collection("courses").doc("course_1").collection("chunks").doc("chunk_0").set({
      courseId: "course_1",
      chunkIndex: 0,
      dataBase64: "JVBERi0xLjQK",
      createdAt: now,
    })
  );
});

test("Buyer cannot unlock chunk with PENDING manual transfer; admin PAID unlocks it", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("courses").doc("course_1").set(sampleCourse(now));
    await db.collection("courses").doc("course_1").collection("chunks").doc("chunk_0").set({
      courseId: "course_1",
      chunkIndex: 0,
      dataBase64: "JVBERi0xLjQK",
      createdAt: now,
    });
  });

  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const buyerDb = testEnv.authenticatedContext(BUYER_UID, { email: "buyer@gmail.com", email_verified: true }).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID, { email: "other@gmail.com", email_verified: true }).firestore();

  // Before purchase -> denied
  await assertFails(
    buyerDb.collection("courses").doc("course_1").collection("chunks").doc("chunk_0").get()
  );

  // Valid published query succeeds
  await assertSucceeds(buyerDb.collection("courses").where("published", "==", true).get());
  // Unfiltered query by non-admin fails
  await assertFails(buyerDb.collection("courses").get());

  // Non-admin cannot self-approve GREY_USA as PAID
  await assertFails(
    buyerDb.collection("users").doc(BUYER_UID).collection("purchases").doc("course_1").set({
      userId: BUYER_UID,
      courseId: "course_1",
      courseTitle: "Java Core Foundations",
      courseCategory: "JAVA",
      instructorName: "Lead Instructor",
      amountUsd: 25,
      amountEtb: 3000,
      paymentMethod: "GREY_USA",
      transactionRef: "VM-GREY-20261227-1001",
      paymentStatus: "PAID",
      assetFileName: "java_core.pdf",
      assetMimeType: "application/pdf",
      assetSizeBytes: 1024,
      localFileSaved: false,
      progressPercent: 0,
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Manual GREY_USA order created as PENDING succeeds, chunk still locked
  await assertSucceeds(
    buyerDb.collection("users").doc(BUYER_UID).collection("purchases").doc("course_1").set({
      userId: BUYER_UID,
      courseId: "course_1",
      courseTitle: "Java Core Foundations",
      courseCategory: "JAVA",
      instructorName: "Lead Instructor",
      amountUsd: 25,
      amountEtb: 3000,
      paymentMethod: "GREY_USA",
      transactionRef: "VM-GREY-20261227-1001",
      paymentStatus: "PENDING",
      assetFileName: "java_core.pdf",
      assetMimeType: "application/pdf",
      assetSizeBytes: 1024,
      localFileSaved: false,
      progressPercent: 0,
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    buyerDb.collection("courses").doc("course_1").collection("chunks").doc("chunk_0").get()
  );

  // Non-admin cannot forge PAID audit log
  await assertFails(
    buyerDb.collection("payment_orders").doc("order_1").collection("audit_logs").doc("log_1").set({
      orderId: "order_1",
      actorEmail: "buyer@gmail.com",
      previousStatus: "PENDING",
      newStatus: "PAID",
      note: "Spoofed",
      createdAt: now,
    })
  );

  // Admin marks purchase PAID -> buyer can read chunk; other user denied
  await assertSucceeds(
    adminDb.collection("users").doc(BUYER_UID).collection("purchases").doc("course_1").update({
      paymentStatus: "PAID",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    buyerDb.collection("courses").doc("course_1").collection("chunks").doc("chunk_0").get()
  );
  await assertFails(
    otherDb.collection("courses").doc("course_1").collection("chunks").doc("chunk_0").get()
  );
});

test("User profile isolation and partial updates", async () => {
  const now = new Date(Date.now() - 5000);
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  await assertSucceeds(
    buyerDb.collection("users").doc(BUYER_UID).set({
      userId: BUYER_UID,
      email: "buyer@gmail.com",
      displayName: "Learner",
      totalLearningMinutes: 0,
      dailyStreak: 0,
      weeklyMinutes: [0, 0, 0, 0, 0, 0, 0],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(otherDb.collection("users").doc(BUYER_UID).get());
  await assertSucceeds(
    buyerDb.collection("users").doc(BUYER_UID).update({
      totalLearningMinutes: 30,
      weeklyMinutes: [30, 0, 0, 0, 0, 0, 0],
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Private conversation access is strictly participant-only and admin", async () => {
  const now = new Date(Date.now() - 2000);
  const buyerDb = testEnv.authenticatedContext(BUYER_UID, { email: "buyer@gmail.com", email_verified: true }).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID, { email: "other@gmail.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  await assertSucceeds(
    buyerDb.collection("conversations").doc("conv_1").set({
      participantIds: [BUYER_UID, ADMIN_UID],
      participantNames: { [BUYER_UID]: "Student", [ADMIN_UID]: "Admin" },
      participantRoles: { [BUYER_UID]: "STUDENT", [ADMIN_UID]: "SUPER_ADMIN" },
      topic: "Support",
      lastMessage: "Hello",
      lastSenderId: BUYER_UID,
      unreadCounts: { [BUYER_UID]: 0, [ADMIN_UID]: 1 },
      typing: {},
      createdAt: now,
      updatedAt: now,
    })
  );

  // Third party cannot read or list conversation
  await assertFails(otherDb.collection("conversations").doc("conv_1").get());
  // Admin can read
  await assertSucceeds(adminDb.collection("conversations").doc("conv_1").get());

  // Non-admin cannot self-escalate role in directory_users
  await assertFails(
    otherDb.collection("directory_users").doc(OTHER_UID).set({
      userId: OTHER_UID,
      displayName: "Sneaky",
      role: "SUPER_ADMIN",
      online: true,
      blocked: false,
      updatedAt: now,
    })
  );
});

test("Social media links block unsafe javascript URLs and non-admin edits", async () => {
  const now = new Date(Date.now() - 2000);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const buyerDb = testEnv.authenticatedContext(BUYER_UID, { email: "buyer@gmail.com", email_verified: true }).firestore();

  await assertFails(
    buyerDb.collection("social_media_links").doc("telegram_community").set({
      platform: "TELEGRAM_COMMUNITY",
      label: "Telegram",
      url: "https://t.me/NSWBG_Tech",
      enabled: true,
      sortOrder: 1,
      updatedAt: now,
    })
  );
  await assertFails(
    adminDb.collection("social_media_links").doc("bad_link").set({
      platform: "BAD",
      label: "Bad",
      url: "javascript:alert(1)",
      enabled: true,
      sortOrder: 9,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("social_media_links").doc("telegram_community").set({
      platform: "TELEGRAM_COMMUNITY",
      label: "Telegram Community",
      url: "https://t.me/NSWBG_Tech",
      enabled: true,
      sortOrder: 1,
      updatedAt: now,
    })
  );
});

