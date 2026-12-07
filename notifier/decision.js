// Pure decision logic for the notifier. It has no secrets and no Firebase calls,
// so it can be tested with fake (synthetic) data and no service account key.

// Reports created before US-03 have no status field and count as PENDING.
function statusOf(report) {
  return (report && report.status) || "PENDING";
}

function isDecision(status) {
  return status === "APPROVED" || status === "REJECTED";
}

// True only when a report moves from PENDING to APPROVED or REJECTED.
function shouldNotifyCitizen(previousStatus, report) {
  const previous = previousStatus || "PENDING";
  return previous === "PENDING" && isDecision(statusOf(report));
}

// Builds the push message for the citizen, or returns null when nothing can be sent.
// Assumes US-01 saves the citizen's FCM token on the report as "citizenFcmToken".
// If your team uses another field name, change it here only.
function buildCitizenMessage(reportId, report) {
  const token = report && report.citizenFcmToken;
  if (!token) return null;

  const status = statusOf(report);
  if (!isDecision(status)) return null;

  let title;
  let body;
  if (status === "APPROVED") {
    title = "Your report was approved";
    body = "The owner approved your pothole report.";
  } else {
    const reason = report.rejectionReason
      ? String(report.rejectionReason).slice(0, 150)
      : "No reason given";
    title = "Your report was rejected";
    body = "Reason: " + reason;
  }

  return {
    token: token,
    notification: { title: title, body: body },
    data: { reportId: reportId, status: status },
    android: { priority: "high" },
  };
}

module.exports = { statusOf, isDecision, shouldNotifyCitizen, buildCitizenMessage };
