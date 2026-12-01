const { initializeApp, cert } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const serviceAccount = require("./serviceAccountKey.json");

initializeApp({
  credential: cert(serviceAccount),
});

const db = getFirestore();
const messaging = getMessaging();

console.log("Hofra notifier starting...");

let firstSnapshot = true;

async function notifyOwner(reportId, report) {
  const ownerDoc = await db.collection("users").doc("owner").get();
  const token = ownerDoc.exists ? ownerDoc.data().fcmToken : null;

  if (!token) {
    console.log("No owner token found, skipping notification.");
    return;
  }

  await messaging.send({
    token: token,
    notification: {
      title: "New pothole report",
      body: report.note || "A new report was added",
    },
    data: { reportId: reportId },
    android: { notification: { channelId: "new_reports" } },
  });

  console.log("Notification sent for report " + reportId);
}

async function splitCost(reportId, report) {
  const cost = report.repairCost;
  const participants = report.participants;

  if (typeof cost !== "number" || cost <= 0) return;
  if (!Array.isArray(participants) || participants.length === 0) return;

  const share = Math.round((cost / participants.length) * 1000) / 1000;

  if (report.sharePerPerson === share) return;

  await db.collection("reports").doc(reportId).update({
    sharePerPerson: share,
    sharesCalculatedAt: FieldValue.serverTimestamp(),
  });

  console.log(
    "Split report " + reportId + ": " + cost + " TND / " +
    participants.length + " = " + share + " TND each"
  );
}

console.log("Listening for new reports...");

db.collection("reports").onSnapshot(
  (snapshot) => {
    const isFirst = firstSnapshot;
    firstSnapshot = false;

    snapshot.docChanges().forEach(async (change) => {
      const id = change.doc.id;
      const data = change.doc.data();

      try {
        if (change.type === "added" && !isFirst) {
          await notifyOwner(id, data);
        }
        if (change.type === "added" || change.type === "modified") {
          await splitCost(id, data);
        }
      } catch (err) {
        console.error("Error on report " + id + ":", err.message);
      }
    });
  },
  (err) => console.error("Listener error:", err)
);