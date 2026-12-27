const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_001";
const BOB_UID = "bob_user_002";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any user data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("focus_sessions").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("app_rules").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("neet_chapters").get()
  );
});

test("UserProfile create, partial update, shadow field & cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Aarav Sharma",
      dailyScreenLimitMinutes: 120,
      dailyFocusTargetMinutes: 240,
      neetTargetScore: 680,
      neetExamDateIso: "2027-05-03",
      defaultCooldownSeconds: 30,
      currentStreakDays: 0,
      bestStreakDays: 0,
      lastFocusDateIso: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial settings update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyScreenLimitMinutes: 90,
      dailyFocusTargetMinutes: 300,
      updatedAt: pastDate(1000),
    })
  );

  // Shadow field injection fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );
});

test("FocusSession create, completion transition, and terminal state locking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(10000);
  const sessionRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("focus_sessions")
    .doc("session_001");

  await assertSucceeds(
    sessionRef.set({
      userId: ALICE_UID,
      taskTitle: "Electrostatics NCERT Numericals",
      presetType: "FOCUS_50",
      subjectTag: "PHYSICS",
      plannedMinutes: 50,
      actualMinutes: 0,
      breakMinutes: 10,
      interruptionsCount: 0,
      status: "ACTIVE",
      dateIso: "2026-12-08",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Active -> Completed transition succeeds
  await assertSucceeds(
    sessionRef.update({
      status: "COMPLETED",
      actualMinutes: 50,
      interruptionsCount: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state locking: cannot modify after COMPLETED
  await assertFails(
    sessionRef.update({
      actualMinutes: 99,
      updatedAt: pastDate(500),
    })
  );

  // Reject extra @DocumentId 'id' field in payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("focus_sessions")
      .doc("session_002")
      .set({
        id: "session_002",
        userId: ALICE_UID,
        taskTitle: "Bad payload",
        presetType: "POMODORO_25",
        subjectTag: "BIOLOGY",
        plannedMinutes: 25,
        actualMinutes: 0,
        breakMinutes: 5,
        interruptionsCount: 0,
        status: "ACTIVE",
        dateIso: "2026-12-08",
        createdAt: now,
        updatedAt: now,
      })
  );

  // Cross-user list denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("focus_sessions").get()
  );
  // Owner list succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("focus_sessions").get()
  );
});

test("FocusSession 4-subject classification, pause/resume checkpoints, and chapter fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastDate(20000);
  const startMs = Date.now() - 3600_000;
  const botanyRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("focus_sessions")
    .doc("session_botany_01");

  await assertSucceeds(
    botanyRef.set({
      userId: ALICE_UID,
      taskTitle: "Botany: Molecular Basis of Inheritance",
      presetType: "FOCUS_50",
      subjectTag: "BOTANY",
      chapterId: "bot_12_genetics",
      chapterName: "Molecular Basis of Inheritance",
      plannedMinutes: 50,
      actualMinutes: 0,
      breakMinutes: 10,
      interruptionsCount: 0,
      startedAtMillis: startMs,
      endedAtMillis: 0,
      activeDurationSeconds: 0,
      pauseDurationSeconds: 0,
      status: "ACTIVE",
      dateIso: "2026-12-10",
      createdAt: now,
      updatedAt: now,
    })
  );

  // ACTIVE -> PAUSED checkpoint succeeds
  await assertSucceeds(
    botanyRef.update({
      status: "PAUSED",
      activeDurationSeconds: 1800,
      pauseDurationSeconds: 0,
      actualMinutes: 30,
      updatedAt: pastDate(10000),
    })
  );

  // PAUSED -> ACTIVE resume checkpoint succeeds
  await assertSucceeds(
    botanyRef.update({
      status: "ACTIVE",
      activeDurationSeconds: 1800,
      pauseDurationSeconds: 300,
      actualMinutes: 30,
      updatedAt: pastDate(5000),
    })
  );

  // ACTIVE -> COMPLETED with exact active & pause durations succeeds
  await assertSucceeds(
    botanyRef.update({
      status: "COMPLETED",
      activeDurationSeconds: 3000,
      pauseDurationSeconds: 300,
      actualMinutes: 50,
      endedAtMillis: startMs + 3300_000,
      interruptionsCount: 0,
      updatedAt: pastDate(1000),
    })
  );

  // Terminal immutability: cannot mutate after COMPLETED
  await assertFails(
    botanyRef.update({
      activeDurationSeconds: 3600,
      updatedAt: pastDate(500),
    })
  );

  // ZOOLOGY subject creation succeeds
  const zooRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("focus_sessions")
    .doc("session_zoology_01");
  await assertSucceeds(
    zooRef.set({
      userId: ALICE_UID,
      taskTitle: "Zoology: Human Physiology",
      presetType: "POMODORO_25",
      subjectTag: "ZOOLOGY",
      chapterId: "zoo_11_neural",
      chapterName: "Neural Control and Coordination",
      plannedMinutes: 25,
      actualMinutes: 25,
      breakMinutes: 5,
      interruptionsCount: 0,
      startedAtMillis: startMs,
      endedAtMillis: startMs + 1500_000,
      activeDurationSeconds: 1500,
      pauseDurationSeconds: 0,
      status: "COMPLETED",
      dateIso: "2026-12-10",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invalid subjectTag is rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("focus_sessions")
      .doc("session_bad_subject")
      .set({
        userId: ALICE_UID,
        taskTitle: "Invalid Subject",
        presetType: "FOCUS_50",
        subjectTag: "HISTORY",
        plannedMinutes: 50,
        actualMinutes: 0,
        breakMinutes: 10,
        interruptionsCount: 0,
        status: "ACTIVE",
        dateIso: "2026-12-10",
        createdAt: now,
        updatedAt: now,
      })
  );

  // Partial completion (20m of 25m target) transitions ACTIVE -> COMPLETED_EARLY and locks terminal state
  const earlyRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("focus_sessions")
    .doc("session_early_01");
  await assertSucceeds(
    earlyRef.set({
      userId: ALICE_UID,
      taskTitle: "Botany: Photosynthesis",
      presetType: "POMODORO_25",
      subjectTag: "BOTANY",
      chapterId: "bot_11_photo",
      chapterName: "Photosynthesis in Higher Plants",
      plannedMinutes: 25,
      actualMinutes: 0,
      breakMinutes: 5,
      interruptionsCount: 0,
      startedAtMillis: startMs,
      endedAtMillis: 0,
      activeDurationSeconds: 0,
      pauseDurationSeconds: 0,
      completedEarly: false,
      pauseResumeIntervalsJson: "[]",
      needsRecovery: false,
      status: "ACTIVE",
      dateIso: "2026-12-11",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    earlyRef.update({
      status: "COMPLETED_EARLY",
      actualMinutes: 20,
      activeDurationSeconds: 1200,
      pauseDurationSeconds: 300,
      endedAtMillis: startMs + 1500_000,
      interruptionsCount: 0,
      completedEarly: true,
      pauseResumeIntervalsJson: '[{"p":1000,"r":2000,"pe":100,"re":1100}]',
      needsRecovery: false,
      updatedAt: pastDate(1000),
    })
  );
  // Terminal immutability after COMPLETED_EARLY
  await assertFails(
    earlyRef.update({
      actualMinutes: 25,
      updatedAt: pastDate(500),
    })
  );

  // Reboot recovery saves INTERRUPTED with needsRecovery = true and locks terminal state
  const interruptedRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("focus_sessions")
    .doc("session_interrupted_01");
  await assertSucceeds(
    interruptedRef.set({
      userId: ALICE_UID,
      taskTitle: "Chemistry: Equilibrium",
      presetType: "FOCUS_50",
      subjectTag: "CHEMISTRY",
      chapterId: "",
      chapterName: "",
      plannedMinutes: 50,
      actualMinutes: 12,
      breakMinutes: 10,
      interruptionsCount: 0,
      startedAtMillis: startMs,
      endedAtMillis: startMs + 720_000,
      activeDurationSeconds: 720,
      pauseDurationSeconds: 0,
      completedEarly: false,
      pauseResumeIntervalsJson: "[]",
      needsRecovery: true,
      status: "INTERRUPTED",
      dateIso: "2026-12-11",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    interruptedRef.update({
      status: "COMPLETED",
      updatedAt: pastDate(500),
    })
  );
});

test("AppBlockRule and BlockEventLog CRUD and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastDate(10000);
  const ruleRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("app_rules")
    .doc("com_instagram_android");

  await assertSucceeds(
    ruleRef.set({
      userId: ALICE_UID,
      packageName: "com.instagram.android",
      appLabel: "Instagram",
      blocked: true,
      strictMode: true,
      studySessionBlock: true,
      dailyLimitMinutes: 20,
      cooldownSeconds: 45,
      tempBlockUntilMillis: 0,
      scheduleEnabled: true,
      scheduleStartMinute: 360,
      scheduleEndMinute: 1320,
      scheduleDaysCsv: "1,2,3,4,5,6,7",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    ruleRef.update({
      dailyLimitMinutes: 15,
      updatedAt: pastDate(1000),
    })
  );

  // Immutable packageName cannot be changed
  await assertFails(
    ruleRef.update({
      packageName: "com.other.app",
      updatedAt: pastDate(1000),
    })
  );

  const eventRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("block_events")
    .doc("evt_001");

  await assertSucceeds(
    eventRef.set({
      userId: ALICE_UID,
      eventType: "OVERRIDE_USED",
      packageName: "com.instagram.android",
      appLabel: "Instagram",
      reason: "Urgent study group notice",
      durationMinutes: 5,
      createdAt: now,
    })
  );

  // Audit log events are immutable
  await assertFails(
    eventRef.update({
      reason: "Edited history",
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("block_events")
      .doc("evt_future")
      .set({
        userId: ALICE_UID,
        eventType: "BLOCK_TRIGGERED",
        packageName: "com.instagram.android",
        appLabel: "Instagram",
        reason: "",
        durationMinutes: 0,
        createdAt: new Date(Date.now() + 60000),
      })
  );
});

test("NEET Chapters, Mock Tests, and Manual Usage Logs validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastDate(10000);

  const chapRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("neet_chapters")
    .doc("bio_human_physiology");

  await assertSucceeds(
    chapRef.set({
      userId: ALICE_UID,
      subject: "BIOLOGY",
      unitName: "Human Physiology",
      chapterName: "Neural Control and Coordination",
      status: "IN_PROGRESS",
      revisionCount: 1,
      confidenceLevel: 4,
      studyMinutes: 90,
      notes: "Focus on synapse transmission & ear diagram",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    chapRef.update({
      status: "MASTERED",
      revisionCount: 3,
      confidenceLevel: 5,
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("neet_tests")
      .doc("test_001")
      .set({
        userId: ALICE_UID,
        testName: "Full Syllabus Mock #1",
        physicsScore: 155,
        chemistryScore: 160,
        biologyScore: 345,
        totalScore: 660,
        accuracyPercent: 92,
        dateIso: "2026-12-08",
        reflection: "Review optics sign convention",
        createdAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("manual_usage_logs")
      .doc("manual_001")
      .set({
        userId: ALICE_UID,
        appLabel: "YouTube",
        minutesSpent: 45,
        dateIso: "2026-12-08",
        note: "Watched physics lecture + 15m shorts",
        createdAt: now,
      })
  );

  // Out of bounds NEET score rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("neet_tests")
      .doc("test_bad")
      .set({
        userId: ALICE_UID,
        testName: "Invalid",
        physicsScore: 250,
        chemistryScore: 160,
        biologyScore: 345,
        totalScore: 755,
        accuracyPercent: 100,
        dateIso: "2026-12-08",
        reflection: "",
        createdAt: now,
      })
  );
});

test("Official NEET UG 2026 syllabus_progress CRUD, validation, and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = pastDate(10000);

  const ref = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("syllabus_progress")
    .doc("chem_12_org_u17");

  // Unauthenticated read denied
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("syllabus_progress")
      .get()
  );

  // Create valid official syllabus progress doc
  await assertSucceeds(
    ref.set({
      userId: ALICE_UID,
      chapterId: "chem_12_org_u17",
      classLevel: 12,
      subject: "CHEMISTRY",
      chemistryBranch: "ORGANIC",
      officialUnit: "UNIT 17: ORGANIC COMPOUNDS CONTAINING OXYGEN",
      chapterName: "Organic Compounds Containing Oxygen",
      status: "UNEXPOSED",
      completedTopicIds: [],
      totalTopicCount: 3,
      revisionCount: 0,
      notes: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update: mark topic complete & transition to EXPOSED
  await assertSucceeds(
    ref.update({
      status: "EXPOSED",
      completedTopicIds: ["chem_12_org_u17_t01"],
      revisionCount: 1,
      notes: "Completed Alcohols, Phenols and Ethers",
      updatedAt: pastDate(1000),
    })
  );

  // Bulk/full transition to MASTERED
  await assertSucceeds(
    ref.update({
      status: "MASTERED",
      completedTopicIds: [
        "chem_12_org_u17_t01",
        "chem_12_org_u17_t02",
        "chem_12_org_u17_t03",
      ],
      updatedAt: pastDate(500),
    })
  );

  // Reject invalid status value
  await assertFails(
    ref.update({
      status: "COMPLETED",
      updatedAt: pastDate(200),
    })
  );

  // Reject mutating immutable subject or classLevel
  await assertFails(
    ref.update({
      classLevel: 11,
      updatedAt: pastDate(200),
    })
  );

  // Reject mismatched chapterId vs doc ID
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("syllabus_progress")
      .doc("phy_11_u01")
      .set({
        userId: ALICE_UID,
        chapterId: "wrong_id",
        classLevel: 11,
        subject: "PHYSICS",
        chemistryBranch: "NONE",
        officialUnit: "UNIT 1: PHYSICS AND MEASUREMENT",
        chapterName: "Physics and Measurement",
        status: "UNEXPOSED",
        completedTopicIds: [],
        totalTopicCount: 3,
        revisionCount: 0,
        notes: "",
        createdAt: now,
        updatedAt: now,
      })
  );

  // Cross-user read & write denied
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("syllabus_progress")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("syllabus_progress")
      .doc("chem_12_org_u17")
      .update({
        status: "UNEXPOSED",
        updatedAt: pastDate(200),
      })
  );

  // Owner list succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("syllabus_progress")
      .get()
  );
});

test("DeviceDailyTelemetry CRUD, deterministic dateIso validation, and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = pastDate(10000);

  const ref = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("device_daily_telemetry")
    .doc("2026-12-08");

  // Unauthenticated access denied
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("device_daily_telemetry")
      .get()
  );

  // Create valid daily telemetry summary
  await assertSucceeds(
    ref.set({
      userId: ALICE_UID,
      dateIso: "2026-12-08",
      timeZoneId: "Asia/Kolkata",
      totalScreenTimeMs: 5400000,
      unlockCount: 28,
      screenOnCount: 41,
      screenOffCount: 40,
      pickupEstimateCount: 31,
      appLaunchCount: 64,
      totalNotificationCount: 52,
      topAppsSummary: "YouTube:45m, Instagram:25m",
      topNotifAppsSummary: "WhatsApp:30, Telegram:12",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Idempotent day update succeeds
  await assertSucceeds(
    ref.update({
      totalScreenTimeMs: 6100000,
      unlockCount: 33,
      totalNotificationCount: 59,
      timeZoneId: "America/Los_Angeles",
      updatedAt: pastDate(1000),
    })
  );

  // Reject mismatched dateIso vs doc ID
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("device_daily_telemetry")
      .doc("2026-12-09")
      .set({
        userId: ALICE_UID,
        dateIso: "2026-12-08",
        timeZoneId: "UTC",
        totalScreenTimeMs: 1000,
        unlockCount: 1,
        screenOnCount: 1,
        screenOffCount: 1,
        pickupEstimateCount: 1,
        appLaunchCount: 1,
        totalNotificationCount: 0,
        topAppsSummary: "",
        topNotifAppsSummary: "",
        createdAt: now,
        updatedAt: now,
      })
  );

  // Reject shadow field (e.g. notification message body leakage)
  await assertFails(
    ref.update({
      notificationText: "Should never be allowed",
      updatedAt: pastDate(500),
    })
  );

  // Reject cross-user read and write
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("device_daily_telemetry")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("device_daily_telemetry")
      .doc("2026-12-08")
      .update({
        unlockCount: 999,
        updatedAt: pastDate(500),
      })
  );

  // Owner list succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("device_daily_telemetry")
      .get()
  );
});
