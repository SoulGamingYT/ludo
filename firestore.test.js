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
const ADMIN_UID = "admin_uid_asjid";
const ADMIN_EMAIL = "asjidmalik51@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function makeProfile(uid, name = "Alice", opts = {}) {
  const ts = opts.ts || new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: name,
    email: opts.email || `${name.toLowerCase()}@example.com`,
    title: "Royal Strategist",
    bio: "Bring your best rolls.",
    characterLook: "classic|1|0|0|crown",
    coins: opts.coins !== undefined ? opts.coins : 1000,
    totalCoinsEarned: opts.totalCoinsEarned !== undefined ? opts.totalCoinsEarned : 0,
    lastDailyClaimDay: opts.lastDailyClaimDay !== undefined ? opts.lastDailyClaimDay : 0,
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
    entryFee: opts.entryFee !== undefined ? opts.entryFee : 0,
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

function makeEconomy(ts = new Date(Date.now() - 1000)) {
  return {
    startingCoins: 1000,
    dailyBonusCoins: 250,
    winRewardCoins: 150,
    captureRewardCoins: 15,
    participationRewardCoins: 25,
    maintenanceBanner: "Double Coin Weekend!",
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
  await assertFails(unauth.collection("config").doc("economy").get());
  await assertFails(unauth.collection("matches").where("status", "==", "waiting").where("publicMatch", "==", true).get());
  await assertFails(unauth.collection("matches").doc("AB12CD").set(makeMatch(ALICE)));
});

test("User profile & Gold Coins: owner lifecycle, anti-minting caps, cross-user denial", async () => {
  const alice = testEnv.authenticatedContext(ALICE, { email: "alice@example.com", email_verified: true }).firestore();
  const bob = testEnv.authenticatedContext(BOB, { email: "bob@example.com", email_verified: true }).firestore();

  await assertSucceeds(alice.collection("users").doc(ALICE).set(makeProfile(ALICE)));

  // Non-admin cannot mint excessive starting coins on signup
  await assertFails(bob.collection("users").doc(BOB).set(makeProfile(BOB, "Bob", { coins: 999999 })));
  await assertSucceeds(bob.collection("users").doc(BOB).set(makeProfile(BOB, "Bob")));

  // Valid daily bonus claim & match reward
  await assertSucceeds(
    alice.collection("users").doc(ALICE).update({
      coins: 1250,
      totalCoinsEarned: 250,
      lastDailyClaimDay: 20810,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Non-admin cannot jump coins by 50,000 in one update
  await assertFails(
    alice.collection("users").doc(ALICE).update({
      coins: 51250,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Cross-user isolation still holds for non-admins
  await assertFails(bob.collection("users").doc(ALICE).get());
  await assertFails(bob.collection("users").get());
  await assertFails(bob.collection("users").doc(ALICE).update({ coins: 0, updatedAt: new Date(Date.now() - 400) }));

  // Ghost field rejected
  await assertFails(
    alice.collection("users").doc(ALICE).update({ isAdmin: true, updatedAt: new Date(Date.now() - 400) })
  );
});

test("Admin (asjidmalik51@gmail.com) privileges enforced and spoofed unverified email denied", async () => {
  const alice = testEnv.authenticatedContext(ALICE, { email: "alice@example.com", email_verified: true }).firestore();
  const spoofAdmin = testEnv.authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 800);

  await assertSucceeds(alice.collection("users").doc(ALICE).set(makeProfile(ALICE)));
  await assertSucceeds(alice.collection("matches").doc("ROOM42").set(makeMatch(ALICE, "ROOM42", { entryFee: 250, publicMatch: false })));

  // Non-admin and unverified spoof CANNOT write economy config or read other players
  await assertFails(alice.collection("config").doc("economy").set(makeEconomy(now)));
  await assertFails(spoofAdmin.collection("config").doc("economy").set(makeEconomy(now)));
  await assertFails(spoofAdmin.collection("users").get());
  await assertFails(spoofAdmin.collection("users").doc(ALICE).update({ coins: 50000, updatedAt: now }));
  await assertFails(spoofAdmin.collection("matches").doc("ROOM42").delete());

  // Verified admin CAN write economy config, list players, grant coins, and moderate rooms
  await assertSucceeds(admin.collection("config").doc("economy").set(makeEconomy(now)));
  await assertSucceeds(alice.collection("config").doc("economy").get());
  await assertSucceeds(admin.collection("users").get());
  await assertSucceeds(
    admin.collection("users").doc(ALICE).update({
      coins: 50000,
      totalCoinsEarned: 49000,
      title: "VIP Champion",
      updatedAt: now,
    })
  );
  await assertSucceeds(admin.collection("matches").get());
  await assertSucceeds(admin.collection("matches").doc("ROOM42").delete());
});

test("Matches: entryFee immutable, public lobby query, join, stacked-6 roll sync, finish lock", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const bob = testEnv.authenticatedContext(BOB).firestore();
  const carol = testEnv.authenticatedContext(CAROL).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(alice.collection("matches").doc("AB12CD").set(makeMatch(ALICE, "AB12CD", { entryFee: 100 })));

  await assertSucceeds(
    bob.collection("matches")
      .where("status", "==", "waiting")
      .where("publicMatch", "==", true)
      .limit(20)
      .get()
  );

  // Unfiltered list still denied for regular players
  await assertFails(bob.collection("matches").get());

  // Bob cannot tamper with entryFee when joining
  await assertFails(
    bob.collection("matches").doc("AB12CD").update({
      entryFee: 0,
      memberUids: [ALICE, BOB],
      seatUids: [ALICE, "", BOB, ""],
      seatNames: ["Alice", "Closed", "Bob", "Closed"],
      seatTypes: ["human", "empty", "human", "empty"],
      status: "playing",
      updatedAt: now,
    })
  );

  // Valid join
  await assertSucceeds(
    bob.collection("matches").doc("AB12CD").update({
      memberUids: [ALICE, BOB],
      seatUids: [ALICE, "", BOB, ""],
      seatNames: ["Alice", "Closed", "Bob", "Closed"],
      seatTypes: ["human", "empty", "human", "empty"],
      seatLooks: ["classic|1|0|0|crown", "sage|1|1|3|hat", "ace|3|3|4|cap", "ace|0|3|4|cap"],
      status: "playing",
      updatedAt: now,
    })
  );

  await assertFails(carol.collection("matches").doc("AB12CD").get());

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

  await assertFails(bob.collection("matches").doc("AB12CD").update({ winnerSeat: 2, updatedAt: now }));
});
