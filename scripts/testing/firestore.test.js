const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const path = require("node:path");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_safeher_01";
const BOB_UID = "bob_other_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastTime = (offsetMs = 5000) => new Date(Date.now() - offsetMs);
const futureTime = () => new Date(Date.now() + 120000);

before(async () => {
  const candidatePaths = [
    path.resolve(__dirname, "../../firestore.rules"),
    path.resolve(__dirname, "../../firebase/firestore/firestore.rules")
  ];
  const rulesPath = candidatePaths.find((p) => fs.existsSync(p)) || candidatePaths[0];
  const rules = fs.readFileSync(rulesPath, "utf8");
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

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("community_reports").where("visibility", "==", "COMMUNITY").get()
  );
  await assertFails(
    unauth.collection("volunteers").where("visibility", "==", "PUBLIC").get()
  );
});

test("UserProfile: owner create/update works; cross-user PII read & shadow fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Riya Sharma",
      email: "riya@example.com",
      phone: "+91 98765 43210",
      language: "en",
      twoFactorEnabled: false,
      volunteerMode: false,
      shakeSosEnabled: true,
      silentSosDefault: false,
      autoAudioRecord: true,
      trustedDevicesCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fullName: "Riya S.",
      twoFactorEnabled: true,
      updatedAt: pastTime(1000),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      fullName: "Hijacked",
      updatedAt: pastTime(500),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastTime(500),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastTime(100),
      updatedAt: pastTime(100),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fullName: "Future Time",
      updatedAt: futureTime(),
    })
  );
});

test("UserProfile: newly registered Email/Password user (email_verified: false) can create/read own profile; cross-user still denied", async () => {
  const newUid = "newly_registered_user_03";
  const newUserDb = testEnv
    .authenticatedContext(newUid, {
      email: "newuser@example.com",
      email_verified: false,
    })
    .firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(5000);

  await assertSucceeds(
    newUserDb.collection("users").doc(newUid).set({
      userId: newUid,
      fullName: "Ananya Desai",
      email: "newuser@example.com",
      phone: "+919876543210",
      dob: "",
      address: "",
      bloodGroup: "",
      medicalNotes: "",
      photoUri: "",
      language: "en",
      twoFactorEnabled: false,
      volunteerMode: false,
      shakeSosEnabled: true,
      silentSosDefault: false,
      autoAudioRecord: true,
      trustedDevicesCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(newUserDb.collection("users").doc(newUid).get());
  await assertFails(bobDb.collection("users").doc(newUid).get());
  await assertFails(newUserDb.collection("users").doc(ALICE_UID).get());
});

test("Guardians subcollection: owner CRUD succeeds; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("guardians")
      .doc("g_1")
      .set({
        name: "Meera Sharma",
        phone: "+91 98250 11223",
        relation: "Mother",
        priority: 1,
        verified: false,
        liveShareEnabled: true,
        inviteStatus: "INVITED",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("guardians").get()
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("guardians")
      .doc("g_1")
      .update({
        verified: true,
        inviteStatus: "VERIFIED",
        updatedAt: pastTime(1000),
      })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("guardians").get()
  );
});

test("SOS Incidents: terminal state locking prevents modifying RESOLVED incidents", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastTime(8000);
  const incRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("incidents")
    .doc("inc_1");

  await assertSucceeds(
    incRef.set({
      triggerType: "BUTTON",
      status: "ACTIVE",
      silentMode: false,
      latitude: 23.2156,
      longitude: 72.6369,
      locationLabel: "Sector 7, Gandhinagar",
      deliveryStatus: "RELAYED_MESH",
      meshHops: 2,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    incRef.update({
      deliveryStatus: "SYNCED_CLOUD",
      meshHops: 3,
      aiSummary: "User triggered SOS near Sector 7. Mesh relayed via 3 peers.",
      updatedAt: pastTime(2000),
    })
  );

  await assertSucceeds(
    incRef.update({
      status: "RESOLVED",
      deliveryStatus: "DELIVERED",
      updatedAt: pastTime(1000),
    })
  );

  await assertFails(
    incRef.update({
      status: "ACTIVE",
      updatedAt: pastTime(500),
    })
  );
});

test("Safe Journeys & Evidence Vault: owner-only and schema-validated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(6000);

  const journeyRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("journeys")
    .doc("j_1");

  await assertSucceeds(
    journeyRef.set({
      originLabel: "Sector 7",
      destinationLabel: "Infocity Metro",
      routeType: "SAFEST_LIT",
      etaMinutes: 18,
      checkInMinutes: 5,
      status: "ACTIVE",
      sharedWithGuardians: true,
      autoSosEnabled: true,
      missedCheckIns: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    journeyRef.update({
      status: "COMPLETED",
      updatedAt: pastTime(1000),
    })
  );

  await assertFails(
    journeyRef.update({
      status: "ACTIVE",
      updatedAt: pastTime(500),
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("evidence")
      .doc("ev_1")
      .set({
        mediaType: "AUDIO",
        title: "SOS Audio Capture",
        encrypted: true,
        checksum: "a1b2c3d4",
        latitude: 23.2156,
        longitude: 72.6369,
        locationLabel: "Sector 7",
        localFileName: "sos_01.enc",
        durationSec: 32,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("evidence").doc("ev_1").get()
  );

  // Encrypted emergency location history trail evidence succeeds for owner
  const locEvRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("evidence")
    .doc("ev_loc_1");

  await assertSucceeds(
    locEvRef.set({
      mediaType: "LOCATION_HISTORY",
      title: "Emergency Location Trail (12 pts)",
      encrypted: true,
      checksum: "deadbeef12345678",
      latitude: 23.2156,
      longitude: 72.6369,
      locationLabel: "Sector 7, Gandhinagar",
      localFileName: "vault_location_trail_01.enc",
      fileSizeBytes: 2048,
      encryptionMode: "PASSPHRASE_AES256_GCM",
      pointCount: 12,
      incidentId: "INC-1001",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner may attach encrypted Storage backup URL without altering immutable checksum
  await assertSucceeds(
    locEvRef.update({
      storageUrl: "https://firebasestorage.googleapis.com/v0/b/safeher/o/evidence_vault%2Falice%2Fev_loc_1%2Ftrail.enc",
      updatedAt: pastTime(500),
    })
  );

  // Tampering with checksum or submitting unencrypted evidence is rejected
  await assertFails(
    locEvRef.update({
      checksum: "tampered_hash",
      updatedAt: pastTime(200),
    })
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("evidence")
      .doc("ev_plain_bad")
      .set({
        mediaType: "PHOTO",
        title: "Unencrypted Photo",
        encrypted: false,
        checksum: "a1b2c3d4",
        latitude: 23.2156,
        longitude: 72.6369,
        locationLabel: "Sector 7",
        localFileName: "raw.jpg",
        createdAt: ts,
        updatedAt: ts,
      })
  );
});

test("Community Reports & Volunteers: filtered queries succeed, unfiltered fail, privilege escalation denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(6000);

  await assertSucceeds(
    aliceDb.collection("community_reports").doc("rep_1").set({
      authorUid: ALICE_UID,
      visibility: "COMMUNITY",
      anonymous: true,
      reporterLabel: "Anonymous Member",
      category: "POOR_LIGHTING",
      severity: "HIGH",
      locationLabel: "Underpass near GH-4",
      mapX: 0.55,
      mapY: 0.62,
      description: "Streetlights are completely off after 8 PM.",
      hasEvidencePhoto: false,
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    bobDb.collection("community_reports").where("visibility", "==", "COMMUNITY").get()
  );

  await assertFails(bobDb.collection("community_reports").get());

  await assertFails(
    bobDb.collection("community_reports").doc("rep_1").update({
      status: "RESOLVED",
      updatedAt: pastTime(1000),
    })
  );

  await assertFails(
    aliceDb.collection("volunteers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      visibility: "PUBLIC",
      displayName: "Riya",
      areaLabel: "Sector 7",
      available: true,
      radiusKm: 5,
      skills: "First Aid",
      verificationStatus: "COMMUNITY_VERIFIED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("volunteers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      visibility: "PUBLIC",
      displayName: "Riya",
      areaLabel: "Sector 7",
      available: true,
      radiusKm: 5,
      skills: "First Aid",
      verificationStatus: "SELF_REGISTERED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    bobDb.collection("volunteers").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(bobDb.collection("volunteers").get());
});

test("Emergency Events (Normal & Duress SOS): owner-private, schema-validated, terminal-locked, never accepts PIN fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = pastTime(6000);
  const eventRef = aliceDb.collection("emergency_events").doc("DUR-1001");

  await assertFails(unauthDb.collection("emergency_events").doc("DUR-1001").get());

  await assertSucceeds(
    eventRef.set({
      incidentId: "DUR-1001",
      userId: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
      emergencyType: "DURESS",
      status: "ACTIVE",
      location: {
        latitude: 23.2156,
        longitude: 72.6369,
        label: "Sector 7, Gandhinagar",
        available: true,
      },
      locationAccuracy: 12.5,
      relayStatus: "ADVERTISING_BLE",
    })
  );

  await assertFails(bobDb.collection("emergency_events").doc("DUR-1001").get());
  await assertFails(
    bobDb.collection("emergency_events").doc("DUR-1001").update({
      status: "CANCELLED",
      updatedAt: pastTime(1000),
    })
  );

  await assertFails(
    aliceDb.collection("emergency_events").doc("DUR-1002").set({
      incidentId: "DUR-1002",
      userId: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
      emergencyType: "DURESS",
      status: "ACTIVE",
      duressPin: "9876",
      location: { latitude: 23.2, longitude: 72.6, label: "Area", available: true },
      locationAccuracy: 15.0,
      relayStatus: "SYNCED",
    })
  );

  await assertSucceeds(
    eventRef.update({
      status: "RESOLVED",
      relayStatus: "SYNCED",
      updatedAt: pastTime(1000),
    })
  );

  await assertFails(
    eventRef.update({
      status: "ACTIVE",
      updatedAt: pastTime(500),
    })
  );
});

test("Emergency Relay Logs: authenticated relay audit succeeds; cross-user spoof denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(5000);
  const relayRef = bobDb.collection("emergency_relay_logs").doc("TOK123_bob");

  await assertSucceeds(
    relayRef.set({
      incidentId: "TOK123",
      relayUserId: BOB_UID,
      relayDeviceReference: "BLE-A1B2C3D4",
      receivedAt: ts,
      forwardedAt: pastTime(3000),
      relayStatus: "FORWARDED",
      hopCount: 2,
    })
  );

  await assertSucceeds(
    relayRef.update({
      relayStatus: "SYNCED_CLOUD",
      hopCount: 2,
    })
  );

  await assertFails(aliceDb.collection("emergency_relay_logs").doc("TOK123_bob").get());
  await assertFails(
    aliceDb.collection("emergency_relay_logs").doc("SPOOF_1").set({
      incidentId: "TOK123",
      relayUserId: BOB_UID,
      relayDeviceReference: "BLE-SPOOF",
      receivedAt: ts,
      relayStatus: "DETECTED",
      hopCount: 1,
    })
  );
});

test("Idempotent Offline Sync: deterministic reportId & packetId existence checks succeed without duplicates; cross-user still denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(5000);

  // 1. Offline community report deterministic ID check before create (resource == null)
  const reportRef = aliceDb.collection("community_reports").doc("OFFREP-ABC12345");
  const beforeSnap = await assertSucceeds(reportRef.get());
  if (beforeSnap.exists) {
    throw new Error("Expected deterministic offline report doc not to exist yet");
  }
  await assertSucceeds(
    reportRef.set({
      authorUid: ALICE_UID,
      visibility: "COMMUNITY",
      anonymous: false,
      reporterLabel: "Riya",
      category: "POOR_LIGHTING",
      severity: "MEDIUM",
      locationLabel: "Sector 11 Bus Stop",
      mapX: 0.42,
      mapY: 0.61,
      description: "Streetlights offline near Sector 11 exit.",
      hasEvidencePhoto: false,
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  const afterSnap = await assertSucceeds(reportRef.get());
  if (!afterSnap.exists) {
    throw new Error("Expected deterministic offline report doc to exist after first sync");
  }

  // 2. Offline SOS incident deterministic packetId check + cross-user denial
  const incidentRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("incidents")
    .doc("PKT-99887766");
  const incBefore = await assertSucceeds(incidentRef.get());
  if (incBefore.exists) {
    throw new Error("Expected deterministic SOS packet doc not to exist yet");
  }
  await assertSucceeds(
    incidentRef.set({
      triggerType: "BUTTON",
      status: "ACTIVE",
      silentMode: false,
      latitude: 23.2156,
      longitude: 72.6369,
      locationLabel: "Sector 7",
      deliveryStatus: "SYNCED_CLOUD",
      meshHops: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("incidents")
      .doc("PKT-99887766")
      .get()
  );
});

test("Account Deletion: owner can delete own emergency_events, relay_logs, and community_reports; cross-user delete denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(5000);

  const eventRef = aliceDb.collection("emergency_events").doc("INC-DEL-01");
  await assertSucceeds(
    eventRef.set({
      incidentId: "INC-DEL-01",
      userId: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
      emergencyType: "NORMAL",
      status: "ACTIVE",
      location: {
        latitude: 23.2156,
        longitude: 72.6369,
        label: "Main Avenue",
        available: true,
      },
      locationAccuracy: 12,
      relayStatus: "SYNCED",
    })
  );

  const relayRef = aliceDb.collection("emergency_relay_logs").doc("RLY-DEL-01");
  await assertSucceeds(
    relayRef.set({
      incidentId: "TOK999",
      relayUserId: ALICE_UID,
      relayDeviceReference: "BLE-1122",
      receivedAt: ts,
      relayStatus: "SYNCED_CLOUD",
      hopCount: 1,
    })
  );

  const reportRef = aliceDb.collection("community_reports").doc("REP-DEL-01");
  await assertSucceeds(
    reportRef.set({
      authorUid: ALICE_UID,
      visibility: "COMMUNITY",
      anonymous: true,
      reporterLabel: "Anonymous",
      category: "POOR_LIGHTING",
      severity: "LOW",
      locationLabel: "Station Gate",
      mapX: 0.5,
      mapY: 0.5,
      description: "Dim streetlight near north exit.",
      hasEvidencePhoto: false,
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user deletion must be denied
  await assertFails(bobDb.collection("emergency_events").doc("INC-DEL-01").delete());
  await assertFails(bobDb.collection("emergency_relay_logs").doc("RLY-DEL-01").delete());
  await assertFails(bobDb.collection("community_reports").doc("REP-DEL-01").delete());

  // Owner queries & deletions must succeed
  await assertSucceeds(aliceDb.collection("emergency_events").where("userId", "==", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("emergency_relay_logs").where("relayUserId", "==", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("community_reports").where("authorUid", "==", ALICE_UID).get());
  await assertSucceeds(eventRef.delete());
  await assertSucceeds(relayRef.delete());
  await assertSucceeds(reportRef.delete());
});

test("Geo-Tagged Community Reports & Opt-In Volunteer Coordinates: valid real lat/lng succeeds, out-of-range fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastTime(4000);

  await assertSucceeds(
    aliceDb.collection("community_reports").doc("geo_rep_1").set({
      authorUid: ALICE_UID,
      visibility: "COMMUNITY",
      anonymous: true,
      reporterLabel: "Anonymous",
      category: "HARASSMENT",
      severity: "HIGH",
      locationLabel: "Andheri West Metro Gate",
      mapX: 0.5,
      mapY: 0.5,
      latitude: 19.1197,
      longitude: 72.8464,
      hasRealCoordinates: true,
      description: "Verbal harassment reported near east footbridge.",
      hasEvidencePhoto: false,
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    aliceDb.collection("community_reports").doc("geo_rep_bad").set({
      authorUid: ALICE_UID,
      visibility: "COMMUNITY",
      anonymous: true,
      reporterLabel: "Anonymous",
      category: "HARASSMENT",
      severity: "HIGH",
      locationLabel: "Invalid Coords",
      mapX: 0.5,
      mapY: 0.5,
      latitude: 120.0,
      longitude: 72.8464,
      hasRealCoordinates: true,
      description: "Invalid latitude should be rejected.",
      hasEvidencePhoto: false,
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("volunteers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      visibility: "PUBLIC",
      displayName: "Riya",
      areaLabel: "Andheri West",
      available: true,
      radiusKm: 4,
      skills: "Safe Escort",
      verificationStatus: "SELF_REGISTERED",
      latitude: 19.1197,
      longitude: 72.8464,
      locationSharingEnabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Live Location Shares: owner CRUD + authorized verified email & UID recipient read succeed; unverified, expired, and unauthorized users denied", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const guardianDb = testEnv
    .authenticatedContext(BOB_UID, { email: "guardian@example.com", email_verified: true })
    .firestore();
  const unverifiedEmailDb = testEnv
    .authenticatedContext("unverified_user", { email: "guardian@example.com", email_verified: false })
    .firestore();
  const uidRecipientDb = testEnv
    .authenticatedContext("linked_uid_42", { email: "other@example.com", email_verified: false })
    .firestore();
  const strangerDb = testEnv
    .authenticatedContext("stranger_99", { email: "stranger@example.com", email_verified: true })
    .firestore();
  const ts = pastTime(3000);

  const shareRef = aliceDb.collection("location_shares").doc(ALICE_UID);
  await assertSucceeds(
    shareRef.set({
      ownerUid: ALICE_UID,
      ownerName: "Alice",
      active: true,
      latitude: 19.1136,
      longitude: 72.8697,
      accuracyMeters: 8.5,
      locationLabel: "Andheri East, Mumbai",
      sharedWithEmails: ["guardian@example.com"],
      sharedWithUids: ["linked_uid_42"],
      expiresAtMs: Date.now() + 3600000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Authorized verified-email recipient can read active unexpired share
  await assertSucceeds(guardianDb.collection("location_shares").doc(ALICE_UID).get());
  await assertSucceeds(
    guardianDb
      .collection("location_shares")
      .where("active", "==", true)
      .where("sharedWithEmails", "array-contains", "guardian@example.com")
      .where("expiresAtMs", ">", Date.now() - 1000)
      .get()
  );

  // Authorized UID recipient can read active unexpired share even without matching email
  await assertSucceeds(uidRecipientDb.collection("location_shares").doc(ALICE_UID).get());

  // Unverified email claim must be denied even if email matches sharedWithEmails
  await assertFails(unverifiedEmailDb.collection("location_shares").doc(ALICE_UID).get());

  // Recipient cannot mutate or delete owner's share
  await assertFails(
    guardianDb.collection("location_shares").doc(ALICE_UID).update({ active: false, updatedAt: pastTime(1000) })
  );
  await assertFails(guardianDb.collection("location_shares").doc(ALICE_UID).delete());

  // Stranger cannot read share
  await assertFails(strangerDb.collection("location_shares").doc(ALICE_UID).get());

  // Expired share must be denied to recipients even while active == true
  await assertSucceeds(
    shareRef.update({
      expiresAtMs: Date.now() - 60000,
      updatedAt: pastTime(500),
    })
  );
  await assertFails(guardianDb.collection("location_shares").doc(ALICE_UID).get());
  await assertFails(uidRecipientDb.collection("location_shares").doc(ALICE_UID).get());

  // Owner can still read and stop/delete expired share
  await assertSucceeds(shareRef.get());
  await assertSucceeds(shareRef.delete());
});

test("Assistance Requests & User Notifications: participant workflow enforced; client cannot forge provider delivery status", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const strangerDb = testEnv.authenticatedContext("stranger_77").firestore();
  const ts = pastTime(3000);

  // Self-request must fail
  await assertFails(
    aliceDb.collection("assistance_requests").doc("req_self").set({
      requesterUid: ALICE_UID,
      requesterName: "Alice",
      volunteerUid: ALICE_UID,
      volunteerName: "Alice",
      message: "Self request should fail",
      locationLabel: "Station",
      latitude: 19.11,
      longitude: 72.86,
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid requester -> volunteer request succeeds
  const reqRef = aliceDb.collection("assistance_requests").doc("req_1");
  await assertSucceeds(
    reqRef.set({
      requesterUid: ALICE_UID,
      requesterName: "Alice",
      volunteerUid: BOB_UID,
      volunteerName: "Bob Helper",
      message: "Please escort me from metro exit gate 2.",
      locationLabel: "Metro Exit 2",
      latitude: 19.1136,
      longitude: 72.8697,
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Volunteer can read & accept; stranger is denied
  await assertSucceeds(bobDb.collection("assistance_requests").doc("req_1").get());
  await assertFails(strangerDb.collection("assistance_requests").doc("req_1").get());
  await assertSucceeds(
    bobDb.collection("assistance_requests").doc("req_1").update({
      status: "ACCEPTED",
      updatedAt: pastTime(1000),
    })
  );
  await assertFails(
    strangerDb.collection("assistance_requests").doc("req_1").update({
      status: "RESOLVED",
      updatedAt: pastTime(500),
    })
  );

  // Owner-only notifications subcollection: CREATED succeeds, forged SENT_TO_PROVIDER fails
  const notifRef = aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1");
  await assertSucceeds(
    notifRef.set({
      title: "Live Share Started",
      body: "Sharing live location for 60 minutes.",
      category: "LOCATION_SHARE",
      status: "CREATED",
      read: false,
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_forged").set({
      title: "Fake Delivered",
      body: "Client trying to forge provider status.",
      category: "SOS",
      status: "SENT_TO_PROVIDER",
      read: false,
      createdAt: ts,
    })
  );

  // Owner cannot forge DELIVERED on update, but CAN acknowledge
  await assertFails(
    notifRef.update({
      read: true,
      status: "DELIVERED",
    })
  );
  await assertSucceeds(
    notifRef.update({
      read: true,
      status: "ACKNOWLEDGED",
      acknowledgedAt: pastTime(500),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").get()
  );
});

test("FCM Device Tokens: owner-only CRUD with strict platform & token length validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(2000);

  const tokenRef = aliceDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").doc("pixel_9_device");
  await assertSucceeds(
    tokenRef.set({
      token: "fcm_real_token_example_1234567890abcdef",
      platform: "ANDROID",
      deviceId: "pixel_9_device",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invalid platform or mismatched deviceId denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").doc("bad_plat").set({
      token: "fcm_real_token_example_1234567890abcdef",
      platform: "WINDOWS",
      deviceId: "bad_plat",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user read/write denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").doc("pixel_9_device").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").doc("pixel_9_device").delete()
  );

  // Owner update & sign-out delete succeed
  await assertSucceeds(
    tokenRef.update({
      token: "fcm_refreshed_token_9876543210fedcba",
      platform: "ANDROID",
      updatedAt: pastTime(500),
    })
  );
  await assertSucceeds(tokenRef.delete());
});

test("Community Report Confirmations, Guardian Email & Cancelled Journey Terminal Lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(3000);

  // 1. Report confirmations: one per user, non-spoofable UID
  const bobConfirmRef = bobDb
    .collection("community_reports")
    .doc("rep_confirm_1")
    .collection("confirmations")
    .doc(BOB_UID);
  await assertSucceeds(
    bobConfirmRef.set({
      uid: BOB_UID,
      reportId: "rep_confirm_1",
      createdAt: ts,
    })
  );
  // Bob cannot spoof Alice's confirmation doc
  await assertFails(
    bobDb
      .collection("community_reports")
      .doc("rep_confirm_1")
      .collection("confirmations")
      .doc(ALICE_UID)
      .set({
        uid: ALICE_UID,
        reportId: "rep_confirm_1",
        createdAt: ts,
      })
  );
  // Alice cannot delete Bob's confirmation
  await assertFails(
    aliceDb
      .collection("community_reports")
      .doc("rep_confirm_1")
      .collection("confirmations")
      .doc(BOB_UID)
      .delete()
  );

  // 2. Guardian optional email & guardianUid
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("guardians").doc("g_email_1").set({
      name: "Meera",
      phone: "+919876543210",
      relation: "Sister",
      email: "meera@example.com",
      guardianUid: BOB_UID,
      priority: 1,
      verified: false,
      liveShareEnabled: true,
      inviteStatus: "INVITED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 3. Journey CANCELLED terminal state lock
  const journeyRef = aliceDb.collection("users").doc(ALICE_UID).collection("journeys").doc("j_cancel_1");
  await assertSucceeds(
    journeyRef.set({
      originLabel: "Office",
      destinationLabel: "Home",
      routeType: "SAFEST_LIT",
      etaMinutes: 25,
      checkInMinutes: 10,
      status: "ACTIVE",
      sharedWithGuardians: true,
      autoSosEnabled: true,
      missedCheckIns: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    journeyRef.update({
      status: "CANCELLED",
      updatedAt: pastTime(1000),
    })
  );
  // Once CANCELLED, further mutations must be rejected
  await assertFails(
    journeyRef.update({
      status: "ACTIVE",
      updatedAt: pastTime(500),
    })
  );
});

test("Phase 5 Emergency Acknowledgments: authorized guardian reads active incident & acknowledges; stranger and post-RESOLVED denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const guardianDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const strangerDb = testEnv.authenticatedContext("stranger_sos_99").firestore();
  const ts = pastTime(4000);

  const eventRef = aliceDb.collection("emergency_events").doc("SOS-ACK-1");
  await assertSucceeds(
    eventRef.set({
      incidentId: "SOS-ACK-1",
      userId: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
      emergencyType: "NORMAL",
      status: "ACTIVE",
      lifecycleStatus: "CREATED",
      authorizedRecipientUids: [BOB_UID],
      location: {
        latitude: 19.1136,
        longitude: 72.8697,
        label: "Andheri East",
        available: true,
      },
      locationAccuracy: 10.0,
      relayStatus: "SYNCED",
    })
  );

  // Authorized guardian can get, list active incidents, and write own acknowledgment
  await assertSucceeds(guardianDb.collection("emergency_events").doc("SOS-ACK-1").get());
  await assertSucceeds(
    guardianDb
      .collection("emergency_events")
      .where("status", "==", "ACTIVE")
      .where("authorizedRecipientUids", "array-contains", BOB_UID)
      .get()
  );
  await assertSucceeds(
    guardianDb
      .collection("emergency_events")
      .doc("SOS-ACK-1")
      .collection("acknowledgments")
      .doc(BOB_UID)
      .set({
        incidentId: "SOS-ACK-1",
        responderUid: BOB_UID,
        responderName: "Bob Guardian",
        responseStatus: "ACKNOWLEDGED",
        note: "Calling you now and heading over.",
        acknowledgedAt: pastTime(2000),
      })
  );

  // Owner can read guardian acknowledgments
  await assertSucceeds(eventRef.collection("acknowledgments").get());

  // Stranger cannot read active incident or write an acknowledgment
  await assertFails(strangerDb.collection("emergency_events").doc("SOS-ACK-1").get());
  await assertFails(
    strangerDb
      .collection("emergency_events")
      .doc("SOS-ACK-1")
      .collection("acknowledgments")
      .doc("stranger_sos_99")
      .set({
        incidentId: "SOS-ACK-1",
        responderUid: "stranger_sos_99",
        responderName: "Stranger",
        responseStatus: "ACKNOWLEDGED",
        acknowledgedAt: pastTime(1500),
      })
  );

  // Resolve emergency -> further acknowledgments & reopening must be denied
  await assertSucceeds(
    eventRef.update({
      status: "RESOLVED",
      lifecycleStatus: "RESOLVED",
      updatedAt: pastTime(1000),
    })
  );
  await assertFails(
    guardianDb
      .collection("emergency_events")
      .doc("SOS-ACK-1")
      .collection("acknowledgments")
      .doc(BOB_UID)
      .set({
        incidentId: "SOS-ACK-1",
        responderUid: BOB_UID,
        responderName: "Bob Guardian",
        responseStatus: "RESPONDING",
        acknowledgedAt: pastTime(500),
      })
  );
  await assertFails(
    eventRef.update({
      status: "ACTIVE",
      lifecycleStatus: "CREATED",
      updatedAt: pastTime(200),
    })
  );
});

test("Phase 6 Community Flags, Custom-Claim Moderator Review & Assistance Request Expiry", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const modDb = testEnv.authenticatedContext("mod_uid_1", { moderator: true }).firestore();
  const ts = pastTime(5000);

  const reportRef = aliceDb.collection("community_reports").doc("rep_mod_1");
  await assertSucceeds(
    reportRef.set({
      authorUid: ALICE_UID,
      visibility: "COMMUNITY",
      anonymous: true,
      reporterLabel: "Anonymous",
      category: "SUSPICIOUS_ACTIVITY",
      severity: "MEDIUM",
      locationLabel: "Bus Stand Gate 3",
      mapX: 0.5,
      mapY: 0.5,
      description: "Unattended vehicle blocking pedestrian path.",
      hasEvidencePhoto: false,
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Authenticated user can flag with valid reason; invalid reason or spoofed UID denied
  await assertSucceeds(
    bobDb
      .collection("community_reports")
      .doc("rep_mod_1")
      .collection("flags")
      .doc(BOB_UID)
      .set({
        flaggerUid: BOB_UID,
        reportId: "rep_mod_1",
        reason: "INACCURATE",
        details: "Area is clear now.",
        createdAt: pastTime(3000),
      })
  );
  await assertFails(
    bobDb
      .collection("community_reports")
      .doc("rep_mod_1")
      .collection("flags")
      .doc(BOB_UID)
      .set({
        flaggerUid: BOB_UID,
        reportId: "rep_mod_1",
        reason: "BOGUS_REASON",
        createdAt: pastTime(2500),
      })
  );
  await assertFails(
    bobDb
      .collection("community_reports")
      .doc("rep_mod_1")
      .collection("flags")
      .doc(ALICE_UID)
      .set({
        flaggerUid: ALICE_UID,
        reportId: "rep_mod_1",
        reason: "SPAM",
        createdAt: pastTime(2500),
      })
  );

  // Only moderators can list flags & update status on others' reports
  await assertFails(bobDb.collection("community_reports").doc("rep_mod_1").collection("flags").get());
  await assertSucceeds(modDb.collection("community_reports").doc("rep_mod_1").collection("flags").get());
  await assertFails(
    bobDb.collection("community_reports").doc("rep_mod_1").update({
      status: "REVIEWED",
      updatedAt: pastTime(2000),
    })
  );
  await assertSucceeds(
    modDb.collection("community_reports").doc("rep_mod_1").update({
      status: "REVIEWED",
      updatedAt: pastTime(2000),
    })
  );
  await assertSucceeds(
    modDb.collection("community_reports").doc("rep_mod_1").update({
      status: "RESOLVED",
      updatedAt: pastTime(1000),
    })
  );

  // Assistance request with valid expiresAtMs succeeds; negative expiresAtMs rejected
  await assertSucceeds(
    aliceDb.collection("assistance_requests").doc("req_exp_1").set({
      requesterUid: ALICE_UID,
      requesterName: "Alice",
      volunteerUid: BOB_UID,
      volunteerName: "Bob",
      message: "Need safe walk escort to taxi stand.",
      locationLabel: "North Exit",
      latitude: 19.1136,
      longitude: 72.8697,
      status: "PENDING",
      expiresAtMs: Date.now() + 7200000,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("assistance_requests").doc("req_exp_bad").set({
      requesterUid: ALICE_UID,
      requesterName: "Alice",
      volunteerUid: BOB_UID,
      volunteerName: "Bob",
      message: "Negative expiry should fail",
      locationLabel: "North Exit",
      latitude: 19.1136,
      longitude: 72.8697,
      status: "PENDING",
      expiresAtMs: -500,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Phase 10 Unified Auth Profile: Google & Apple private relay profiles succeed; forbidden credentials and invalid providers fail", async () => {
  const googleUid = "google_user_phase10";
  const appleUid = "apple_user_phase10";
  const googleDb = testEnv
    .authenticatedContext(googleUid, { email: "riya@gmail.com", email_verified: true })
    .firestore();
  const appleDb = testEnv
    .authenticatedContext(appleUid, { email: "kx92@privaterelay.appleid.com", email_verified: true })
    .firestore();
  const ts = pastTime(5000);

  // 1. Valid Google profile creation
  await assertSucceeds(
    googleDb.collection("users").doc(googleUid).set({
      userId: googleUid,
      fullName: "Riya Sharma",
      email: "riya@gmail.com",
      phone: "",
      photoUri: "https://lh3.googleusercontent.com/avatar.png",
      language: "en",
      twoFactorEnabled: false,
      volunteerMode: false,
      shakeSosEnabled: true,
      silentSosDefault: false,
      autoAudioRecord: false,
      trustedDevicesCount: 1,
      authProvider: "google.com",
      linkedProviders: ["google.com"],
      profileCompleted: true,
      accountStatus: "ACTIVE",
      isPrivateRelayEmail: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 2. Valid Apple private relay profile creation + returning update
  await assertSucceeds(
    appleDb.collection("users").doc(appleUid).set({
      userId: appleUid,
      fullName: "Priya Nair",
      email: "kx92@privaterelay.appleid.com",
      phone: "",
      photoUri: "",
      language: "en",
      twoFactorEnabled: false,
      volunteerMode: false,
      shakeSosEnabled: true,
      silentSosDefault: false,
      autoAudioRecord: false,
      trustedDevicesCount: 1,
      authProvider: "apple.com",
      linkedProviders: ["apple.com"],
      profileCompleted: true,
      accountStatus: "ACTIVE",
      isPrivateRelayEmail: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    appleDb.collection("users").doc(appleUid).update({
      authProvider: "multi",
      linkedProviders: ["apple.com", "password"],
      updatedAt: pastTime(1000),
    })
  );

  // 3. Reject invalid authProvider enum
  await assertFails(
    googleDb.collection("users").doc(googleUid).update({
      authProvider: "anonymous",
      updatedAt: pastTime(500),
    })
  );

  // 4. Reject sensitive credential fields (password, idToken, rawNonce)
  await assertFails(
    googleDb.collection("users").doc(googleUid).update({
      idToken: "eyJhbGciOiJSUzI1NiJ9.secret",
      updatedAt: pastTime(400),
    })
  );
  await assertFails(
    appleDb.collection("users").doc(appleUid).update({
      rawNonce: "secret-nonce-value",
      updatedAt: pastTime(400),
    })
  );
});

test("Phase 13 User Feedback: owner create/read/delete succeeds; updates, cross-user access, HTML injection, and invalid category fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(4000);
  const fbRef = aliceDb.collection("users").doc(ALICE_UID).collection("feedback").doc("fb_phase13_1");

  // 1. Valid owner feedback submission succeeds
  await assertSucceeds(
    fbRef.set({
      userId: ALICE_UID,
      type: "BUG_REPORT",
      category: "SOS",
      rating: 5,
      message: "SOS countdown worked cleanly offline and synced upon reconnect.",
      platform: "ANDROID",
      appVersion: "1.0.0",
      createdAt: ts,
    })
  );

  // 2. Owner can read; cross-user read denied
  await assertSucceeds(fbRef.get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("feedback").doc("fb_phase13_1").get());

  // 3. Feedback entries are immutable (update denied)
  await assertFails(fbRef.update({ message: "Tampered feedback message" }));

  // 4. Reject invalid category and HTML injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("feedback").doc("fb_bad_cat").set({
      userId: ALICE_UID,
      type: "FEEDBACK",
      category: "UNKNOWN_CATEGORY",
      rating: 4,
      message: "This category is not in the Phase 13 allow-list.",
      platform: "IOS",
      appVersion: "1.0.0",
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("feedback").doc("fb_xss").set({
      userId: ALICE_UID,
      type: "BUG_REPORT",
      category: "UI_UX",
      rating: 3,
      message: "<script>alert(1)</script> injection attempt",
      platform: "ANDROID",
      appVersion: "1.0.0",
      createdAt: ts,
    })
  );

  // 5. Cross-user delete denied; owner delete (for account deletion) succeeds
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("feedback").doc("fb_phase13_1").delete());
  await assertSucceeds(fbRef.delete());
});

test("Safe Route Safety Areas & Verified Safe Places: signed-in read allowed for published/verified; unauthenticated & non-moderator writes denied", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const modDb = testEnv.authenticatedContext("mod_user", { moderator: true }).firestore();
  const ts = pastTime(5000);

  // Seed verified safety_area and verified_safe_place via rules-disabled admin context
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("safety_areas").doc("area_sector_1").set({
      areaId: "area_sector_1",
      visibility: "COMMUNITY",
      name: "Sector 1 Civic Center",
      centerLat: 28.6139,
      centerLng: 77.2090,
      radiusMeters: 500,
      verified: true,
      dataSampleCount: 12,
      verifiedSafePlacesCount: 3,
      emergencyServicesCount: 2,
      recentReportsCount: 0,
      highSeverityReportsCount: 0,
      confidenceLevel: "HIGH",
      baselineScore: 84,
      source: "FIRESTORE_AGGREGATE",
      updatedAt: ts,
    });
    await adminDb.collection("verified_safe_places").doc("vsp_1").set({
      placeId: "vsp_1",
      visibility: "PUBLIC",
      verified: true,
      name: "Central Women Help Desk",
      category: "EMERGENCY_ASSISTANCE",
      latitude: 28.6140,
      longitude: 77.2092,
      address: "Main Square",
      phone: "181",
      open24x7: true,
      updatedAt: ts,
    });
    await adminDb.collection("verified_safe_places").doc("vsp_unverified").set({
      placeId: "vsp_unverified",
      visibility: "PUBLIC",
      verified: false,
      name: "Unverified Place",
      category: "VERIFIED_SAFE_PLACE",
      latitude: 28.6145,
      longitude: 77.2095,
      address: "Side Street",
      phone: "",
      open24x7: false,
      updatedAt: ts,
    });
  });

  // 1. Unauthenticated reads denied
  await assertFails(unauthDb.collection("safety_areas").doc("area_sector_1").get());
  await assertFails(unauthDb.collection("verified_safe_places").doc("vsp_1").get());

  // 2. Signed-in users can read COMMUNITY safety areas & PUBLIC verified safe places, but NOT unverified places
  await assertSucceeds(aliceDb.collection("safety_areas").where("visibility", "==", "COMMUNITY").get());
  await assertSucceeds(
    aliceDb.collection("verified_safe_places")
      .where("visibility", "==", "PUBLIC")
      .where("verified", "==", true)
      .get()
  );
  await assertFails(aliceDb.collection("verified_safe_places").doc("vsp_unverified").get());

  // 3. Regular users cannot fabricate safety areas or verified safe places
  await assertFails(
    aliceDb.collection("safety_areas").doc("fake_area").set({
      areaId: "fake_area",
      visibility: "COMMUNITY",
      name: "Fake Safe Area",
      centerLat: 28.6139,
      centerLng: 77.2090,
      radiusMeters: 500,
      verified: true,
      dataSampleCount: 10,
      verifiedSafePlacesCount: 2,
      emergencyServicesCount: 2,
      recentReportsCount: 0,
      highSeverityReportsCount: 0,
      confidenceLevel: "HIGH",
      baselineScore: 95,
      source: "CLIENT",
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("verified_safe_places").doc("fake_vsp").set({
      placeId: "fake_vsp",
      visibility: "PUBLIC",
      verified: true,
      name: "Fake Safe Place",
      category: "VERIFIED_SAFE_PLACE",
      latitude: 28.6139,
      longitude: 77.2090,
      address: "Fake Rd",
      phone: "",
      open24x7: true,
      updatedAt: ts,
    })
  );

  // 4. Moderator can write valid safety_areas and verified_safe_places
  await assertSucceeds(
    modDb.collection("verified_safe_places").doc("vsp_mod_2").set({
      placeId: "vsp_mod_2",
      visibility: "PUBLIC",
      verified: true,
      name: "City Fire & Rescue HQ",
      category: "FIRE_STATION",
      latitude: 28.6150,
      longitude: 77.2100,
      address: "Civic Road",
      phone: "101",
      open24x7: true,
      updatedAt: ts,
    })
  );
});

test("Home launch & offline sync regression: owner can get nonexistent location_shares/volunteers/emergency_events without PERMISSION_DENIED; cross-user still denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  // Owner listening/reading own doc before creation succeeds cleanly (returns exists=false, not PERMISSION_DENIED)
  const ownShare = await assertSucceeds(aliceDb.collection("location_shares").doc(ALICE_UID).get());
  if (ownShare.exists) {
    throw new Error("Expected nonexistent owner location_shares doc");
  }
  const ownVolunteer = await assertSucceeds(aliceDb.collection("volunteers").doc(ALICE_UID).get());
  if (ownVolunteer.exists) {
    throw new Error("Expected nonexistent owner volunteers doc");
  }
  const missingEvent = await assertSucceeds(aliceDb.collection("emergency_events").doc("PKT-NEW-100").get());
  if (missingEvent.exists) {
    throw new Error("Expected nonexistent deterministic emergency_events doc");
  }
  const missingRelay = await assertSucceeds(aliceDb.collection("emergency_relay_logs").doc("RLY-NEW-100").get());
  if (missingRelay.exists) {
    throw new Error("Expected nonexistent deterministic emergency_relay_logs doc");
  }

  // Cross-user get on another user's nonexistent location_shares or volunteers doc is still DENIED
  await assertFails(bobDb.collection("location_shares").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("volunteers").doc(ALICE_UID).get());

  // Unauthenticated get is DENIED across all of them
  await assertFails(unauthDb.collection("location_shares").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("volunteers").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("emergency_events").doc("PKT-NEW-100").get());
});

