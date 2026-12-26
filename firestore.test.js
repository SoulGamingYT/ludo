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

function makeLeaderboard(uid, name = "Alice", opts = {}) {
  const ts = opts.ts || new Date(Date.now() - 1000);
  return {
    userId: uid,
    displayName: name,
    title: opts.title || "Royal Strategist",
    characterLook: opts.characterLook || "classic|1|0|0|crown",
    coins: opts.coins !== undefined ? opts.coins : 1000,
    wins: opts.wins !== undefined ? opts.wins : 0,
    gamesPlayed: opts.gamesPlayed !== undefined ? opts.gamesPlayed : 0,
    captures: opts.captures !== undefined ? opts.captures : 0,
    rating: opts.rating !== undefined ? opts.rating : 1000,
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
    maxPlayers: opts.maxPlayers || 3,
    entryFee: opts.entryFee !== undefined ? opts.entryFee : 0,
    memberUids: opts.memberUids || [hostUid],
    seatUids: opts.seatUids || [hostUid, "", "", ""],
    seatNames: opts.seatNames || ["Alice", "Open", "Open", "Closed"],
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

test("Leaderboard: signed-in read, owner/admin write, no email allowed, cross-user write denied", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE, { email: "alice@example.com", email_verified: true }).firestore();
  const bob = testEnv.authenticatedContext(BOB, { email: "bob@example.com", email_verified: true }).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  await assertFails(unauth.collection("leaderboard").get());

  // Email field must NOT be allowed on public leaderboard
  await assertFails(
    alice.collection("leaderboard").doc(ALICE).set({ ...makeLeaderboard(ALICE), email: "alice@example.com" })
  );

  await assertSucceeds(alice.collection("leaderboard").doc(ALICE).set(makeLeaderboard(ALICE, "Alice", { coins: 50000, wins: 7 })));
  await assertSucceeds(bob.collection("leaderboard").get());
  await assertFails(bob.collection("leaderboard").doc(ALICE).update({ wins: 999, updatedAt: new Date(Date.now() - 500) }));
  await assertSucceeds(admin.collection("leaderboard").doc(ALICE).update({ ...makeLeaderboard(ALICE, "Alice", { coins: 65000, wins: 7 }) }));
});

test("3-player staked match (50,000 fee) & pooled pot reward payout allowed", async () => {
  const alice = testEnv.authenticatedContext(ALICE, { email: "alice@example.com", email_verified: true }).firestore();
  const bob = testEnv.authenticatedContext(BOB, { email: "bob@example.com", email_verified: true }).firestore();
  const carol = testEnv.authenticatedContext(CAROL, { email: "carol@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(alice.collection("users").doc(ALICE).set(makeProfile(ALICE, "Alice", { coins: 5000 })));
  // Alice claims a 150,000 pot (3P x 50,000) -> allowed
  await assertSucceeds(
    alice.collection("users").doc(ALICE).update({
      coins: 155000,
      totalCoinsEarned: 150000,
      updatedAt: now,
    })
  );
  // Absurd 500,000 jump still rejected
  await assertFails(
    alice.collection("users").doc(ALICE).update({
      coins: 655000,
      updatedAt: now,
    })
  );

  // Entry fee above 50,000 rejected
  await assertFails(alice.collection("matches").doc("TOOBIG").set(makeMatch(ALICE, "TOOBIG", { maxPlayers: 3, entryFee: 100000 })));

  // Valid 3-player room with 50,000 entry fee
  await assertSucceeds(alice.collection("matches").doc("TRIO50").set(makeMatch(ALICE, "TRIO50", { maxPlayers: 3, entryFee: 50000 })));
  await assertSucceeds(
    bob.collection("matches").doc("TRIO50").update({
      memberUids: [ALICE, BOB],
      seatUids: [ALICE, BOB, "", ""],
      seatNames: ["Alice", "Bob", "Open", "Closed"],
      seatTypes: ["human", "human", "empty", "empty"],
      status: "waiting",
      updatedAt: now,
    })
  );
  await assertSucceeds(
    carol.collection("matches").doc("TRIO50").update({
      memberUids: [ALICE, BOB, CAROL],
      seatUids: [ALICE, BOB, CAROL, ""],
      seatNames: ["Alice", "Bob", "Carol", "Closed"],
      seatTypes: ["human", "human", "human", "empty"],
      status: "playing",
      updatedAt: now,
    })
  );
});

test("Admin (asjidmalik51@gmail.com) privileges enforced and spoofed unverified email denied", async () => {
  const alice = testEnv.authenticatedContext(ALICE, { email: "alice@example.com", email_verified: true }).firestore();
  const spoofAdmin = testEnv.authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 800);

  await assertSucceeds(alice.collection("users").doc(ALICE).set(makeProfile(ALICE)));
  await assertFails(spoofAdmin.collection("users").get());
  await assertSucceeds(admin.collection("users").get());
  await assertSucceeds(
    admin.collection("users").doc(ALICE).update({ coins: 50000, updatedAt: now })
  );
});

test("Avatars, VIP frames, custom photo cap, achievements (append-only), and Mon-Sun login rewards enforced", async () => {
  const alice = testEnv.authenticatedContext(ALICE, { email: "alice@example.com", email_verified: true }).firestore();
  const bob = testEnv.authenticatedContext(BOB, { email: "bob@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 800);

  await assertSucceeds(
    alice.collection("users").doc(ALICE).set({
      ...makeProfile(ALICE, "Alice"),
      avatarId: "initial",
      avatarFrame: "classic_gold",
      customAvatarData: "",
      weeklyRewardWeekId: 0,
      weeklyClaimedDays: [],
      loginStreakDays: 0,
      claimedAchievements: [],
    })
  );

  // Valid custom avatar + VIP frame + daily reward + achievement claim
  await assertSucceeds(
    alice.collection("users").doc(ALICE).update({
      avatarId: "custom",
      avatarFrame: "royal_emerald",
      customAvatarData: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
      weeklyRewardWeekId: 20261221,
      weeklyClaimedDays: [0, 1],
      loginStreakDays: 2,
      claimedAchievements: ["style_icon"],
      coins: 1500,
      totalCoinsEarned: 500,
      lastDailyClaimDay: 20810,
      updatedAt: now,
    })
  );

  // Attempting to remove a claimed achievement to re-claim must fail
  await assertFails(
    alice.collection("users").doc(ALICE).update({
      claimedAchievements: [],
      updatedAt: now,
    })
  );

  // Oversized custom avatar (> 32000 chars) rejected
  await assertFails(
    alice.collection("users").doc(ALICE).update({
      customAvatarData: "x".repeat(33000),
      updatedAt: now,
    })
  );

  // Public leaderboard accepts avatar/frame/photo projection without email
  await assertSucceeds(
    alice.collection("leaderboard").doc(ALICE).set({
      ...makeLeaderboard(ALICE, "Alice"),
      avatarId: "custom",
      avatarFrame: "royal_emerald",
      customAvatarData: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
    })
  );
  await assertSucceeds(bob.collection("leaderboard").get());
  await assertFails(
    bob.collection("leaderboard").doc(ALICE).update({
      avatarFrame: "obsidian_diamond",
      updatedAt: now,
    })
  );
});

test("Board & Dice theme ownership is append-only and owner-scoped", async () => {
  const alice = testEnv.authenticatedContext(ALICE, { email: "alice@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 800);

  await assertSucceeds(
    alice.collection("users").doc(ALICE).set({
      ...makeProfile(ALICE, "Alice", { coins: 5000 }),
      equippedBoardTheme: "classic_royal",
      equippedDiceTheme: "ivory_marble",
      ownedBoardThemes: ["classic_royal"],
      ownedDiceThemes: ["ivory_marble"],
    })
  );

  // Valid purchase + equip of midnight_casino (2500) and obsidian_gold (1500)
  await assertSucceeds(
    alice.collection("users").doc(ALICE).update({
      coins: 1000,
      ownedBoardThemes: ["classic_royal", "midnight_casino"],
      ownedDiceThemes: ["ivory_marble", "obsidian_gold"],
      equippedBoardTheme: "midnight_casino",
      equippedDiceTheme: "obsidian_gold",
      updatedAt: now,
    })
  );

  // Cannot drop already-owned themes
  await assertFails(
    alice.collection("users").doc(ALICE).update({
      ownedBoardThemes: ["classic_royal"],
      updatedAt: now,
    })
  );
});


