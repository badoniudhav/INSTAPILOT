const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_123";
const BOB_UID = "bob_creator_456";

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

function validReelPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Desk Setup Cinematic B-Roll",
    description: "Minimalist studio lighting transition",
    category: "Tech & AI",
    status: "PENDING",
    videoUri: "demo://sample_tech",
    fileName: "desk_setup.mp4",
    durationSec: 18,
    fileSizeMb: 14.5,
    thumbnailResKey: "img_reel_tech",
    demoAsset: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validConfigPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    automationStatus: "PAUSED",
    automationEnabled: false,
    dailyPostHour: 18,
    dailyPostMinute: 30,
    dailyReelQuantity: 1,
    defaultLanguage: "English",
    defaultCaptionStyle: "Viral Hook",
    hashtagCount: 12,
    avoidRepetitiveCaptions: true,
    notifyOnPublish: true,
    notifyOnFailure: true,
    notifyOnEmptyQueue: true,
    notifyOnTokenExpiry: true,
    igConnectionMode: "DEMO_MODE",
    igHandle: "@instapilot.demo",
    igAccountName: "InstaPilot Demo Creator",
    igFollowersCount: 14200,
    igTokenStatus: "DEMO_ACTIVE",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write any InstaPilot collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection(`users/${ALICE_UID}/reels`).get());
  await assertFails(
    unauth.collection(`users/${ALICE_UID}/reels`).doc("reel_1").set(validReelPayload(ALICE_UID))
  );
  await assertFails(unauth.collection(`users/${ALICE_UID}/config`).doc("automation").get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/publish_logs`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/notifications`).get());
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's Reels, Config, Logs, and Notifications", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`users/${ALICE_UID}/reels/reel_1`).set(validReelPayload(ALICE_UID));
    await db.doc(`users/${ALICE_UID}/config/automation`).set(validConfigPayload(ALICE_UID));
  });

  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bob.doc(`users/${ALICE_UID}/reels/reel_1`).get());
  await assertFails(bob.collection(`users/${ALICE_UID}/reels`).get());
  await assertFails(bob.doc(`users/${ALICE_UID}/reels/reel_1`).update({ title: "Hijacked" }));
  await assertFails(bob.doc(`users/${ALICE_UID}/reels/reel_1`).delete());
  await assertFails(bob.doc(`users/${ALICE_UID}/config/automation`).get());
  await assertFails(bob.doc(`users/${ALICE_UID}/reels/reel_2`).set(validReelPayload(BOB_UID)));
});

test("Reel Library: valid create, partial update, terminal PUBLISHED lock, and @DocumentId rejection", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const reelRef = alice.doc(`users/${ALICE_UID}/reels/reel_1`);

  // Create succeeds without `id` field
  await assertSucceeds(reelRef.set(validReelPayload(ALICE_UID)));

  // Reject ghost `@DocumentId` id field or oversized title
  await assertFails(
    alice.doc(`users/${ALICE_UID}/reels/reel_bad`).set(validReelPayload(ALICE_UID, { id: "reel_bad" }))
  );
  await assertFails(
    alice.doc(`users/${ALICE_UID}/reels/reel_bad2`).set(validReelPayload(ALICE_UID, { title: "x".repeat(121) }))
  );
  // Reject future client timestamp
  await assertFails(
    alice.doc(`users/${ALICE_UID}/reels/reel_future`).set(
      validReelPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  // Partial update: AI caption + status -> PUBLISHED
  await assertSucceeds(
    reelRef.update({
      aiCaption: "Elevate your desk game in 2026.",
      aiHashtags: ["#desksetup", "#techreels", "#creatorstudio"],
      captionLanguage: "English",
      captionStyle: "Viral Hook",
      status: "PUBLISHED",
      publishedAtEpochMs: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state lock: cannot revert PUBLISHED back to PENDING
  await assertFails(
    reelRef.update({
      status: "PENDING",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Cannot mutate immutable createdAt
  await assertFails(
    reelRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Publish Logs, Config, and Notifications enforce strict schemas and queries", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(alice.doc(`users/${ALICE_UID}/config/automation`).set(validConfigPayload(ALICE_UID)));
  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/config/automation`).update({
      automationStatus: "ACTIVE",
      automationEnabled: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Non-automation config doc ID must fail
  await assertFails(alice.doc(`users/${ALICE_UID}/config/other`).set(validConfigPayload(ALICE_UID)));

  // Publish log create & read
  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/publish_logs/log_1`).set({
      userId: ALICE_UID,
      reelId: "reel_1",
      reelTitle: "Desk Setup Cinematic B-Roll",
      thumbnailResKey: "img_reel_tech",
      caption: "Minimal desk setup vibes",
      hashtags: ["#tech", "#reels"],
      status: "PUBLISHED",
      simulated: true,
      instagramMediaId: "demo_ig_1001",
      scheduledAtEpochMs: Date.now() - 5000,
      executedAtEpochMs: Date.now() - 1000,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/publish_logs`).get());

  // Notification create & mark read
  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/notifications/notif_1`).set({
      userId: ALICE_UID,
      type: "PUBLISHED",
      title: "Demo Reel Published",
      message: "Desk Setup Cinematic B-Roll was published in Demo Mode.",
      read: false,
      simulated: true,
      relatedReelId: "reel_1",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/notifications/notif_1`).update({
      read: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  // Cannot mutate notification message/type on update
  await assertFails(
    alice.doc(`users/${ALICE_UID}/notifications/notif_1`).update({
      title: "Tampered",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});
