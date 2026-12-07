const { initializeApp, cert } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { statusOf, shouldNotifyCitizen, buildCitizenMessage } = require("./decision");
// Local file, never commit it (it must be listed in notifier/.gitignore).
const serviceAccount = require("./serviceAccountKey.json");

initializeApp({
  credential: cert(serviceAccount),
});

const db = getFirestore();
let firstSnapshot = true;

// Remembers the last known status of each report so we only notify
// when a report moves from PENDING to APPROVED or REJECTED.
const lastStatus = new Map();

// SCRUM-30: tell the owner about a new report
async function notifyOwnerOfNewReport(reportId, report) {
  const ownerDoc = await db.collection("users").doc("owner").get();
  const token = ownerDoc.exists ? ownerDoc.get("fcmToken") : null;

  if (!token) {
    console.log("No owner token saved, skipping");
    return;
  }

  const note = report.note
    ? String(report.note).slice(0, 100)
    : "Tap to review it";

  await getMessaging().send({
    token: token,
    notification: {
      title: "New pothole report",
      body: note,
    },
    data: { reportId: reportId },
    android: { priority: "high" },
  });

  console.log("Owner notified for report " + reportId);
}

// SCRUM-35: tell the citizen about the owner's decision.
// The message itself is built in decision.js, where it is tested with synthetic data.
async function notifyCitizenOfDecision(reportId, report) {
  const message = buildCitizenMessage(reportId, report);

  if (!message) {
    console.log("Report " + reportId + " has no citizenFcmToken, skipping");
    return;
  }

  await getMessaging().send(message);
  console.log("Citizen notified (" + message.data.status + ") for report " + reportId);
}

console.log("Hofra notifier starting...");

// Listen to the "reports" collection
db.collection("reports").onSnapshot(
  async (snapshot) => {
    // The first snapshot contains old reports: remember their status, send nothing
    if (firstSnapshot) {
      firstSnapshot = false;
      snapshot.docs.forEach((doc) => {
        lastStatus.set(doc.id, statusOf(doc.data()));
      });
      console.log("Listening for new reports and decisions...");
      return;
    }

    for (const change of snapshot.docChanges()) {
      const reportId = change.doc.id;
      const report = change.doc.data();

      try {
        if (change.type === "added") {
          lastStatus.set(reportId, statusOf(report));
          await notifyOwnerOfNewReport(reportId, report);
        } else if (change.type === "modified") {
          const previous = lastStatus.get(reportId);
          lastStatus.set(reportId, statusOf(report));

          if (shouldNotifyCitizen(previous, report)) {
            await notifyCitizenOfDecision(reportId, report);
          }
        } else if (change.type === "removed") {
          lastStatus.delete(reportId);
        }
      } catch (err) {
        console.error("Failed to send notification for " + reportId + ":", err);
      }
    }
  },
  (err) => console.error("Listener error:", err)
);
