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

const pastTs = (offsetMs = 5000) => new Date(Date.now() - offsetMs);
const futureTs = () => new Date(Date.now() + 60000);

test("Unauthenticated user cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("subjects").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).set({
      displayName: "Hacker",
      stream: "SCIENCES",
      bacExamDate: "2027-06-14",
      dailyGoalMinutes: 180,
      darkMode: false,
      createdAt: pastTs(),
      updatedAt: pastTs(),
    })
  );
});

test("UserProfile: owner create, partial update, immutable createdAt, cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTs(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      displayName: "أحمد",
      stream: "SCIENCES",
      bacExamDate: "2027-06-14",
      dailyGoalMinutes: 180,
      darkMode: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      stream: "MATH",
      dailyGoalMinutes: 240,
      updatedAt: pastTs(1000),
    })
  );

  // Cross-user access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      dailyGoalMinutes: 30,
      updatedAt: pastTs(500),
    })
  );

  // Immutable createdAt mutation denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastTs(500),
      updatedAt: pastTs(500),
    })
  );

  // Shadow field denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastTs(500),
    })
  );

  // Future timestamp denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyGoalMinutes: 120,
      updatedAt: futureTs(),
    })
  );
});

test("BacSubject & SubjectChapter: valid CRUD, bounds, and forbidden extra id field", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTs(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("subjects").doc("subj_math").set({
      name: "الرياضيات",
      coefficient: 5,
      colorHex: "#0F5C4D",
      targetGrade: 17.5,
      expectedGrade: 15.0,
      sortOrder: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("subjects").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("subjects").doc("subj_math").update({
      expectedGrade: 16.5,
      updatedAt: pastTs(1000),
    })
  );

  // Reject grade > 20
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("subjects").doc("subj_math").update({
      expectedGrade: 21,
      updatedAt: pastTs(500),
    })
  );

  // Reject @DocumentId field 'id' in create payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("subjects").doc("subj_bad").set({
      id: "subj_bad",
      name: "الفيزياء",
      coefficient: 5,
      colorHex: "#C47F17",
      targetGrade: 16,
      expectedGrade: 14,
      sortOrder: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Chapter create & status update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chapters").doc("chap_1").set({
      subjectId: "subj_math",
      title: "الدوال العددية",
      status: "TODO",
      note: "",
      sortOrder: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chapters").doc("chap_1").update({
      status: "DONE",
      note: "تم حل 15 تمرين",
      updatedAt: pastTs(1000),
    })
  );

  // Immutable subjectId on chapter
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("chapters").doc("chap_1").update({
      subjectId: "subj_other",
      updatedAt: pastTs(500),
    })
  );

  // Cross-user list denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("chapters").get());
});

test("StudyTask, ScheduleBlock, and FocusSession rules align with Kotlin models", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastTs(10000);

  // Task create & toggle
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      title: "حل تمرين المتتاليات",
      subjectId: "subj_math",
      subjectName: "الرياضيات",
      priority: "HIGH",
      dueDate: "2027-01-10",
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      completed: true,
      updatedAt: pastTs(1000),
    })
  );

  // Timetable block create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("timetable").doc("blk_1").set({
      dayOfWeek: 1,
      startTime: "08:30",
      endTime: "10:30",
      subjectId: "subj_math",
      subjectName: "الرياضيات",
      sessionType: "EXERCISES",
      colorHex: "#0F5C4D",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invalid time format rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("timetable").doc("blk_bad").set({
      dayOfWeek: 1,
      startTime: "25:00",
      endTime: "26:00",
      subjectId: "",
      subjectName: "الرياضيات",
      sessionType: "REVIEW",
      colorHex: "#0F5C4D",
      createdAt: created,
      updatedAt: created,
    })
  );

  // FocusSession append-only (update denied)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set({
      subjectId: "subj_math",
      subjectName: "الرياضيات",
      durationMinutes: 25,
      sessionDate: "2026-12-26",
      createdAt: created,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").update({
      durationMinutes: 50,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );
});
