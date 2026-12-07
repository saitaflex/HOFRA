// Run with: node --test
// Uses only synthetic data. No Firebase connection and no service account key needed.
const test = require("node:test");
const assert = require("node:assert");
const { statusOf, shouldNotifyCitizen, buildCitizenMessage } = require("./decision");

const SYNTHETIC_TOKEN = "SYNTHETIC_TOKEN";

test("a report with no status field counts as PENDING", () => {
  assert.strictEqual(statusOf({ note: "synthetic" }), "PENDING");
});

test("notifies when PENDING becomes APPROVED", () => {
  assert.strictEqual(shouldNotifyCitizen("PENDING", { status: "APPROVED" }), true);
});

test("notifies when PENDING becomes REJECTED", () => {
  assert.strictEqual(shouldNotifyCitizen("PENDING", { status: "REJECTED" }), true);
});

test("notifies for an old report with no previous status", () => {
  assert.strictEqual(shouldNotifyCitizen(undefined, { status: "APPROVED" }), true);
});

test("does not notify again when the status is unchanged", () => {
  assert.strictEqual(shouldNotifyCitizen("APPROVED", { status: "APPROVED" }), false);
});

test("does not notify for other edits while still PENDING", () => {
  assert.strictEqual(shouldNotifyCitizen("PENDING", { note: "edited" }), false);
});

test("does not notify when a decided report goes back to PENDING", () => {
  assert.strictEqual(shouldNotifyCitizen("REJECTED", { status: "PENDING" }), false);
});

test("approved message has no reason", () => {
  const msg = buildCitizenMessage("r1", { status: "APPROVED", citizenFcmToken: SYNTHETIC_TOKEN });
  assert.strictEqual(msg.token, SYNTHETIC_TOKEN);
  assert.strictEqual(msg.notification.title, "Your report was approved");
  assert.deepStrictEqual(msg.data, { reportId: "r1", status: "APPROVED" });
});

test("rejected message carries the reason", () => {
  const msg = buildCitizenMessage("r2", {
    status: "REJECTED",
    rejectionReason: "Photo does not show a pothole",
    citizenFcmToken: SYNTHETIC_TOKEN,
  });
  assert.strictEqual(msg.notification.title, "Your report was rejected");
  assert.strictEqual(msg.notification.body, "Reason: Photo does not show a pothole");
});

test("a very long reason is cut to 150 characters", () => {
  const msg = buildCitizenMessage("r3", {
    status: "REJECTED",
    rejectionReason: "x".repeat(400),
    citizenFcmToken: SYNTHETIC_TOKEN,
  });
  assert.strictEqual(msg.notification.body, "Reason: " + "x".repeat(150));
});

test("rejected without a reason says so instead of crashing", () => {
  const msg = buildCitizenMessage("r4", { status: "REJECTED", citizenFcmToken: SYNTHETIC_TOKEN });
  assert.strictEqual(msg.notification.body, "Reason: No reason given");
});

test("no message when the report has no citizenFcmToken", () => {
  assert.strictEqual(buildCitizenMessage("r5", { status: "APPROVED" }), null);
});

test("no message while the report is still PENDING", () => {
  assert.strictEqual(
    buildCitizenMessage("r6", { status: "PENDING", citizenFcmToken: SYNTHETIC_TOKEN }),
    null
  );
});
