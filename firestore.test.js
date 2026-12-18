const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_santosh_1";
const BOB_UID = "bob_santosh_2";
const CHARLIE_UID = "charlie_santosh_3";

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

function pastTime(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("sessions").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Ghost",
      avatarColor: "#F5A623",
      cash: 1000,
      stuntScore: 0,
      preferredVehicle: "BANSHEE",
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
});

test("UserProfile: owner create/update succeeds; cross-user and ghost-field writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTime(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Franklin_LS",
      avatarColor: "#F5A623",
      cash: 25000,
      stuntScore: 420,
      preferredVehicle: "BANSHEE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserving createdAt succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      cash: 26500,
      stuntScore: 700,
      updatedAt: pastTime(1000),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastTime(500),
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      cash: 99999,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user read & write fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      cash: 0,
      updatedAt: pastTime(500),
    })
  );
});

test("Sessions: public listing, self-join, crew isolation, and player/voice/chat subcollections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = pastTime(10000);

  // Alice creates a PUBLIC Los Santosh session
  await assertSucceeds(
    aliceDb.collection("sessions").doc("los_santosh_main").set({
      ownerId: ALICE_UID,
      name: "Los Santosh Free Roam",
      visibility: "PUBLIC",
      timeOfDay: "GOLDEN_HOUR",
      districtFocus: "Downtown Maze",
      memberUids: [ALICE_UID],
      maxPlayers: 16,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Alice creates a CREW session
  await assertSucceeds(
    aliceDb.collection("sessions").doc("crew_grove_99").set({
      ownerId: ALICE_UID,
      name: "Grove Street Crew",
      visibility: "CREW",
      timeOfDay: "NEON_NIGHT",
      districtFocus: "Grove Street",
      memberUids: [ALICE_UID],
      maxPlayers: 8,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Unfiltered sessions list fails (Query Trust test)
  await assertFails(bobDb.collection("sessions").get());

  // Filtered PUBLIC sessions query succeeds
  await assertSucceeds(
    bobDb.collection("sessions").where("visibility", "==", "PUBLIC").get()
  );

  // Bob joins public session (adding only himself to memberUids)
  await assertSucceeds(
    bobDb.collection("sessions").doc("los_santosh_main").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastTime(1000),
    })
  );

  // Charlie cannot access Alice's CREW session
  await assertFails(charlieDb.collection("sessions").doc("crew_grove_99").get());

  // Bob cannot hijack session timeOfDay if not owner
  await assertFails(
    bobDb.collection("sessions").doc("los_santosh_main").update({
      timeOfDay: "NEON_NIGHT",
      updatedAt: pastTime(500),
    })
  );

  // Bob writes his own PlayerState in los_santosh_main
  await assertSucceeds(
    bobDb
      .collection("sessions")
      .doc("los_santosh_main")
      .collection("players")
      .doc(BOB_UID)
      .set({
        userId: BOB_UID,
        sessionId: "los_santosh_main",
        sessionVisibility: "PUBLIC",
        memberUids: [ALICE_UID, BOB_UID],
        displayName: "Trevor_LS",
        avatarColor: "#FF4E50",
        x: 120.5,
        y: 0.5,
        z: -85.0,
        heading: 45.0,
        speed: 32.5,
        vx: 22.9,
        vz: 22.9,
        vehicleType: "INFERNUS",
        talking: true,
        wantedStars: 2,
        cash: 12000,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Bob updates his own PlayerState position
  await assertSucceeds(
    bobDb
      .collection("sessions")
      .doc("los_santosh_main")
      .collection("players")
      .doc(BOB_UID)
      .update({
        x: 145.2,
        z: -60.1,
        speed: 44.0,
        updatedAt: pastTime(500),
      })
  );

  // Alice can query PUBLIC players in the session (aligned with Kotlin query)
  await assertSucceeds(
    aliceDb
      .collection("sessions")
      .doc("los_santosh_main")
      .collection("players")
      .where("sessionVisibility", "==", "PUBLIC")
      .get()
  );

  // Alice cannot overwrite Bob's player state
  await assertFails(
    aliceDb
      .collection("sessions")
      .doc("los_santosh_main")
      .collection("players")
      .doc(BOB_UID)
      .update({
        x: 0,
        updatedAt: pastTime(500),
      })
  );

  // Bob writes his VoiceStream frame
  await assertSucceeds(
    bobDb
      .collection("sessions")
      .doc("los_santosh_main")
      .collection("voiceStreams")
      .doc(BOB_UID)
      .set({
        userId: BOB_UID,
        sessionId: "los_santosh_main",
        sessionVisibility: "PUBLIC",
        memberUids: [ALICE_UID, BOB_UID],
        speakerName: "Trevor_LS",
        sequence: 1,
        sampleRate: 8000,
        codec: "MULAW_8K",
        audioBase64: "AAAA////",
        active: true,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Alice cannot spoof Bob's voice stream
  await assertFails(
    aliceDb
      .collection("sessions")
      .doc("los_santosh_main")
      .collection("voiceStreams")
      .doc(BOB_UID)
      .update({
        audioBase64: "SPOOF",
        updatedAt: pastTime(200),
      })
  );

  // Bob posts a chat message; updates are rejected
  await assertSucceeds(
    bobDb
      .collection("sessions")
      .doc("los_santosh_main")
      .collection("chatMessages")
      .doc("msg_1")
      .set({
        userId: BOB_UID,
        sessionId: "los_santosh_main",
        sessionVisibility: "PUBLIC",
        memberUids: [ALICE_UID, BOB_UID],
        senderName: "Trevor_LS",
        text: "Meet at Vespucci Pier!",
        createdAt: created,
      })
  );
  await assertFails(
    bobDb
      .collection("sessions")
      .doc("los_santosh_main")
      .collection("chatMessages")
      .doc("msg_1")
      .update({ text: "Edited" })
  );

  // Bob posts on SnapGram (instaPosts) and Alice likes it
  await assertSucceeds(
    bobDb
      .collection("sessions")
      .doc("los_santosh_main")
      .collection("instaPosts")
      .doc("post_1")
      .set({
        userId: BOB_UID,
        sessionId: "los_santosh_main",
        sessionVisibility: "PUBLIC",
        memberUids: [ALICE_UID, BOB_UID],
        authorName: "Trevor_LS",
        authorColor: "#FF4E50",
        district: "Maze Bank Plaza",
        vehicleType: "INFERNUS",
        caption: "Sunset cruise through Los Santosh!",
        filterStyle: "SUNSET",
        likedBy: [],
        createdAt: created,
        updatedAt: created,
      })
  );

  // Alice likes Bob's post (only toggles her own UID in likedBy)
  await assertSucceeds(
    aliceDb
      .collection("sessions")
      .doc("los_santosh_main")
      .collection("instaPosts")
      .doc("post_1")
      .update({
        likedBy: [ALICE_UID],
        updatedAt: pastTime(200),
      })
  );

  // Alice cannot edit Bob's caption
  await assertFails(
    aliceDb
      .collection("sessions")
      .doc("los_santosh_main")
      .collection("instaPosts")
      .doc("post_1")
      .update({
        caption: "Hijacked caption",
        updatedAt: pastTime(100),
      })
  );
});
