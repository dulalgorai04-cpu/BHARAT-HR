const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_A = "admin_company_a";
const ADMIN_B = "admin_company_b";
const EMP_A = "emp_company_a";
const COMPANY_A = "comp_apex_ind";
const COMPANY_B = "comp_surya_eng";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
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

test("Unauthenticated users cannot read or write any Bharat HR collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("companies").get());
  await assertFails(unauth.collection("users").doc(ADMIN_A).get());
  await assertFails(
    unauth.collection("companies").doc(COMPANY_A).set({
      ownerUid: ADMIN_A,
      memberUids: [ADMIN_A],
      companyCode: "APEX",
      name: "Apex Industrial",
      active: true,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User profile: owner create & partial update succeed; cross-user & ghost fields fail", async () => {
  const dbA = testEnv.authenticatedContext(ADMIN_A).firestore();
  const dbB = testEnv.authenticatedContext(ADMIN_B).firestore();
  const created = pastDate(5000);

  await assertSucceeds(
    dbA.collection("users").doc(ADMIN_A).set({
      userId: ADMIN_A,
      displayName: "Admin A",
      email: "admina@example.com",
      activeRole: "COMPANY_ADMIN",
      language: "en",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update language -> hi
  await assertSucceeds(
    dbA.collection("users").doc(ADMIN_A).update({
      language: "hi",
      updatedAt: pastDate(1000),
    })
  );

  // Ghost field shadow update fails
  await assertFails(
    dbA.collection("users").doc(ADMIN_A).update({
      isVerified: true,
      updatedAt: pastDate(500),
    })
  );

  // Cross-user read fails
  await assertFails(dbB.collection("users").doc(ADMIN_A).get());
});

test("Multi-company tenant isolation: Company A admin cannot read or write Company B records", async () => {
  const dbA = testEnv.authenticatedContext(ADMIN_A).firestore();
  const dbB = testEnv.authenticatedContext(ADMIN_B).firestore();
  const ts = pastDate(5000);

  // Admin A creates Company A
  await assertSucceeds(
    dbA.collection("companies").doc(COMPANY_A).set({
      ownerUid: ADMIN_A,
      memberUids: [ADMIN_A, EMP_A],
      companyCode: "APEX01",
      name: "Apex Industrial Services",
      state: "Jharkhand",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin B creates Company B
  await assertSucceeds(
    dbB.collection("companies").doc(COMPANY_B).set({
      ownerUid: ADMIN_B,
      memberUids: [ADMIN_B],
      companyCode: "SURYA01",
      name: "Surya Engineering",
      state: "Jharkhand",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin A creates an employee inside Company A
  await assertSucceeds(
    dbA.collection("companies").doc(COMPANY_A).collection("employees").doc("emp_101").set({
      companyId: COMPANY_A,
      ownerUid: ADMIN_A,
      memberUids: [ADMIN_A, EMP_A],
      serialNo: 1,
      employeeCode: "EMP-101",
      name: "Rajesh Verma",
      gender: "Male",
      skillCategory: "Skilled-1",
      dailyRate: 650,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin A filtered query matches rules
  await assertSucceeds(
    dbA
      .collection("companies")
      .doc(COMPANY_A)
      .collection("employees")
      .where("memberUids", "array-contains", ADMIN_A)
      .where("companyId", "==", COMPANY_A)
      .get()
  );

  // Unfiltered query on companies list fails
  await assertFails(dbA.collection("companies").get());

  // Admin B CANNOT read Company A or its employees (direct get, unfiltered list, or cross-tenant query)
  await assertFails(dbB.collection("companies").doc(COMPANY_A).get());
  await assertFails(
    dbB.collection("companies").doc(COMPANY_A).collection("employees").doc("emp_101").get()
  );
  await assertFails(
    dbB.collection("companies").doc(COMPANY_A).collection("employees").get()
  );
  const crossSnap = await assertSucceeds(
    dbB
      .collection("companies")
      .doc(COMPANY_A)
      .collection("employees")
      .where("memberUids", "array-contains", ADMIN_B)
      .where("companyId", "==", COMPANY_A)
      .get()
  );
  if (crossSnap.size !== 0) {
    throw new Error("Cross-tenant leak: Admin B saw Company A employees");
  }

  // Admin B CANNOT create an employee inside Company A
  await assertFails(
    dbB.collection("companies").doc(COMPANY_A).collection("employees").doc("emp_hack").set({
      companyId: COMPANY_A,
      ownerUid: ADMIN_B,
      memberUids: [ADMIN_B],
      serialNo: 99,
      employeeCode: "HACK-99",
      name: "Intruder",
      gender: "Male",
      skillCategory: "Unskilled",
      dailyRate: 500,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Slip Details PII isolation & Audit Log immutability", async () => {
  const dbA = testEnv.authenticatedContext(ADMIN_A).firestore();
  const dbEmp = testEnv.authenticatedContext(EMP_A).firestore();
  const dbB = testEnv.authenticatedContext(ADMIN_B).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    dbA.collection("companies").doc(COMPANY_A).set({
      ownerUid: ADMIN_A,
      memberUids: [ADMIN_A, EMP_A],
      companyCode: "APEX01",
      name: "Apex Industrial Services",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin A writes restricted Slip Details for EMP_A
  await assertSucceeds(
    dbA.collection("companies").doc(COMPANY_A).collection("slip_details").doc("emp_101").set({
      companyId: COMPANY_A,
      ownerUid: ADMIN_A,
      linkedUserId: EMP_A,
      employeeId: "emp_101",
      employeeCode: "EMP-101",
      uan: "100999888777",
      esicNo: "3100112233",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Linked employee CAN read own slip details
  await assertSucceeds(
    dbEmp.collection("companies").doc(COMPANY_A).collection("slip_details").doc("emp_101").get()
  );

  // Unrelated user CANNOT read slip details
  await assertFails(
    dbB.collection("companies").doc(COMPANY_A).collection("slip_details").doc("emp_101").get()
  );

  // Audit Log: append allowed, update & delete strictly denied
  await assertSucceeds(
    dbA.collection("companies").doc(COMPANY_A).collection("audit_logs").doc("log_1").set({
      companyId: COMPANY_A,
      ownerUid: ADMIN_A,
      memberUids: [ADMIN_A, EMP_A],
      actorUid: ADMIN_A,
      action: "VIEW_SLIP_DETAILS",
      summary: "Unmasked UAN for EMP-101",
      createdAt: ts,
    })
  );

  await assertFails(
    dbA.collection("companies").doc(COMPANY_A).collection("audit_logs").doc("log_1").update({
      summary: "Tampered",
    })
  );
  await assertFails(
    dbA.collection("companies").doc(COMPANY_A).collection("audit_logs").doc("log_1").delete()
  );
});

test("Muster Roll, Rates, Form XXIV Snapshots & future timestamp rejection", async () => {
  const dbA = testEnv.authenticatedContext(ADMIN_A).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    dbA.collection("companies").doc(COMPANY_A).set({
      ownerUid: ADMIN_A,
      memberUids: [ADMIN_A],
      companyCode: "APEX01",
      name: "Apex Industrial Services",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    dbA.collection("companies").doc(COMPANY_A).collection("attendance").doc("2026-11_emp_101").set({
      companyId: COMPANY_A,
      ownerUid: ADMIN_A,
      memberUids: [ADMIN_A],
      periodId: "2026-11",
      employeeId: "emp_101",
      dailyCodes: ["P", "P", "P", "P", "P", "P", "W/O"],
      otHours: 4,
      remarks: "Regular shift",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    dbA.collection("companies").doc(COMPANY_A).collection("form24_snapshots").doc("2026-11").set({
      companyId: COMPANY_A,
      ownerUid: ADMIN_A,
      memberUids: [ADMIN_A],
      year: 2026,
      month: 11,
      estimatedDaysWorked: 26,
      maxWorkmenDay: 6,
      otHours: 14,
      mandays: 150,
      grossWages: 98500,
      pfDeducted: 11820,
      esiDeducted: 740,
      sourceStatus: "SAVED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Future timestamp rejected
  await assertFails(
    dbA.collection("companies").doc(COMPANY_A).collection("form24_snapshots").doc("2026-12").set({
      companyId: COMPANY_A,
      ownerUid: ADMIN_A,
      memberUids: [ADMIN_A],
      year: 2026,
      month: 12,
      estimatedDaysWorked: 26,
      maxWorkmenDay: 6,
      otHours: 0,
      mandays: 150,
      grossWages: 98500,
      pfDeducted: 11820,
      esiDeducted: 740,
      sourceStatus: "SAVED",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
