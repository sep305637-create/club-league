const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_fcm_0";
const ALICE_UID = "alice_mgr_1";
const BOB_UID = "bob_mgr_2";
const EVE_UID = "eve_outsider_3";
const THREAD_ID = `${ALICE_UID}__${BOB_UID}`;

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

function baseUserPayload(uid, displayName, past) {
  return {
    uid,
    displayName,
    normalizedUsername: displayName.replace(/\s+/g, ""),
    publicId: `CL-${String(100000 + (uid.length * 7919) % 899999)}`,
    needsPersianName: false,
    joinedJalali: "۱۴۰۵/۰۹/۱۵",
    privacyShowClubStats: true,
    privacyAllowFriendRequests: true,
    activeDeviceId: "dev_android_1001",
    activeDeviceLabel: "Pixel 8 Pro",
    role: "manager",
    temporarilyDisabled: false,
    fcTokenBalance: 10000,
    chatMutedUntilMs: 0,
    lastDailyPackAtMs: 0,
    careerMatches: 0,
    careerWins: 0,
    careerDraws: 0,
    careerLosses: 0,
    careerTitles: 0,
    globalRankScore: 0,
    tutorialCompleted: false,
    createdAt: past,
    updatedAt: past,
  };
}

function baseClubPayload(leagueCode, nameFa, nameOriginal, shortCode, past, ownerUid = "", ownerName = "") {
  return {
    realm: "fcm_global",
    leagueCode,
    nameFa,
    nameOriginal,
    shortCode,
    membershipVerified: true,
    verificationNote: "EPL 2025-26 verified",
    ownerUid,
    ownerName,
    stadiumName: `ورزشگاه خانگی ${nameFa}`,
    stadiumLevel: 1,
    stadiumCapacity: 15000,
    facilityLevel: 1,
    academyLevel: 1,
    fansCount: 10000,
    fansMood: 70,
    winStreak: 0,
    lossStreak: 0,
    played: 0,
    wins: 0,
    draws: 0,
    losses: 0,
    gf: 0,
    ga: 0,
    pts: 0,
    updatedAt: past,
  };
}

async function seedWorldAndUsers() {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admins").doc(ADMIN_UID).set({ granted: true });
    await db.collection("users").doc(ALICE_UID).set(baseUserPayload(ALICE_UID, "مربی علی", past));
    await db.collection("users").doc(BOB_UID).set(baseUserPayload(BOB_UID, "مربی بابک", past));
    await db.collection("users").doc(EVE_UID).set(baseUserPayload(EVE_UID, "کاربر ثالث", past));

    await db.collection("leagues").doc("epl").set({
      realm: "fcm_global",
      code: "epl",
      nameFa: "لیگ برتر انگلیس",
      nameOriginal: "English Premier League",
      countryFa: "انگلیس",
      qualityTier: 1.0,
      capacity: 14,
      minActiveUsers: 11,
      active: false,
      realUsersCount: 2,
      lastCheckedAtMs: Date.now() - 5000,
      updatedAt: past,
    });

    await db.collection("clubs").doc("epl_ars").set(
      baseClubPayload("epl", "آرسنال", "Arsenal", "ARS", past, ALICE_UID, "مربی علی")
    );
    await db.collection("clubs").doc("epl_che").set(
      baseClubPayload("epl", "چلسی", "Chelsea", "CHE", past, BOB_UID, "مربی بابک")
    );
    await db.collection("clubs").doc("epl_liv").set(
      baseClubPayload("epl", "لیورپول", "Liverpool", "LIV", past, "", "")
    );
    await db.collection("clubs").doc("l1_rei").set(
      baseClubPayload("epl", "ریمس", "Reims", "REI", past, "", "")
    );

    await db.collection("players").doc("pl_saka").set({
      realm: "fcm_global",
      clubId: "epl_ars",
      clubNameFa: "آرسنال",
      leagueCode: "epl",
      nameFa: "بوکایو ساکا",
      nameOriginal: "Bukayo Saka",
      age: 24,
      nationalityFa: "انگلیس",
      primaryPosition: "FW",
      detailedPosition: "RW",
      shirtNumber: 7,
      ovr: 88,
      pace: 87,
      shooting: 84,
      passing: 85,
      defending: 62,
      physical: 76,
      dribbling: 89,
      goalkeeping: 12,
      verificationStatus: "verified",
      injuryStatus: "healthy",
      injuryMatchesRemaining: 0,
      energy: 95,
      trainingGrowthUsed: 0,
      trainingGrowthCap: 5,
      contractYears: 3,
      contractExpiresAtMs: Date.now() + 90 * 86400000,
      freeAgent: false,
      retired: false,
      onTransferList: false,
      marketValueMin: 8000,
      marketValueMax: 16000,
      updatedAt: past,
    });

    await db.collection("economy_config").doc("default").set({
      realm: "fcm_global",
      trainingCost: 250,
      energyDrinkCost: 150,
      coachHireCost: 1200,
      assistantHireCost: 900,
      stadiumUpgradeBase: 2500,
      facilityUpgradeBase: 2000,
      academyUpgradeBase: 1800,
      contract1y: 300,
      contract2y: 550,
      contract3y: 800,
      contract4y: 1050,
      contract5y: 1300,
      winReward: 600,
      drawReward: 250,
      leagueChampionReward: 8000,
      knockoutChampionReward: 10000,
      friendlyCostMin: 100,
      friendlyCostMax: 1000,
      friendlyWinReward: 350,
      dailyFreePackTokens: 150,
      earlyLoanRecallFeePct: 25,
      updatedAt: past,
    });
  });
}

test("Unauthenticated user: denied across all Football Club Manager collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("leagues").where("realm", "==", "fcm_global").get());
  await assertFails(unauthDb.collection("clubs").where("realm", "==", "fcm_global").get());
  await assertFails(unauthDb.collection("players").where("realm", "==", "fcm_global").get());
  await assertFails(unauthDb.collection("matches").where("realm", "==", "fcm_global").get());
  await assertFails(unauthDb.collection("public_chat").where("realm", "==", "fcm_global").get());
  await assertFails(unauthDb.collection("transfer_offers").where("participantUids", "array-contains", ALICE_UID).get());
});

test("User onboarding, privilege escalation, cross-user isolation & delete block", async () => {
  const past = new Date(Date.now() - 5000);
  const newDb = testEnv.authenticatedContext("new_mgr_1").firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Valid initial manager creation with starter balance 10000 succeeds
  await assertSucceeds(
    newDb.collection("users").doc("new_mgr_1").set(baseUserPayload("new_mgr_1", "مربی جدید", past))
  );

  // Admin role escalation rejected on create
  await assertFails(
    testEnv.authenticatedContext("evil_admin").firestore().collection("users").doc("evil_admin").set({
      ...baseUserPayload("evil_admin", "ادمین جعلی", past),
      role: "admin",
    })
  );

  // Inflated starter balance rejected on create
  await assertFails(
    testEnv.authenticatedContext("rich_cheater").firestore().collection("users").doc("rich_cheater").set({
      ...baseUserPayload("rich_cheater", "متقلب", past),
      fcTokenBalance: 999999,
    })
  );

  // Permanent account deletion is blocked (v1 supports temporary deactivation only)
  await assertSucceeds(
    newDb.collection("users").doc("new_mgr_1").update({
      temporarilyDisabled: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(newDb.collection("users").doc("new_mgr_1").delete());

  // Muted user cannot clear or shorten their own mute timestamp
  await assertSucceeds(
    newDb.collection("users").doc("new_mgr_1").update({
      chatMutedUntilMs: Date.now() + 86400000,
      updatedAt: new Date(Date.now() - 900),
    })
  );
  await assertFails(
    newDb.collection("users").doc("new_mgr_1").update({
      chatMutedUntilMs: 0,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Cross-user read/list/wallet write denied
  await assertFails(aliceDb.collection("users").doc("new_mgr_1").get());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(newDb.collection("admins").doc("new_mgr_1").set({ granted: true }));

  // Subcollection login_history & ledger scoped to owner
  await assertSucceeds(
    newDb.collection("users").doc("new_mgr_1").collection("login_history").doc("lh_1").set({
      uid: "new_mgr_1",
      deviceId: "dev_android_1001",
      deviceLabel: "Pixel 8 Pro",
      status: "active",
      jalaliDate: "۱۴۰۵/۰۹/۱۴",
      iranTime: "۱۴:۳۰",
      createdAt: past,
    })
  );
  await assertFails(aliceDb.collection("users").doc("new_mgr_1").collection("login_history").get());

  // Legacy pre-game users/{uid} (e.g., from previous app without fcTokenBalance) can migrate once via .set()
  const LEGACY_UID = "u_legacy_school";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(LEGACY_UID).set({
      uid: LEGACY_UID,
      fullName: "پرهام",
      role: "admin",
      studentCode: "123456",
      createdAt: past,
    });
  });
  const legacyDb = testEnv.authenticatedContext(LEGACY_UID).firestore();
  // Cannot migrate directly into admin role or inflated balance
  await assertFails(
    legacyDb.collection("users").doc(LEGACY_UID).set({
      ...baseUserPayload(LEGACY_UID, "پرهام", past),
      role: "admin",
    })
  );
  await assertFails(
    legacyDb.collection("users").doc(LEGACY_UID).set({
      ...baseUserPayload(LEGACY_UID, "پرهام", past),
      fcTokenBalance: 999999,
    })
  );
  // Valid migration to standard manager succeeds
  await assertSucceeds(
    legacyDb.collection("users").doc(LEGACY_UID).set(baseUserPayload(LEGACY_UID, "پرهام", past))
  );
  // Once migrated (fcTokenBalance exists), user cannot re-reset role or createdAt or balance via set
  await assertFails(
    legacyDb.collection("users").doc(LEGACY_UID).set({
      ...baseUserPayload(LEGACY_UID, "پرهام", new Date(Date.now() - 100)),
      fcTokenBalance: 10000,
      role: "admin",
    })
  );
});

test("Clubs atomic claim, player ownership, and unfiltered shared query denial", async () => {
  await seedWorldAndUsers();
  const past = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();

  // Filtered realm queries succeed; unfiltered shared list queries fail
  await assertSucceeds(aliceDb.collection("leagues").where("realm", "==", "fcm_global").get());
  await assertFails(aliceDb.collection("leagues").get());
  await assertSucceeds(aliceDb.collection("clubs").where("realm", "==", "fcm_global").get());
  await assertFails(aliceDb.collection("clubs").get());
  await assertSucceeds(aliceDb.collection("players").where("realm", "==", "fcm_global").get());
  await assertFails(aliceDb.collection("players").get());

  // Eve cannot create a pre-claimed fake club
  await assertFails(
    eveDb.collection("clubs").doc("fake_club").set(
      baseClubPayload("epl", "تیم جعلی", "Fake FC", "FAK", past, EVE_UID, "کاربر ثالث")
    )
  );

  // Eve can atomically claim an unclaimed club (epl_liv), then Alice cannot steal it
  await assertSucceeds(
    eveDb.collection("clubs").doc("epl_liv").update({
      ownerUid: EVE_UID,
      ownerName: "کاربر ثالث",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("clubs").doc("epl_liv").update({
      ownerUid: ALICE_UID,
      ownerName: "مربی علی",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner Alice can train/renew her player, Eve cannot
  await assertSucceeds(
    aliceDb.collection("players").doc("pl_saka").update({
      energy: 100,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    eveDb.collection("players").doc("pl_saka").update({
      energy: 10,
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("Matches: lineup permissions, 3-minute reveal lock, and terminal completed immutability", async () => {
  await seedWorldAndUsers();
  const past = new Date(Date.now() - 10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();

  // Alice schedules a friendly match vs Bob
  await assertSucceeds(
    aliceDb.collection("matches").doc("fr_1").set({
      realm: "fcm_global",
      seasonNumber: 1,
      leagueCode: "epl",
      matchType: "friendly",
      roundNumber: 1,
      homeClubId: "epl_ars",
      awayClubId: "epl_che",
      homeClubName: "آرسنال",
      awayClubName: "چلسی",
      homeOwnerUid: ALICE_UID,
      awayOwnerUid: BOB_UID,
      scheduledAtMs: Date.now() + 600000,
      kickoffJalali: "۱۴۰۵/۰۹/۱۵",
      kickoffIrst: "۱۳:۰۰",
      status: "scheduled",
      updatedAt: past,
    })
  );

  // Away owner Bob can set ONLY away tactic/lineup, cannot tamper with home fields
  await assertSucceeds(
    bobDb.collection("matches").doc("fr_1").update({
      awayFormation: "4-3-3",
      awayTactic: "counter_attack",
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  // Participants can sync scheduled friendly kickoff time ('۱۹:۰۰' or '۱۶:۲۰'); arbitrary times or outsiders fail
  await assertSucceeds(
    aliceDb.collection("matches").doc("fr_1").update({
      kickoffIrst: "۱۶:۲۰",
      kickoffJalali: "۱۴۰۵/۰۹/۱۸",
      scheduledAtMs: Date.now() + 900000,
      updatedAt: new Date(Date.now() - 1800),
    })
  );
  await assertSucceeds(
    bobDb.collection("matches").doc("fr_1").update({
      kickoffIrst: "۱۹:۰۰",
      kickoffJalali: "۱۴۰۵/۰۹/۱۸",
      scheduledAtMs: Date.now() + 3600000,
      updatedAt: new Date(Date.now() - 1700),
    })
  );
  await assertFails(
    aliceDb.collection("matches").doc("fr_1").update({
      kickoffIrst: "۱۰:۰۰",
      updatedAt: new Date(Date.now() - 1600),
    })
  );
  await assertFails(
    eveDb.collection("matches").doc("fr_1").update({
      kickoffIrst: "۱۶:۲۰",
      updatedAt: new Date(Date.now() - 1600),
    })
  );
  await assertFails(
    bobDb.collection("matches").doc("fr_1").update({
      homeTactic: "defensive",
      updatedAt: new Date(Date.now() - 1500),
    })
  );
  await assertFails(
    eveDb.collection("matches").doc("fr_1").update({
      awayTactic: "high_press",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Start match -> in_progress with future revealAtMs (+180s)
  await assertSucceeds(
    aliceDb.collection("matches").doc("fr_1").update({
      status: "in_progress",
      computedAtMs: Date.now(),
      revealAtMs: Date.now() + 180000,
      homeScore: 2,
      awayScore: 1,
      reportSummary: "گل اول ساکا",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cannot mark completed BEFORE revealAtMs expires
  await assertFails(
    aliceDb.collection("matches").doc("fr_1").update({
      status: "completed",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Simulate expired revealAtMs, then complete match -> terminal completed lock blocks later edits
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("matches").doc("fr_1").update({
      revealAtMs: Date.now() - 5000,
    });
  });
  await assertSucceeds(
    aliceDb.collection("matches").doc("fr_1").update({
      status: "completed",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    aliceDb.collection("matches").doc("fr_1").update({
      homeScore: 5,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Automatic scheduled -> completed allowed ONLY after scheduledAtMs + 180s
  await assertSucceeds(
    aliceDb.collection("matches").doc("fr_auto_early").set({
      realm: "fcm_global",
      seasonNumber: 1,
      leagueCode: "epl",
      matchType: "friendly",
      roundNumber: 1,
      homeClubId: "epl_ars",
      awayClubId: "epl_che",
      homeClubName: "آرسنال",
      awayClubName: "چلسی",
      homeOwnerUid: ALICE_UID,
      awayOwnerUid: BOB_UID,
      scheduledAtMs: Date.now() - 60000,
      kickoffJalali: "۱۴۰۵/۰۹/۱۵",
      kickoffIrst: "۱۹:۰۰",
      status: "scheduled",
      updatedAt: past,
    })
  );
  await assertFails(
    aliceDb.collection("matches").doc("fr_auto_early").update({
      status: "completed",
      revealAtMs: Date.now() + 120000,
      homeScore: 1,
      awayScore: 0,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  const pastKickoff = Date.now() - 200000;
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("matches").doc("fr_auto_early").update({
      scheduledAtMs: pastKickoff,
    });
  });
  await assertSucceeds(
    aliceDb.collection("matches").doc("fr_auto_early").update({
      status: "completed",
      computedAtMs: pastKickoff,
      revealAtMs: pastKickoff + 180000,
      homeScore: 2,
      awayScore: 1,
      reportSummary: "نتیجه خودکار",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Club owner can update own player's injuryStatus & injuryMatchesRemaining, opponent cannot
  await assertSucceeds(
    aliceDb.collection("players").doc("pl_saka").update({
      energy: 35,
      injuryStatus: "minor",
      injuryMatchesRemaining: 1,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    bobDb.collection("players").doc("pl_saka").update({
      energy: 35,
      injuryStatus: "minor",
      injuryMatchesRemaining: 1,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Hidden bilateral transfer offers, complete chat/DM lockdown, and admin economy_config", async () => {
  await seedWorldAndUsers();
  const past = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();

  // Bob makes hidden transfer offer to Alice for Saka
  await assertSucceeds(
    bobDb.collection("transfer_offers").doc("off_1").set({
      participantUids: [BOB_UID, ALICE_UID],
      buyerClubId: "epl_che",
      buyerClubName: "چلسی",
      buyerOwnerUid: BOB_UID,
      sellerClubId: "epl_ars",
      sellerClubName: "آرسنال",
      sellerOwnerUid: ALICE_UID,
      playerId: "pl_saka",
      playerName: "بوکایو ساکا",
      offerType: "buy",
      offeredAmount: 10000,
      buyerFeePaid: 500,
      sellerFeePaid: 0,
      windowCode: "S1_W1",
      status: "pending",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Third-party Eve CANNOT see hidden transfer offer
  await assertFails(eveDb.collection("transfer_offers").doc("off_1").get());
  await assertFails(eveDb.collection("transfer_offers").where("participantUids", "array-contains", BOB_UID).get());
  await assertSucceeds(aliceDb.collection("transfer_offers").where("participantUids", "array-contains", ALICE_UID).get());

  // Seller Alice accepts offer with 5% commission
  await assertSucceeds(
    aliceDb.collection("transfer_offers").doc("off_1").update({
      status: "accepted",
      sellerFeePaid: 500,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Private threads, DMs, and public_chat are completely locked down for everyone
  await assertFails(
    aliceDb.collection("private_threads").doc(THREAD_ID).set({
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: ["مربی علی", "مربی بابک"],
      lastMessage: "سلام درباره انتقال صحبت کنیم",
      lastSenderUid: ALICE_UID,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(aliceDb.collection("private_threads").doc(THREAD_ID).get());
  await assertFails(
    bobDb.collection("private_threads").doc(THREAD_ID).collection("messages").doc("msg_1").set({
      threadId: THREAD_ID,
      participantUids: [ALICE_UID, BOB_UID],
      senderUid: BOB_UID,
      senderName: "مربی بابک",
      body: "قیمت پیشنهادی آماده است",
      jalaliDate: "۱۴۰۵/۰۹/۱۴",
      iranTime: "۱۵:۰۰",
      createdAt: past,
    })
  );
  await assertFails(
    aliceDb.collection("public_chat").doc("chat_alice").set({
      realm: "fcm_global",
      senderUid: ALICE_UID,
      senderName: "مربی علی",
      body: "سلام به همه مربیان لیگ برتر",
      jalaliDate: "۱۴۰۵/۰۹/۱۴",
      iranTime: "۱۵:۱۱",
      createdAt: past,
    })
  );
  await assertFails(aliceDb.collection("public_chat").where("realm", "==", "fcm_global").get());

  // Non-admin cannot modify economy_config; admin can
  await assertFails(
    aliceDb.collection("economy_config").doc("default").update({
      trainingCost: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    adminDb.collection("economy_config").doc("default").update({
      trainingCost: 300,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Catalog player seed: idempotent valid seed allowed; inflated or free-agent create rejected", async () => {
  await seedWorldAndUsers();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const validSeed = {
    realm: "fcm_global",
    clubId: "epl_che",
    clubNameFa: "چلسی",
    leagueCode: "epl",
    nameFa: "Cole Palmer",
    nameOriginal: "Cole Palmer",
    age: 23,
    nationalityFa: "بین‌المللی",
    primaryPosition: "MF",
    shirtNumber: 20,
    ovr: 85,
    pace: 82,
    shooting: 82,
    passing: 88,
    defending: 55,
    physical: 75,
    dribbling: 87,
    goalkeeping: 15,
    verificationStatus: "verified",
    injuryStatus: "healthy",
    injuryMatchesRemaining: 0,
    energy: 96,
    trainingGrowthUsed: 0,
    trainingGrowthCap: 5,
    contractYears: 3,
    contractExpiresAtMs: Date.now() + 42 * 86400000,
    freeAgent: false,
    retired: false,
    onTransferList: false,
    marketValueMin: 6300,
    marketValueMax: 12600,
    updatedAt: past,
  };

  await assertSucceeds(aliceDb.collection("players").doc("pl_epl_che_11").set(validSeed));
  // Cannot overwrite existing player via set
  await assertFails(aliceDb.collection("players").doc("pl_epl_che_11").set({ ...validSeed, ovr: 86 }));
  // Reject tampered OVR > 93
  await assertFails(aliceDb.collection("players").doc("pl_bad_ovr").set({ ...validSeed, ovr: 99 }));
  // Reject tampered freeAgent == true
  await assertFails(aliceDb.collection("players").doc("pl_bad_fa").set({ ...validSeed, freeAgent: true }));
  // Reject inflated market value > 60000
  await assertFails(aliceDb.collection("players").doc("pl_bad_val").set({ ...validSeed, marketValueMax: 999999 }));
});

test("Friendly requests, friend_request accept, club default lineup, transfer list pricing, and active 13-week schedule", async () => {
  await seedWorldAndUsers();
  const past = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();

  // Club owner sets default formation & lineup before any match exists
  await assertSucceeds(
    aliceDb.collection("clubs").doc("epl_ars").update({
      defaultFormation: "4-2-3-1",
      defaultTactic: "high_press",
      defaultLineupIds: ["pl_saka"],
      defaultBenchIds: [],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Player owner lists player for transfer with custom min/max price bounds
  await assertSucceeds(
    aliceDb.collection("players").doc("pl_saka").update({
      onTransferList: true,
      listedPrice: 12000,
      marketValueMin: 10000,
      marketValueMax: 15000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Friendly request: Alice sends -> Eve blocked -> Bob accepts
  await assertSucceeds(
    aliceDb.collection("friendly_requests").doc("fr_req_1").set({
      participantUids: [ALICE_UID, BOB_UID],
      fromClubId: "epl_ars",
      fromClubName: "آرسنال",
      fromOwnerUid: ALICE_UID,
      fromOwnerName: "مربی علی",
      toClubId: "epl_che",
      toClubName: "چلسی",
      toOwnerUid: BOB_UID,
      toOwnerName: "مربی بابک",
      offeredFee: 250,
      status: "pending",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(eveDb.collection("friendly_requests").doc("fr_req_1").get());
  await assertFails(
    eveDb.collection("friendly_requests").doc("fr_req_1").update({
      status: "accepted",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    bobDb.collection("friendly_requests").doc("fr_req_1").update({
      status: "accepted",
      matchId: "fr_m_1",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Social relations / friend_request completely locked down
  await assertFails(
    aliceDb.collection("social_relations").doc("rel_1").set({
      participantUids: [ALICE_UID, BOB_UID],
      actorUid: ALICE_UID,
      targetUid: BOB_UID,
      targetName: "مربی بابک",
      relationType: "friend_request",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(aliceDb.collection("social_relations").where("participantUids", "array-contains", ALICE_UID).get());

  // League fixture creation: blocked while inactive, allowed when active
  const fixturePayload = {
    realm: "fcm_global",
    seasonNumber: 1,
    leagueCode: "epl",
    matchType: "league",
    roundNumber: 1,
    homeClubId: "epl_ars",
    awayClubId: "epl_che",
    homeClubName: "آرسنال",
    awayClubName: "چلسی",
    homeOwnerUid: ALICE_UID,
    awayOwnerUid: BOB_UID,
    scheduledAtMs: Date.now() + 86400000,
    kickoffJalali: "۱۴۰۵/۰۹/۱۵",
    kickoffIrst: "۱۲:۰۰",
    status: "scheduled",
    updatedAt: past,
  };
  await assertFails(aliceDb.collection("matches").doc("lg_epl_r01_m1").set(fixturePayload));
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("leagues").doc("epl").update({ active: true });
  });
  await assertSucceeds(aliceDb.collection("matches").doc("lg_epl_r01_m1").set(fixturePayload));
  // Sync scheduled league match kickoff to exact weekday IRST hours; reject invalid hour
  await assertSucceeds(
    aliceDb.collection("matches").doc("lg_epl_r01_m1").update({
      kickoffIrst: "۱۷:۳۰",
      kickoffJalali: "۱۴۰۵/۰۹/۱۸",
      scheduledAtMs: Date.now() + 86400000,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("matches").doc("lg_epl_r01_m1").update({
      kickoffIrst: "۰۸:۰۰",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  // Outsider cannot start a future scheduled league match early
  await assertFails(
    eveDb.collection("matches").doc("lg_epl_r01_m1").update({
      status: "in_progress",
      computedAtMs: Date.now(),
      revealAtMs: Date.now() + 180000,
      homeScore: 1,
      awayScore: 0,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  // Once overdue (> kickoff + 180s), league member / signed-in user can complete the overdue league match
  const overdueLeagueMs = Date.now() - 200000;
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("matches").doc("lg_epl_r01_m1").update({
      scheduledAtMs: overdueLeagueMs,
    });
  });
  await assertSucceeds(
    eveDb.collection("matches").doc("lg_epl_r01_m1").update({
      status: "completed",
      computedAtMs: overdueLeagueMs,
      revealAtMs: overdueLeagueMs + 180000,
      homeScore: 2,
      awayScore: 1,
      reportSummary: "نتیجه خودکار لیگ",
      updatedAt: new Date(Date.now() - 50),
    })
  );
});

test("Dual currency, ledger entries, high-coin valuation/buyout, Free Agents, coaches, and 10 tactics / 5 strategies", async () => {
  await seedWorldAndUsers();
  const past = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();

  // Wallet dual-currency updates & coin/diamond ledger entries
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fcTokenBalance: 250000,
      diamondBalance: 120,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      diamondBalance: 2000, // exceeds +500 single-op cap
      updatedAt: new Date(Date.now() - 900),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ledger").doc("led_coin_1").set({
      uid: ALICE_UID,
      delta: -120000,
      balanceAfter: 130000,
      category: "transfer_buy",
      descriptionFa: "خرید بازیکن ستاره با FC Coin",
      jalaliDate: "۱۴۰۵/۰۹/۱۵",
      currencyType: "coin",
      entryType: "expense",
      createdAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ledger").doc("led_diamond_1").set({
      uid: ALICE_UID,
      delta: 15,
      balanceAfter: 135,
      category: "champion_reward",
      descriptionFa: "پاداش الماس قهرمانی",
      jalaliDate: "۱۴۰۵/۰۹/۱۵",
      currencyType: "diamond",
      entryType: "income",
      createdAt: past,
    })
  );

  // Verified Free Agent seed (clubId == '' & freeAgent == true & ovr <= 85) succeeds; ovr > 85 Free Agent seed fails
  const freeAgentPayload = {
    realm: "fcm_global",
    clubId: "",
    clubNameFa: "بازیکن آزاد",
    leagueCode: "free_agent",
    nameFa: "سروش رفیعی",
    nameOriginal: "Soroush Rafiei",
    age: 36,
    nationalityFa: "ایران",
    primaryPosition: "MF",
    detailedPosition: "CAM",
    shirtNumber: 0,
    ovr: 69,
    ovrExact: 69.2,
    pace: 62,
    shooting: 67,
    passing: 74,
    defending: 48,
    physical: 60,
    dribbling: 73,
    goalkeeping: 12,
    ballControl: 75.5,
    stamina: 62.0,
    tackling: 46.0,
    positioning: 71.0,
    reactions: 70.0,
    talentRating: 70,
    potentialOvr: 70,
    diamondPrice: 0,
    salaryTokens: 160,
    seasonProgressApplied: 1,
    verificationStatus: "verified",
    injuryStatus: "healthy",
    injuryMatchesRemaining: 0,
    energy: 95,
    trainingGrowthUsed: 0,
    trainingGrowthCap: 1,
    contractYears: 0,
    contractExpiresAtMs: 0,
    freeAgent: true,
    retired: false,
    onTransferList: false,
    marketValueMin: 900,
    marketValueMax: 1600,
    updatedAt: past,
  };
  await assertSucceeds(aliceDb.collection("players").doc("fa_soroush").set(freeAgentPayload));
  await assertFails(aliceDb.collection("players").doc("fa_bad_shirt").set({ ...freeAgentPayload, shirtNumber: 7 }));
  await assertFails(aliceDb.collection("players").doc("fa_too_high").set({ ...freeAgentPayload, ovr: 89 }));

  // Unowned club star player (Mbappe at Liverpool/unowned) can be bought directly by Alice; >500000 valuation rejected
  const starUnownedPayload = {
    ...freeAgentPayload,
    clubId: "epl_liv",
    clubNameFa: "لیورپول",
    leagueCode: "epl",
    nameFa: "کیلیان امباپه",
    nameOriginal: "Kylian Mbappe",
    age: 27,
    primaryPosition: "FW",
    detailedPosition: "ST",
    shirtNumber: 9,
    ovr: 91,
    diamondPrice: 120,
    freeAgent: false,
    contractYears: 3,
    contractExpiresAtMs: Date.now() + 90 * 86400000,
    marketValueMin: 140000,
    marketValueMax: 210000,
  };
  await assertSucceeds(aliceDb.collection("players").doc("pl_star_mbappe").set(starUnownedPayload));
  await assertFails(aliceDb.collection("players").doc("pl_too_rich").set({ ...starUnownedPayload, marketValueMax: 600000 }));

  // Direct purchase of unowned-club star into Alice's owned club succeeds; Eve (no club) cannot steal into unowned club
  await assertSucceeds(
    aliceDb.collection("players").doc("pl_star_mbappe").update({
      clubId: "epl_ars",
      clubNameFa: "آرسنال",
      leagueCode: "epl",
      freeAgent: false,
      onTransferList: false,
      resaleLockedWindow: "S1_W1",
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertFails(
    eveDb.collection("players").doc("pl_star_mbappe").update({
      clubId: "epl_liv",
      clubNameFa: "لیورپول",
      freeAgent: false,
      onTransferList: false,
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // Coach create, active toggle, and dismissal (delete)
  await assertSucceeds(
    aliceDb.collection("coaches").doc("coach_arash").set({
      ownerUid: ALICE_UID,
      clubId: "epl_ars",
      catalogCoachId: "coach_01",
      nameFa: "آرش نیک‌پی",
      nationalityType: "iranian",
      qualityTier: "low",
      ovr: 52,
      specialty: "offensive",
      priceCoin: 8000,
      priceDiamond: 0,
      assistant: false,
      active: true,
      createdAt: past,
    })
  );
  await assertSucceeds(aliceDb.collection("coaches").doc("coach_arash").update({ active: false }));
  await assertSucceeds(aliceDb.collection("coaches").doc("coach_arash").delete());

  // Decimal training log with programKey/coachId/clubLevel
  await assertSucceeds(
    aliceDb.collection("training_logs").doc("tlog_1").set({
      ownerUid: ALICE_UID,
      clubId: "epl_ars",
      playerId: "pl_saka",
      playerName: "بوکایو ساکا",
      attributeTrained: "shooting",
      delta: 0.42,
      costTokens: 450,
      programKey: "tactical_vision",
      coachId: "coach_06",
      clubLevel: 3,
      jalaliDate: "۱۴۰۵/۰۹/۱۵",
      createdAt: past,
    })
  );

  // Club trainingClubLevel 1..5, 10 tactics, 5 strategies, activeCoachId
  await assertSucceeds(
    aliceDb.collection("clubs").doc("epl_ars").update({
      trainingClubLevel: 5,
      activeCoachId: "coach_11",
      ownedCoachIds: ["coach_01", "coach_11"],
      defaultFormation: "4-1-4-1",
      defaultTactic: "through_middle",
      defaultStrategy: "ultra_attacking",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("clubs").doc("epl_ars").update({
      trainingClubLevel: 6,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Match tactic & strategy update using new 10 tactics and 5 strategies
  await assertSucceeds(
    aliceDb.collection("matches").doc("fr_new_tactic").set({
      realm: "fcm_global",
      seasonNumber: 1,
      leagueCode: "epl",
      matchType: "friendly",
      roundNumber: 1,
      homeClubId: "epl_ars",
      awayClubId: "epl_che",
      homeClubName: "آرسنال",
      awayClubName: "چلسی",
      homeOwnerUid: ALICE_UID,
      awayOwnerUid: BOB_UID,
      scheduledAtMs: Date.now() + 600000,
      kickoffJalali: "۱۴۰۵/۰۹/۱۵",
      kickoffIrst: "۱۳:۰۰",
      status: "scheduled",
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("matches").doc("fr_new_tactic").update({
      homeFormation: "4-1-4-1",
      homeTactic: "through_middle",
      homeStrategy: "ultra_attacking",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("Persian username & publicId reservations, compressed JPEG Data URI avatars, privacy, news, and payouts/awards", async () => {
  await seedWorldAndUsers();
  const past = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Public IDs: get non-existent allowed, valid CL-XXXXXX create allowed, hijack/invalid rejected
  await assertSucceeds(aliceDb.collection("public_ids").doc("CL-246810").get());
  await assertSucceeds(
    aliceDb.collection("public_ids").doc("CL-246810").set({
      uid: ALICE_UID,
      publicId: "CL-246810",
      createdAt: past,
    })
  );
  await assertFails(
    bobDb.collection("public_ids").doc("CL-246810").set({
      uid: BOB_UID,
      publicId: "CL-246810",
      createdAt: past,
    })
  );
  await assertFails(
    bobDb.collection("public_ids").doc("INVALID-1").set({
      uid: BOB_UID,
      publicId: "INVALID-1",
      createdAt: past,
    })
  );

  // Usernames reservation: create/update/delete scoped to owner
  const unameDocId = "un_0123456789abcdef01234567";
  await assertSucceeds(aliceDb.collection("usernames").doc(unameDocId).get());
  await assertSucceeds(
    aliceDb.collection("usernames").doc(unameDocId).set({
      uid: ALICE_UID,
      normalizedKey: "مربیعلی",
      displayName: "مربی علی",
      updatedAt: past,
    })
  );
  await assertFails(bobDb.collection("usernames").doc(unameDocId).delete());
  await assertSucceeds(aliceDb.collection("usernames").doc(unameDocId).delete());

  // Compressed JPEG Data URI avatar & privacy toggles + non-PII guard on coaches_public
  const validDataUri = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQEASABIAAD/";
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      avatarUrl: validDataUri,
      privacyShowClubStats: false,
      privacyAllowFriendRequests: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      avatarUrl: "data:image/png;base64,iVBORw0KGgo=",
      updatedAt: new Date(Date.now() - 900),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      avatarUrl: "data:image/jpeg;base64," + "A".repeat(33000),
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertSucceeds(
    aliceDb.collection("coaches_public").doc(ALICE_UID).set({
      realm: "fcm_global",
      uid: ALICE_UID,
      displayName: "مربی علی",
      normalizedUsername: "مربیعلی",
      publicId: "CL-246810",
      joinedJalali: "۱۴۰۵/۰۹/۱۵",
      privacyShowClubStats: false,
      privacyAllowFriendRequests: false,
      avatarUrl: validDataUri,
      clubId: "epl_ars",
      clubNameFa: "آرسنال",
      leagueCode: "epl",
      careerMatches: 0,
      careerWins: 0,
      careerDraws: 0,
      careerLosses: 0,
      careerTitles: 0,
      globalRankScore: 0,
      lookingForClub: false,
      updatedAt: past,
    })
  );
  await assertFails(
    bobDb.collection("coaches_public").doc(BOB_UID).set({
      realm: "fcm_global",
      uid: BOB_UID,
      displayName: "مربی بابک",
      privateEmail: "bob@gmail.com",
      careerMatches: 0,
      careerWins: 0,
      careerDraws: 0,
      careerLosses: 0,
      careerTitles: 0,
      globalRankScore: 0,
      lookingForClub: true,
      updatedAt: past,
    })
  );

  // Zero-price transfer list rejected; valid diamond listing allowed
  await assertFails(
    aliceDb.collection("players").doc("pl_saka").update({
      onTransferList: true,
      listedCurrencyType: "coin",
      listedPrice: 0,
      updatedAt: new Date(Date.now() - 700),
    })
  );
  await assertSucceeds(
    aliceDb.collection("players").doc("pl_saka").update({
      onTransferList: true,
      listedCurrencyType: "diamond",
      listedDiamondPrice: 60,
      listedPrice: 8000,
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // Automated champion news allowed; legacy real_football news rejected
  await assertSucceeds(
    aliceDb.collection("news").doc("nw_ch_s1_epl").set({
      realm: "fcm_global",
      newsType: "champion",
      importance: "important",
      eventKey: "nw_ch_s1_epl",
      leagueCode: "epl",
      clubId: "epl_ars",
      titleFa: "قهرمان لیگ برتر انگلیس: آرسنال",
      body: "قهرمان: آرسنال",
      sourceName: "کمیته مسابقات کلاب لیگ",
      publishedJalali: "۱۴۰۵/۰۹/۱۵",
      publishedAtMs: Date.now(),
      likesCount: 0,
      authorUid: ALICE_UID,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    aliceDb.collection("news").doc("nw_real_fake").set({
      realm: "fcm_global",
      newsType: "real_football",
      titleFa: "خبر بیرونی",
      body: "متن خبر بیرونی",
      sourceName: "RSS",
      publishedJalali: "۱۴۰۵/۰۹/۱۵",
      publishedAtMs: Date.now(),
      likesCount: 0,
      authorUid: ALICE_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Match payouts (coins only, 0 diamonds) and season awards idempotency records
  await assertSucceeds(aliceDb.collection("match_payouts").doc(`m1_${ALICE_UID}`).get());
  await assertSucceeds(
    aliceDb.collection("match_payouts").doc(`m1_${ALICE_UID}`).set({
      matchId: "m1",
      uid: ALICE_UID,
      leagueCode: "epl",
      coinsPaid: 5000,
      diamondsPaid: 0,
      createdAt: past,
    })
  );
  await assertFails(
    aliceDb.collection("match_payouts").doc(`m2_${ALICE_UID}`).set({
      matchId: "m2",
      uid: ALICE_UID,
      leagueCode: "epl",
      coinsPaid: 5000,
      diamondsPaid: 1,
      createdAt: past,
    })
  );
  await assertSucceeds(aliceDb.collection("season_awards").doc(`s1_epl_champion_${ALICE_UID}`).get());
  await assertSucceeds(
    aliceDb.collection("season_awards").doc(`s1_epl_champion_${ALICE_UID}`).set({
      uid: ALICE_UID,
      seasonNumber: 1,
      leagueCode: "epl",
      awardRole: "champion",
      coinsPaid: 100000,
      diamondsPaid: 40,
      createdAt: past,
    })
  );
  await assertFails(bobDb.collection("season_awards").doc(`s1_epl_champion_${ALICE_UID}`).get());

  // News comments & social_relations completely blocked
  await assertFails(aliceDb.collection("news").doc("nw_ch_s1_epl").collection("comments").get());
  await assertFails(
    aliceDb.collection("news").doc("nw_ch_s1_epl").collection("comments").doc("c1").set({
      newsId: "nw_ch_s1_epl",
      authorUid: ALICE_UID,
      authorName: "مربی علی",
      body: "نظر مسدود",
      jalaliDate: "۱۴۰۵/۰۹/۱۵",
      createdAt: past,
    })
  );
  await assertFails(aliceDb.collection("social_relations").doc(`${ALICE_UID}__${BOB_UID}`).get());
});

test("Player jersey numbers: club owner only, 1..99 range, atomic batch swap, and free agents unnumbered", async () => {
  await seedWorldAndUsers();
  const past = new Date(Date.now() - 4000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("players").doc("pl_odegaard").set({
      realm: "fcm_global",
      clubId: "epl_ars",
      clubNameFa: "آرسنال",
      leagueCode: "epl",
      nameFa: "مارتین اودگارد",
      nameOriginal: "Martin Odegaard",
      age: 26,
      nationalityFa: "نروژ",
      primaryPosition: "MF",
      detailedPosition: "CAM",
      shirtNumber: 8,
      ovr: 89,
      pace: 78,
      shooting: 82,
      passing: 90,
      defending: 65,
      physical: 72,
      dribbling: 88,
      goalkeeping: 12,
      verificationStatus: "verified",
      injuryStatus: "healthy",
      injuryMatchesRemaining: 0,
      energy: 95,
      trainingGrowthUsed: 0,
      trainingGrowthCap: 5,
      contractYears: 3,
      contractExpiresAtMs: Date.now() + 90 * 86400000,
      freeAgent: false,
      retired: false,
      onTransferList: false,
      marketValueMin: 9000,
      marketValueMax: 18000,
      updatedAt: past,
    });
  });

  // Club owner can atomically swap two players' numbers within 1..99
  const batch = aliceDb.batch();
  batch.update(aliceDb.collection("players").doc("pl_saka"), {
    shirtNumber: 8,
    updatedAt: new Date(Date.now() - 500),
  });
  batch.update(aliceDb.collection("players").doc("pl_odegaard"), {
    shirtNumber: 21,
    updatedAt: new Date(Date.now() - 500),
  });
  await assertSucceeds(batch.commit());

  // Out-of-range shirt numbers (0, 100) rejected for club players
  await assertFails(
    aliceDb.collection("players").doc("pl_saka").update({
      shirtNumber: 0,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    aliceDb.collection("players").doc("pl_saka").update({
      shirtNumber: 100,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Non-owners cannot edit shirt numbers of another club's players
  await assertFails(
    bobDb.collection("players").doc("pl_saka").update({
      shirtNumber: 9,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    eveDb.collection("players").doc("pl_odegaard").update({
      shirtNumber: 10,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Free agents cannot carry a shirt number (1..99 rejected on release)
  await assertFails(
    aliceDb.collection("players").doc("pl_saka").update({
      clubId: "",
      clubNameFa: "بازیکن آزاد",
      leagueCode: "",
      freeAgent: true,
      shirtNumber: 8,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    aliceDb.collection("players").doc("pl_saka").update({
      clubId: "",
      clubNameFa: "بازیکن آزاد",
      leagueCode: "",
      freeAgent: true,
      shirtNumber: 0,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Persian username change syncs /users/{uid}, /coaches_public/{uid}, /usernames/{id}, and owned /clubs/{clubId}.ownerName", async () => {
  await seedWorldAndUsers();
  const past = new Date(Date.now() - 3000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const newUnameDocId = "un_aabbccddeeff001122334455";

  await assertSucceeds(
    aliceDb.collection("usernames").doc(newUnameDocId).set({
      uid: ALICE_UID,
      normalizedKey: "علی",
      displayName: "علی",
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "علی",
      normalizedUsername: "علی",
      needsPersianName: false,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("coaches_public").doc(ALICE_UID).set({
      realm: "fcm_global",
      uid: ALICE_UID,
      displayName: "علی",
      normalizedUsername: "علی",
      publicId: "CL-246810",
      joinedJalali: "۱۴۰۵/۰۹/۱۵",
      privacyShowClubStats: true,
      privacyAllowFriendRequests: true,
      clubId: "epl_ars",
      clubNameFa: "آرسنال",
      leagueCode: "epl",
      careerMatches: 0,
      careerWins: 0,
      careerDraws: 0,
      careerLosses: 0,
      careerTitles: 0,
      globalRankScore: 0,
      lookingForClub: false,
      updatedAt: past,
    })
  );
  // Club owner Alice updates her club's ownerName alongside her Persian username change
  await assertSucceeds(
    aliceDb.collection("clubs").doc("epl_ars").update({
      ownerName: "علی",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Non-owner Bob cannot overwrite Alice's club ownerName
  await assertFails(
    bobDb.collection("clubs").doc("epl_ars").update({
      ownerName: "جعلی",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("Admin email privileges, Reims protection, announcements, custom free agents, gifting & user ban enforcement", async () => {
  await seedWorldAndUsers();
  const past = new Date(Date.now() - 3000);
  const parhamUid = "parham_admin_uid";
  const parhamDb = testEnv.authenticatedContext(parhamUid, {
    email: "sepahian.parham@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();

  // Admin creates profile with infinite coin/diamond backing & claims protected l1_rei; Eve cannot claim l1_rei
  await assertSucceeds(
    parhamDb.collection("users").doc(parhamUid).set({
      ...baseUserPayload(parhamUid, "پرهام", past),
      privateEmail: "sepahian.parham@gmail.com",
      fcTokenBalance: 999999999,
      diamondBalance: 999999,
    })
  );
  await assertFails(
    eveDb.collection("clubs").doc("l1_rei").update({
      ownerUid: EVE_UID,
      ownerName: "کاربر ثالث",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    parhamDb.collection("clubs").doc("l1_rei").update({
      ownerUid: parhamUid,
      ownerName: "پرهام",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin can list all users; non-admin cannot
  await assertSucceeds(parhamDb.collection("users").get());
  await assertFails(aliceDb.collection("users").get());

  // Announcements: admin only create & delete; non-admin fails
  await assertFails(
    aliceDb.collection("news").doc("nw_ann_fake").set({
      realm: "fcm_global",
      newsType: "announcement",
      importance: "important",
      eventKey: "nw_ann_fake",
      titleFa: "اطلاعیه جعلی",
      body: "متن جعلی",
      sourceName: "اطلاعیه رسمی کلاب لیگ",
      publishedJalali: "۱۴۰۵/۰۹/۱۹",
      publishedAtMs: Date.now(),
      likesCount: 0,
      authorUid: ALICE_UID,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    parhamDb.collection("news").doc("nw_ann_real").set({
      realm: "fcm_global",
      newsType: "announcement",
      importance: "important",
      eventKey: "nw_ann_real",
      titleFa: "بروزرسانی رسمی مسابقات",
      body: "مسابقات دوستانه امشب ساعت ۱۹ برگزار می‌شود.",
      sourceName: "اطلاعیه رسمی کلاب لیگ",
      publishedJalali: "۱۴۰۵/۰۹/۱۹",
      publishedAtMs: Date.now(),
      likesCount: 0,
      authorUid: parhamUid,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(aliceDb.collection("news").doc("nw_ann_real").delete());
  await assertSucceeds(parhamDb.collection("news").doc("nw_ann_real").delete());

  // Custom free agent with preferredFootFa & createdByAdmin: admin create + delete; non-admin fails
  const customFa = {
    realm: "fcm_global",
    clubId: "",
    clubNameFa: "بازیکن آزاد",
    leagueCode: "free_agent",
    nameFa: "تست سفارشی",
    nameOriginal: "Custom Star",
    age: 22,
    nationalityFa: "ایران",
    primaryPosition: "FW",
    detailedPosition: "ST",
    preferredFootFa: "چپ",
    shirtNumber: 0,
    ovr: 92,
    pace: 90,
    shooting: 94,
    passing: 82,
    defending: 40,
    physical: 84,
    dribbling: 91,
    goalkeeping: 12,
    verificationStatus: "verified",
    injuryStatus: "healthy",
    injuryMatchesRemaining: 0,
    energy: 100,
    trainingGrowthUsed: 0,
    trainingGrowthCap: 5,
    contractYears: 0,
    contractExpiresAtMs: 0,
    freeAgent: true,
    createdByAdmin: true,
    retired: false,
    onTransferList: false,
    marketValueMin: 50000,
    marketValueMax: 72500,
    diamondPrice: 25,
    updatedAt: past,
  };
  await assertFails(aliceDb.collection("players").doc("fa_fake_adm").set(customFa));
  await assertSucceeds(parhamDb.collection("players").doc("fa_real_adm").set(customFa));
  await assertFails(aliceDb.collection("players").doc("fa_real_adm").delete());
  await assertSucceeds(parhamDb.collection("players").doc("fa_real_adm").delete());

  // Admin currency gift to Alice (users + ledger)
  await assertSucceeds(
    parhamDb.collection("users").doc(ALICE_UID).update({
      fcTokenBalance: 60000,
      diamondBalance: 50,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    parhamDb.collection("users").doc(ALICE_UID).collection("ledger").doc("led_adm_gift").set({
      uid: ALICE_UID,
      delta: 50000,
      balanceAfter: 60000,
      category: "admin_gift",
      descriptionFa: "هدیه رسمی کلاب لیگ",
      jalaliDate: "۱۴۰۵/۰۹/۱۹",
      currencyType: "coin",
      entryType: "income",
      createdAt: past,
    })
  );

  // Ban & Unban enforcement: Alice cannot ban herself or unban herself; banned Alice blocked on writes
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      banned: true,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    parhamDb.collection("users").doc(ALICE_UID).update({
      banned: true,
      bannedReason: "نقض قوانین",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  // Banned Alice can still get her own user doc (to read ban reason) but cannot write anything
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      banned: false,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("players").doc("pl_saka").update({
      energy: 99,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("friendly_requests").doc("fr_banned").set({
      participantUids: [ALICE_UID, BOB_UID],
      fromClubId: "epl_ars",
      fromClubName: "آرسنال",
      fromOwnerUid: ALICE_UID,
      fromOwnerName: "مربی علی",
      toClubId: "epl_che",
      toClubName: "چلسی",
      toOwnerUid: BOB_UID,
      toOwnerName: "مربی بابک",
      offeredFee: 250,
      status: "pending",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    parhamDb.collection("users").doc(ALICE_UID).update({
      banned: false,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(
    aliceDb.collection("players").doc("pl_saka").update({
      energy: 99,
      updatedAt: new Date(Date.now() - 50),
    })
  );
});

test("App maintenance mode, league draw/finish metadata, Super Cup knockout matches & 200k champion award", async () => {
  await seedWorldAndUsers();
  const past = new Date(Date.now() - 5000);
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const parhamUid = "parham_admin_uid";
  const parhamDb = testEnv.authenticatedContext(parhamUid, {
    email: "sepahian.parham@gmail.com",
    email_verified: true,
  }).firestore();

  // Unauthenticated get on /app_status/maintenance succeeds; non-admin write fails; admin write succeeds
  await assertSucceeds(unauthDb.collection("app_status").doc("maintenance").get());
  const maintPayload = {
    maintenanceEnabled: true,
    minRequiredVersionCode: 6,
    messageFa: "نسخه جدید کلاب لیگ در مایکت منتشر شد.",
    updateUrl: "https://myket.ir",
    updatedByUid: parhamUid,
    updatedAt: past,
  };
  await assertFails(aliceDb.collection("app_status").doc("maintenance").set({ ...maintPayload, updatedByUid: ALICE_UID }));
  await assertSucceeds(parhamDb.collection("app_status").doc("maintenance").set(maintPayload));
  await assertSucceeds(unauthDb.collection("app_status").doc("maintenance").get());

  // League draw countdown & seasonFinished metadata
  await assertSucceeds(
    aliceDb.collection("leagues").doc("epl").update({
      active: true,
      realUsersCount: 11,
      drawStartedAtMs: Date.now() - 10000,
      drawRevealAtMs: Date.now() + 290000,
      seasonFinished: false,
      currentSeasonNumber: 1,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Super Cup knockout creation (Swiss & QF with penalty scores) and 10k win payout + 200k award
  await assertSucceeds(
    aliceDb.collection("matches").doc("sc_s1_qf_1").set({
      realm: "fcm_global",
      seasonNumber: 1,
      leagueCode: "supercup",
      matchType: "knockout",
      cupStage: "qf",
      roundNumber: 8,
      homeClubId: "epl_ars",
      awayClubId: "epl_che",
      homeClubName: "آرسنال",
      awayClubName: "چلسی",
      homeOwnerUid: ALICE_UID,
      awayOwnerUid: BOB_UID,
      scheduledAtMs: Date.now() - 200000,
      kickoffJalali: "۱۴۰۵/۰۹/۲۰",
      kickoffIrst: "۲۲:۰۰",
      status: "scheduled",
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("matches").doc("sc_s1_qf_1").update({
      status: "in_progress",
      computedAtMs: Date.now() - 200000,
      revealAtMs: Date.now() - 5000,
      homeScore: 1,
      awayScore: 1,
      penaltyHomeScore: 5,
      penaltyAwayScore: 4,
      reportSummary: "برتری در ضربات پنالتی",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    aliceDb.collection("matches").doc("sc_s1_qf_1").update({
      status: "completed",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(
    aliceDb.collection("match_payouts").doc(`sc_s1_qf_1_${ALICE_UID}`).set({
      matchId: "sc_s1_qf_1",
      uid: ALICE_UID,
      leagueCode: "supercup",
      coinsPaid: 10000,
      diamondsPaid: 0,
      createdAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("season_awards").doc(`s1_supercup_champion_${ALICE_UID}`).set({
      uid: ALICE_UID,
      seasonNumber: 1,
      leagueCode: "supercup",
      awardRole: "champion",
      coinsPaid: 200000,
      diamondsPaid: 50,
      createdAt: past,
    })
  );
});

