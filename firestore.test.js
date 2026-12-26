const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid_001";
const BOB = "bob_uid_002";
const CAROL = "carol_uid_003";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function makeProfile(uid, name = "Alice", ts = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    displayName: name,
    title: "Royal Strategist",
    bio: "Bring your best rolls.",
    characterLook: "classic|1|0|0|crown",
    wins: 0,
    gamesPlayed: 0,
    captures: 0,
    rating: 1000,
    createdAt: ts,
    updatedAt: ts,
  };
}

function makeMatch(hostUid, code = "AB12CD", opts = {}) {
  const ts = opts.ts || new Date(Date.now() - 2000);
  return {
    roomCode: code,
    hostUid,
    status: opts.status || "waiting",
    publicMatch: opts.publicMatch !== undefined ? opts.publicMatch : true,
    maxPlayers: opts.maxPlayers || 2,
    memberUids: opts.memberUids || [hostUid],
    seatUids: opts.seatUids || [hostUid, "", "", ""],
    seatNames: opts.seatNames || ["Alice", "Closed", "Open", "Closed"],
    seatTypes: opts.seatTypes || ["human", "empty", "empty", "empty"],
    seatLooks: opts.seatLooks || [
      "classic|1|0|0|crown",
      "sage|1|1|3|hat",
      "classic|3|2|1|glasses",
      "ace|0|3|4|cap",
    ],
    currentTurn: 0,
    turnPhase: "ROLL",
    lastDiceValue: 0,
    lastDiceSeed: 1,
    consecutiveSixes: 0,
    rollSeq: 0,
    moveSeq: 0,
    lastMovedPawn: -1,
    lastCapturedPawn: -1,
    pawns: Array(16).fill(-1),
    rules: opts.rules || "classic|1|0|1|1|0|1",
    pendingRolls: opts.pendingRolls || [],
    hasBonusRoll: opts.hasBonusRoll !== undefined ? opts.hasBonusRoll : true,
    seatKills: opts.seatKills || [0, 0, 0, 0],
    winnerSeat: -1,
    createdAt: ts,
    updatedAt: ts,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are denied all reads and writes", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE).get());
  await assertFails(unauth.collection("users").doc(ALICE).set(makeProfile(ALICE)));
  await assertFails(unauth.collection("matches").where("status", "==", "waiting").where("publicMatch", "==", true).get());
  await assertFails(unauth.collection("matches").doc("AB12CD").set(makeMatch(ALICE)));
});

test("User profile: owner create, partial update, cross-user denial, future timestamp & ghost key rejected", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const bob = testEnv.authenticatedContext(BOB).firestore();

  await assertSucceeds(alice.collection("users").doc(ALICE).set(makeProfile(ALICE)));
  await assertSucceeds(
    alice.collection("users").doc(ALICE).update({
      wins: 1,
      gamesPlayed: 1,
      captures: 2,
      rating: 1028,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user isolation
  await assertFails(bob.collection("users").doc(ALICE).get());
  await assertFails(bob.collection("users").doc(ALICE).update({ wins: 99, updatedAt: new Date(Date.now() - 500) }));

  // Future timestamp rejected
  await assertFails(
    alice.collection("users").doc(ALICE).update({
      wins: 2,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Valid profile customization update with upgraded 7-part character look
  await assertSucceeds(
    alice.collection("users").doc(ALICE).update({
      displayName: "QueenAlice",
      title: "Dice Master",
      bio: "Always rolling sixes!",
      characterLook: "knight|2|4|1|spiky|helmet|fierce",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Overlong bio / title rejected
  await assertFails(
    alice.collection("users").doc(ALICE).update({
      bio: "x".repeat(81),
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE).update({
      title: "t".repeat(33),
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Ghost field & @DocumentId 'id' rejected on create
  await assertFails(
    bob.collection("users").doc(BOB).set({ ...makeProfile(BOB, "Bob"), isAdmin: true })
  );
  await assertFails(
    bob.collection("users").doc(BOB).set({ ...makeProfile(BOB, "Bob"), id: BOB })
  );
});

test("Matches: create, public lobby query, unfiltered list denied, join, start, gameplay sync, terminal lock", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const bob = testEnv.authenticatedContext(BOB).firestore();
  const carol = testEnv.authenticatedContext(CAROL).firestore();
  const now = new Date(Date.now() - 1000);

  // Alice creates a public 2-player waiting match
  await assertSucceeds(alice.collection("matches").doc("AB12CD").set(makeMatch(ALICE, "AB12CD")));

  // Exact Kotlin matchmaking query succeeds
  await assertSucceeds(
    bob.collection("matches")
      .where("status", "==", "waiting")
      .where("publicMatch", "==", true)
      .limit(20)
      .get()
  );

  // Unfiltered list on matches collection MUST be rejected
  await assertFails(bob.collection("matches").get());

  // Bob joins seat 2 -> flips match to playing
  await assertSucceeds(
    bob.collection("matches").doc("AB12CD").update({
      memberUids: [ALICE, BOB],
      seatUids: [ALICE, "", BOB, ""],
      seatNames: ["Alice", "Closed", "Bob", "Closed"],
      seatTypes: ["human", "empty", "human", "empty"],
      seatLooks: [
        "classic|1|0|0|crown",
        "sage|1|1|3|hat",
        "ace|3|3|4|cap",
        "ace|0|3|4|cap",
      ],
      status: "playing",
      updatedAt: now,
    })
  );

  // Outsider Carol cannot read or join an active playing match
  await assertFails(carol.collection("matches").doc("AB12CD").get());
  await assertFails(
    carol.collection("matches").doc("AB12CD").update({
      memberUids: [ALICE, BOB, CAROL],
      seatUids: [ALICE, CAROL, BOB, ""],
      seatNames: ["Alice", "Carol", "Bob", "Closed"],
      seatTypes: ["human", "human", "human", "empty"],
      status: "playing",
      updatedAt: now,
    })
  );

  // Member Alice performs a valid stacked-6 dice roll sync
  await assertSucceeds(
    alice.collection("matches").doc("AB12CD").update({
      currentTurn: 0,
      turnPhase: "ROLL",
      lastDiceValue: 6,
      lastDiceSeed: 99123,
      consecutiveSixes: 1,
      pendingRolls: [6],
      hasBonusRoll: true,
      seatKills: [0, 0, 0, 0],
      rollSeq: 1,
      moveSeq: 0,
      lastMovedPawn: -1,
      lastCapturedPawn: -1,
      pawns: Array(16).fill(-1),
      winnerSeat: -1,
      status: "playing",
      updatedAt: now,
    })
  );

  // Immutable field hostUid mutation MUST fail
  await assertFails(
    bob.collection("matches").doc("AB12CD").update({
      hostUid: BOB,
      updatedAt: now,
    })
  );

  // Finish the match & verify terminal state lock rejects subsequent updates
  await assertSucceeds(
    alice.collection("matches").doc("AB12CD").update({
      currentTurn: 0,
      turnPhase: "FINISHED",
      winnerSeat: 0,
      status: "finished",
      moveSeq: 1,
      pawns: [56, 56, 56, 56, -1, -1, -1, -1, 10, 12, -1, -1, -1, -1, -1, -1],
      updatedAt: now,
    })
  );

  await assertFails(
    bob.collection("matches").doc("AB12CD").update({
      winnerSeat: 2,
      updatedAt: now,
    })
  );
});

test("Matches: private room cannot be scraped by list query; host can delete waiting room", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const bob = testEnv.authenticatedContext(BOB).firestore();

  await assertSucceeds(
    alice.collection("matches").doc("PRIV99").set(makeMatch(ALICE, "PRIV99", { publicMatch: false }))
  );

  // Bob's public query does not grant access to private waiting room
  await assertFails(
    bob.collection("matches").where("publicMatch", "==", false).get()
  );

  // Bob cannot delete Alice's waiting room
  await assertFails(bob.collection("matches").doc("PRIV99").delete());
  // Host Alice CAN delete her waiting room
  await assertSucceeds(alice.collection("matches").doc("PRIV99").delete());
});
