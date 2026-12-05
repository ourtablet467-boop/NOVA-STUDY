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

test("Unauthenticated user cannot read or write any user profile, memory, subject, or record", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("profile").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("subjects").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("academicRecords").get());

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("profile").doc("academic").set({
      userId: ALICE_UID,
      displayName: "Sefat",
      country: "Bangladesh",
      educationBoard: "Dhaka",
      academicLevel: "HSC",
      academicGroup: "Science",
      examYear: 2027,
      onboardingCompleted: true,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Authenticated owner can create, read, and partially update academic, schedule, and preferences docs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("academic").set({
      userId: ALICE_UID,
      displayName: "Sefat Siddique",
      country: "Bangladesh",
      educationBoard: "Dhaka",
      institution: "Dhaka College",
      academicLevel: "HSC",
      academicGroup: "Science",
      examYear: 2027,
      curriculum: "NCTB HSC Science",
      mainTarget: "GPA 5.00 + Board Scholarship",
      universityTarget: "BUET CSE",
      targetExamDate: "2027-04-01",
      onboardingCompleted: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("academic").update({
      mainTarget: "GPA 5.00 + Top 50 Dhaka Board",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("academic").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("schedule").set({
      userId: ALICE_UID,
      dailyAvailableHours: 6.5,
      preferredStudyWindows: ["Morning", "Evening"],
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("schedule").set({
      userId: ALICE_UID,
      collegeHours: "8:30 AM - 1:30 PM",
      onlineClassHours: "4:00 PM - 5:30 PM",
      dailyAvailableHours: 5.5,
      preferredStudyWindows: ["Early Morning", "Night"],
      breakPreferences: "10 min every 50 min",
      sleepSchedule: "11:30 PM - 5:30 AM",
      recurringResponsibilities: "Family errands on Tuesday",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("preferences").set({
      userId: ALICE_UID,
      preferredLanguage: "bilingual",
      accountabilityMode: "STRICT",
      communicationStyle: "WITTY_SARCASTIC",
      preferredStudyMethod: "Active Recall + Problem Solving",
      themeMode: "SYSTEM",
      novaSoundEnabled: false,
      novaReducedMotion: false,
      novaInteractionEnabled: true,
      reminderQuietHours: "11:30 PM - 5:30 AM",
      nightlyAccountabilityTime: "22:00",
      examRemindersEnabled: true,
      weeklyReportRemindersEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Personal memories enforce provenance, valid fields, no @DocumentId field, and user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      userId: ALICE_UID,
      category: "STRENGTH_WEAKNESS",
      title: "Higher Math Integration Weakness",
      value: "Struggles with definite integral substitution under timed pressure.",
      sourceType: "USER_PROVIDED",
      confirmedByUser: true,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").get()
  );

  // Reject @DocumentId `id` field in payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_bad_id").set({
      id: "mem_bad_id",
      userId: ALICE_UID,
      category: "ACADEMIC",
      title: "Bad ID",
      value: "Should fail",
      sourceType: "USER_PROVIDED",
      confirmedByUser: true,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_future").set({
      userId: ALICE_UID,
      category: "ACADEMIC",
      title: "Future",
      value: "Should fail",
      sourceType: "USER_PROVIDED",
      confirmedByUser: true,
      active: true,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").update({
      value: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Subjects and academic records enforce numeric bounds and ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("subjects").doc("subj_phy_1").set({
      userId: ALICE_UID,
      name: "Physics 1st Paper",
      code: "174",
      totalChapters: 10,
      completedChapters: 4,
      understandingLevel: 4,
      difficulty: "MODERATE",
      confirmedStrengths: "Vectors, Newtonian Mechanics",
      confirmedWeaknesses: "Ideal Gas & Kinetic Theory",
      revisionStatus: "IN_PROGRESS",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Completed chapters > total chapters must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("subjects").doc("subj_bad").set({
      userId: ALICE_UID,
      name: "Chemistry",
      totalChapters: 5,
      completedChapters: 8,
      understandingLevel: 3,
      difficulty: "MODERATE",
      revisionStatus: "IN_PROGRESS",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("academicRecords").doc("rec_1").set({
      userId: ALICE_UID,
      examName: "1st Year Final Exam",
      examDate: "2026-08-15",
      subjectName: "Higher Math 1st Paper",
      marksObtained: 84.5,
      maxMarks: 100.0,
      grade: "A+",
      topicFeedback: "Strong in Matrices",
      mistakes: "Sign error in Calculus chain rule",
      notes: "Need timed practice",
      sourceType: "USER_PROVIDED",
      confirmedByUser: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // marksObtained > maxMarks must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("academicRecords").doc("rec_bad").set({
      userId: ALICE_UID,
      examName: "Fake Exam",
      examDate: "2026-08-15",
      subjectName: "Physics",
      marksObtained: 110.0,
      maxMarks: 100.0,
      sourceType: "USER_PROVIDED",
      confirmedByUser: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Unimplemented Part 3-4 collections remain denied by catch-all
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("focusSessions").get()
  );
});

test("Planner weeklyPlans, dailyActivities, plannerNotes, and scheduleBlocks enforce ownership and bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Valid weekly plan
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("weeklyPlans").doc("plan_1").set({
      userId: ALICE_UID,
      weekStartDate: "2026-12-05",
      weekEndDate: "2026-12-11",
      title: "Vectors & Organic Chem Week",
      sourceInputMethod: "KEEP_STYLE_WRITE_PLAN",
      objectives: ["Finish Vector dot/cross product", "Friday Exam Prep"],
      fridayExamSubjects: ["Physics 1st Paper"],
      fridayExamFocusNote: "Timed MCQ + CQ",
      status: "ACTIVE",
      evaluationScore: 86,
      evaluationVerdict: "APPROPRIATE",
      evaluationSummary: "Balanced workload across Sat-Thu with Friday exam.",
      revisionNumber: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invalid date format in weekly plan fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("weeklyPlans").doc("plan_bad").set({
      userId: ALICE_UID,
      weekStartDate: "Saturday",
      weekEndDate: "2026-12-11",
      title: "Bad Plan",
      sourceInputMethod: "CAMERA_CAPTURE",
      objectives: [],
      fridayExamSubjects: [],
      fridayExamFocusNote: "",
      status: "DRAFT",
      evaluationSummary: "",
      revisionNumber: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid daily activity
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("dailyActivities").doc("act_1").set({
      userId: ALICE_UID,
      weeklyPlanId: "plan_1",
      plannedDate: "2026-12-05",
      dayOfWeek: "SATURDAY",
      subjectName: "Physics 1st Paper",
      chapterOrTopic: "Vectors Ch 2",
      title: "Solve Vector Calculus Problems",
      description: "Exercise 2A-2C",
      activityType: "PROBLEM_SOLVING",
      priority: "HIGH",
      estimatedDurationMinutes: 60,
      status: "PENDING",
      sortOrder: 1,
      sourceMethod: "CAMERA_CAPTURE",
      uncertaintyNote: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Duration out of bounds fails (> 720 min)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("dailyActivities").doc("act_bad").set({
      userId: ALICE_UID,
      weeklyPlanId: "plan_1",
      plannedDate: "2026-12-05",
      dayOfWeek: "SATURDAY",
      subjectName: "Physics 1st Paper",
      chapterOrTopic: "",
      title: "Impossible Marathon",
      description: "",
      activityType: "CUSTOM",
      priority: "LOW",
      estimatedDurationMinutes: 1500,
      status: "PENDING",
      sortOrder: 2,
      sourceMethod: "KEEP_STYLE_WRITE_PLAN",
      uncertaintyNote: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid planner note + schedule block
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("plannerNotes").doc("note_1").set({
      userId: ALICE_UID,
      title: "Week 1 Rough Notes",
      bodyText: "Finish Physics Vector problems on Saturday morning",
      isChecklistMode: true,
      checklistItems: [{ id: "c1", text: "Physics Vector", checked: false, estimatedMinutes: 45 }],
      tags: ["physics"],
      isPinned: false,
      lastEditedAtMillis: Date.now() - 1000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scheduleBlocks").doc("blk_1").set({
      userId: ALICE_UID,
      title: "Dhaka College Classes",
      blockType: "COLLEGE",
      startTime24: "08:30",
      endTime24: "13:30",
      daysOfWeek: ["SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY"],
      isConfirmedByUser: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user isolation on Planner data
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("weeklyPlans").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("dailyActivities").doc("act_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("plannerNotes").doc("note_1").delete());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("scheduleBlocks").get());
});
