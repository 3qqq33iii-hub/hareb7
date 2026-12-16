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

test("users/{uid}: owner can create/read/update own profile; others and unauth denied", async () => {
  const now = new Date(Date.now() - 1000);
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "أحمد",
      phone: "967770000001",
      email: "alice@example.com",
      emailVerified: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "",
      phone: "",
      email: "alice@example.com",
      emailVerified: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fullName: "أحمد حريب",
      phone: "967770000001",
      emailVerified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field, cross-user read, and immutable createdAt tampering
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      fullName: "مخترق",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(aliceDb.collection("users").get());
});

test("ads: public can read; only owner can create/delete own ads", async () => {
  const now = new Date(Date.now() - 1000);
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertFails(
    unauthDb.collection("ads").doc("ad_1").set({
      userId: ALICE_UID,
      title: "جوال",
      price: 50000,
      category: "جوالات وإلكترونيات",
      sellerName: "أحمد",
      whatsappNumber: "967770000001",
      imageUrl: "https://example.com/1.jpg",
      imageUrls: ["https://example.com/1.jpg"],
      contactMethod: "whatsapp",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("ads").doc("ad_1").set({
      userId: ALICE_UID,
      title: "جوال ايفون",
      price: 120000,
      category: "جوالات وإلكترونيات",
      sellerName: "أحمد حريب",
      whatsappNumber: "967770000001",
      imageUrl: "https://example.com/1.jpg",
      imageUrls: ["https://example.com/1.jpg"],
      contactMethod: "whatsapp",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(unauthDb.collection("ads").get());
  await assertSucceeds(
    unauthDb.collection("ads").where("category", "==", "جوالات وإلكترونيات").get()
  );

  await assertFails(bobDb.collection("ads").doc("ad_1").delete());
  await assertSucceeds(aliceDb.collection("ads").doc("ad_1").delete());
});

test("banners: only active banners are readable; writes denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("banners").doc("b1").set({
      imageUrl: "https://example.com/b1.jpg",
      title: "عرض",
      sortOrder: 1,
      isActive: true,
    });
    await db.collection("banners").doc("b2").set({
      imageUrl: "https://example.com/b2.jpg",
      title: "مخفي",
      sortOrder: 2,
      isActive: false,
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(
    unauthDb.collection("banners").where("isActive", "==", true).get()
  );
  await assertFails(unauthDb.collection("banners").get());
  await assertFails(unauthDb.collection("banners").doc("b2").get());
});

test("chat_messages: scoped to participants and recipient read receipts", async () => {
  const now = new Date(Date.now() - 1000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();

  // Missing user profile cannot send chat messages (fail-closed)
  await assertFails(
    aliceDb.collection("chat_messages").doc("msg_no_profile").set({
      adId: "ad_1",
      senderId: ALICE_UID,
      recipientId: BOB_UID,
      participants: [ALICE_UID, BOB_UID],
      body: "رسالة بدون ملف",
      senderName: "أحمد",
      read: false,
      createdAt: now,
    })
  );

  // Create Alice's active user profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "أحمد",
      phone: "967770000001",
      email: "alice@example.com",
      emailVerified: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chat_messages").doc("msg_1").set({
      adId: "ad_1",
      senderId: ALICE_UID,
      recipientId: BOB_UID,
      participants: [ALICE_UID, BOB_UID],
      body: "هل المنتج متوفر؟",
      senderName: "أحمد",
      read: false,
      createdAt: now,
    })
  );

  await assertSucceeds(
    bobDb
      .collection("chat_messages")
      .where("participants", "array-contains", BOB_UID)
      .get()
  );
  await assertFails(bobDb.collection("chat_messages").get());
  await assertFails(charlieDb.collection("chat_messages").doc("msg_1").get());

  // Only recipient can mark read
  await assertFails(
    aliceDb.collection("chat_messages").doc("msg_1").update({
      read: true,
      readAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    bobDb.collection("chat_messages").doc("msg_1").update({
      read: true,
      readAt: new Date(Date.now() - 500),
    })
  );
});

test("contact_messages: allow create only, deny read/update/delete", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(
    unauthDb.collection("contact_messages").doc("c_1").set({
      senderName: "زائر",
      phoneOrEmail: "770000000",
      message: "استفسار",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(unauthDb.collection("contact_messages").doc("c_1").get());
});

test("chat_messages & users moderation: restricted/deleted users cannot create messages or self-unrestrict", async () => {
  const now = new Date(Date.now() - 1000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext("admin_1", {
    email: "harib1store@gmail.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "أحمد",
      phone: "967770000001",
      email: "alice@example.com",
      emailVerified: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular user cannot set restrictMessaging or isRestricted on themselves
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      restrictMessaging: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin can restrict Alice's messaging
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      isRestricted: false,
      restrictPosting: false,
      restrictMessaging: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice can still update her own name/phone, but cannot delete her restriction doc or send chat messages
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).delete());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fullName: "أحمد المحدث",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    aliceDb.collection("chat_messages").doc("blocked_msg_1").set({
      adId: "ad_1",
      senderId: ALICE_UID,
      recipientId: BOB_UID,
      participants: [ALICE_UID, BOB_UID],
      body: "رسالة ممنوعة",
      senderName: "أحمد",
      read: false,
      createdAt: new Date(Date.now() - 300),
    })
  );

  // Admin unrestricts messaging, Alice can send again
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      restrictMessaging: false,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(
    aliceDb.collection("chat_messages").doc("allowed_msg_1").set({
      adId: "ad_1",
      senderId: ALICE_UID,
      recipientId: BOB_UID,
      participants: [ALICE_UID, BOB_UID],
      body: "رسالة مسموحة",
      senderName: "أحمد",
      read: false,
      createdAt: new Date(Date.now() - 100),
    })
  );

  // Admin marks user deleted -> chat blocked permanently
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      isDeleted: true,
      isRestricted: true,
      updatedAt: new Date(Date.now() - 50),
    })
  );
  await assertFails(
    aliceDb.collection("chat_messages").doc("blocked_deleted_msg").set({
      adId: "ad_1",
      senderId: ALICE_UID,
      recipientId: BOB_UID,
      participants: [ALICE_UID, BOB_UID],
      body: "محاولة بعد الحذف",
      senderName: "أحمد",
      read: false,
      createdAt: new Date(Date.now() - 25),
    })
  );
});

test("admin can create missing users/{uid} restriction doc and immediately block messaging", async () => {
  const now = new Date(Date.now() - 1000);
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_1", {
    email: "harib1store@gmail.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    adminDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      fullName: "",
      phone: "",
      email: "",
      emailVerified: false,
      isRestricted: false,
      restrictPosting: false,
      restrictMessaging: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    bobDb.collection("chat_messages").doc("blocked_missing_doc_first").set({
      adId: "ad_1",
      senderId: BOB_UID,
      recipientId: ALICE_UID,
      participants: [BOB_UID, ALICE_UID],
      body: "محاولة إرسال بعد تقييد بدون ملف مسبق",
      senderName: "بائع",
      read: false,
      createdAt: new Date(Date.now() - 500),
    })
  );
});
