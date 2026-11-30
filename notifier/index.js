const { initializeApp, cert } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const serviceAccount = require("./serviceAccountKey.json");

initializeApp({
  credential: cert(serviceAccount),
});

const db = getFirestore();
let firstSnapshot = true;

console.log("Hofra notifier starting...");

// Listen to the "reports" collection
db.collection("reports").onSnapshot(
  async (snapshot) => {
    // The first snapshot contains old reports, so we skip it
    if (firstSnapshot) {
      firstSnapshot = false;
      console.log("Listening for new reports...");
      return;
    }

    for (const change of snapshot.docChanges()) {
      if (change.type !== "added") continue;

      const reportId = change.doc.id;
      const report = change.doc.data();

      try {
        // Get the owner's token
        const ownerDoc = await db.collection("users").doc("owner").get();
        const token = ownerDoc.exists ? ownerDoc.get("fcmToken") : null;

        if (!token) {
          console.log("No owner token saved, skipping");
          continue;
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

        console.log("Notification sent for report " + reportId);
      } catch (err) {
        console.error("Failed to send notification:", err);
      }
    }
  },
  (err) => console.error("Listener error:", err)
);