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

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function futureDate(offsetMs = 60000) {
  return new Date(Date.now() + offsetMs);
}

function validProfile(uid, overrides = {}) {
  const ts = pastDate(10000);
  return {
    userId: uid,
    displayName: "Yagna",
    email: "yagna@example.com",
    shieldActive: true,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validGuardian(uid, overrides = {}) {
  const ts = pastDate(10000);
  return {
    userId: uid,
    enabled: true,
    userName: "Amma",
    phoneDigits10: "9876543210",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validThreat(uid, overrides = {}) {
  const ts = pastDate(10000);
  return {
    userId: uid,
    source: "SMS",
    sender: "VM-SCAM",
    messageText: "Mee account block avutundi, KYC update cheyandi",
    riskScore: 92,
    verdict: "High Risk Scam",
    scamCategory: "UPI / Bank KYC",
    flaggedPhrases: ["account block", "KYC update"],
    explanationTelugu: "ఇది నకిలీ సందేశం. ఎటువంటి లింక్‌లను క్లిక్ చేయకండి.",
    explanationEnglish: "This is a fake KYC alert. Do not click any link.",
    dismissed: false,
    occurredAt: Date.now() - 10000,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

test("Unauthenticated user cannot read or write any Trinetra collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("settings").doc("guardian").get()
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("threats").get());
});

test("User profile: owner create, partial update, delete succeed; cross-user and shadow fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfile(ALICE_UID)));
  await assertSucceeds(profileRef.get());
  await assertSucceeds(
    profileRef.update({
      shieldActive: false,
      welcomeEmailSent: true,
      updatedAt: pastDate(1000),
    })
  );

  // Reject non-boolean welcomeEmailSent
  await assertFails(
    profileRef.update({
      welcomeEmailSent: "yes",
      updatedAt: pastDate(900),
    })
  );

  // Reject cross-user read and write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ shieldActive: true, updatedAt: pastDate(500) }));

  // Reject future timestamp
  await assertFails(
    profileRef.update({
      shieldActive: true,
      updatedAt: futureDate(),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    profileRef.update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject shadow/ghost field on create
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(validProfile(BOB_UID, { isAdmin: true }))
  );

  await assertSucceeds(profileRef.delete());
});

test("Family Guardian settings: valid owner CRUD succeeds; bad phone/path/cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const guardianRef = aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("guardian");

  await assertSucceeds(guardianRef.set(validGuardian(ALICE_UID)));
  await assertSucceeds(guardianRef.get());
  await assertSucceeds(
    guardianRef.update({
      enabled: false,
      userName: "Dad",
      phoneDigits10: "9123456789",
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("settings").doc("guardian").get()
  );

  // Invalid phone digits rejected
  await assertFails(
    guardianRef.update({
      phoneDigits10: "12345",
      updatedAt: pastDate(500),
    })
  );

  // Arbitrary settings doc ID rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("other").set(validGuardian(ALICE_UID))
  );

  // Empty phone allowed when user clears contact
  await assertSucceeds(
    guardianRef.update({
      phoneDigits10: "",
      enabled: false,
      updatedAt: pastDate(200),
    })
  );
});

test("Threats subcollection: owner create/list/dismiss/delete succeed; @DocumentId field, bad enum, cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const threatsCol = aliceDb.collection("users").doc(ALICE_UID).collection("threats");

  // Empty collection list succeeds for owner (does not inspect resource.data)
  await assertSucceeds(threatsCol.get());

  // Valid create
  await assertSucceeds(threatsCol.doc("t_abc123").set(validThreat(ALICE_UID)));

  // Partial dismiss update succeeds
  await assertSucceeds(
    threatsCol.doc("t_abc123").update({
      dismissed: true,
      updatedAt: pastDate(1000),
    })
  );

  // Attempting to tamper with riskScore or messageText on update fails
  await assertFails(
    threatsCol.doc("t_abc123").update({
      riskScore: 0,
      updatedAt: pastDate(500),
    })
  );

  // Attempting to write @DocumentId `id` field fails
  await assertFails(
    threatsCol.doc("t_with_id").set(validThreat(ALICE_UID, { id: "t_with_id" }))
  );

  // Invalid verdict enum fails
  await assertFails(
    threatsCol.doc("t_bad_verdict").set(validThreat(ALICE_UID, { verdict: "Critical" }))
  );

  // Out-of-bounds riskScore fails
  await assertFails(
    threatsCol.doc("t_bad_score").set(validThreat(ALICE_UID, { riskScore: 150 }))
  );

  // Cross-user list/read/delete denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("threats").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("threats").doc("t_abc123").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("threats").doc("t_abc123").delete());

  // Owner delete succeeds
  await assertSucceeds(threatsCol.doc("t_abc123").delete());
});
