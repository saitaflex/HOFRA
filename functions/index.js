/**
 * HOFRA payment + notification server (Firebase Cloud Functions, Node 20, region europe-west1).
 *
 * Needs the Blaze plan. Secrets (never in the APK, never in Git):
 *   firebase functions:secrets:set FLOUCI_APP_TOKEN
 *   firebase functions:secrets:set FLOUCI_APP_SECRET
 *   firebase functions:secrets:set KONNECT_API_KEY
 *   firebase functions:secrets:set KONNECT_WALLET_ID
 * Then: set config/app.paymentsSandbox = false in Firestore and build the app with PAYMENTS_SANDBOX = false.
 *
 * Provider endpoints follow their public developer docs (Flouci, Konnect). Check the field names against the
 * current docs and test in each provider's sandbox before taking real money.
 */
const { onCall, onRequest, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { defineSecret } = require("firebase-functions/params");
const { setGlobalOptions, logger } = require("firebase-functions/v2");
const admin = require("firebase-admin");
const crypto = require("crypto");

admin.initializeApp();
const db = admin.firestore();
setGlobalOptions({ region: "europe-west1", maxInstances: 5 });

const FLOUCI_APP_TOKEN = defineSecret("FLOUCI_APP_TOKEN");
const FLOUCI_APP_SECRET = defineSecret("FLOUCI_APP_SECRET");
const KONNECT_API_KEY = defineSecret("KONNECT_API_KEY");
const KONNECT_WALLET_ID = defineSecret("KONNECT_WALLET_ID");

const WEBHOOK_URL = "https://europe-west1-hofra-85d9f.cloudfunctions.net/paymentWebhook";
const RETURN_URL = "https://hofra-85d9f.web.app/payment-done.html";
const ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

function receiptNumber() {
  const d = new Date().toISOString().slice(0, 10).replace(/-/g, "");
  let s = "";
  for (let i = 0; i < 6; i++) s += ALPHABET[crypto.randomInt(ALPHABET.length)];
  return `HOFRA-${d}-${s}`;
}

/** Callable from the app: validates the share, creates the provider payment, returns the checkout URL. */
exports.createPayment = onCall(
  { secrets: [FLOUCI_APP_TOKEN, FLOUCI_APP_SECRET, KONNECT_API_KEY, KONNECT_WALLET_ID], enforceAppCheck: false },
  async (req) => {
    if (!req.auth) throw new HttpsError("unauthenticated", "Log in first");
    const { shareId, method } = req.data || {};
    if (typeof shareId !== "string" || !["FLOUCI", "KONNECT", "CARD", "D17"].includes(method)) {
      throw new HttpsError("invalid-argument", "Bad request");
    }
    const shareRef = db.collection("shares").doc(shareId);
    const share = (await shareRef.get()).data();
    if (!share || share.citizenId !== req.auth.uid) throw new HttpsError("permission-denied", "Not your share");
    if (share.status !== "UNPAID") throw new HttpsError("failed-precondition", "Already paid");
    const millimes = Math.round(share.amount * 1000);

    let checkoutUrl, providerRef;
    if (method === "FLOUCI") {
      const r = await fetch("https://developers.flouci.com/api/generate_payment", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          app_token: FLOUCI_APP_TOKEN.value(), app_secret: FLOUCI_APP_SECRET.value(),
          amount: String(millimes), accept_card: "true", session_timeout_secs: 1200,
          success_link: `${WEBHOOK_URL}?provider=FLOUCI&share=${shareId}`,
          fail_link: RETURN_URL, developer_tracking_id: shareId,
        }),
      });
      const j = await r.json();
      checkoutUrl = j?.result?.link;
      providerRef = j?.result?.payment_id;
    } else if (method === "KONNECT" || method === "CARD") {
      const r = await fetch("https://api.konnect.network/api/v2/payments/init-payment", {
        method: "POST",
        headers: { "Content-Type": "application/json", "x-api-key": KONNECT_API_KEY.value() },
        body: JSON.stringify({
          receiverWalletId: KONNECT_WALLET_ID.value(), token: "TND", amount: millimes, type: "immediate",
          description: `HOFRA repair share ${shareId}`, orderId: shareId, lifespan: 20,
          acceptedPaymentMethods: method === "CARD" ? ["bank_card"] : ["wallet", "bank_card", "e-DINAR"],
          webhook: `${WEBHOOK_URL}?provider=KONNECT&share=${shareId}`, successUrl: RETURN_URL, failUrl: RETURN_URL,
        }),
      });
      const j = await r.json();
      checkoutUrl = j?.payUrl;
      providerRef = j?.paymentRef;
    } else {
      // D17 (La Poste Tunisienne) needs a merchant agreement and API access from La Poste.
      throw new HttpsError("unimplemented", "D17 is not available yet");
    }
    if (!checkoutUrl || !providerRef) {
      logger.error("Provider did not return a checkout URL", { method, shareId });
      throw new HttpsError("unavailable", "Payment provider unavailable");
    }
    await shareRef.update({ pendingProvider: method, pendingRef: providerRef });
    return { checkoutUrl };
  }
);

/** Called by Flouci / Konnect. Never trusts the request: always re-checks the payment with the provider. */
exports.paymentWebhook = onRequest(
  { secrets: [FLOUCI_APP_TOKEN, FLOUCI_APP_SECRET, KONNECT_API_KEY] },
  async (req, res) => {
    const provider = String(req.query.provider || "");
    const shareId = String(req.query.share || "");
    const shareRef = db.collection("shares").doc(shareId);
    const share = (await shareRef.get()).data();
    const providerMatches = (provider === "FLOUCI" && share?.pendingProvider === "FLOUCI")
      || (provider === "KONNECT" && ["KONNECT", "CARD"].includes(share?.pendingProvider));
    if (!share || !share.pendingRef || !providerMatches) {
      res.status(404).send("unknown");
      return;
    }
    let paid = false;
    if (provider === "FLOUCI") {
      const r = await fetch(`https://developers.flouci.com/api/verify_payment/${encodeURIComponent(share.pendingRef)}`, {
        headers: { apppublic: FLOUCI_APP_TOKEN.value(), appsecret: FLOUCI_APP_SECRET.value() },
      });
      const j = await r.json();
      paid = j?.success === true && j?.result?.status === "SUCCESS";
    } else if (provider === "KONNECT") {
      const r = await fetch(`https://api.konnect.network/api/v2/payments/${encodeURIComponent(share.pendingRef)}`, {
        headers: { "x-api-key": KONNECT_API_KEY.value() },
      });
      const j = await r.json();
      paid = j?.payment?.status === "completed";
    }
    if (!paid) {
      res.redirect(RETURN_URL);
      return;
    }
    const receipt = receiptNumber();
    await db.runTransaction(async (tx) => {
      const fresh = (await tx.get(shareRef)).data();
      if (fresh.status === "PAID") return; // idempotent: providers may call twice
      tx.update(shareRef, {
        status: "PAID", method: share.pendingProvider, receiptNumber: receipt, sandbox: false,
        paidAt: admin.firestore.FieldValue.serverTimestamp(),
      });
      tx.update(db.collection("tickets").doc(share.ticketId), {
        fundedAmount: admin.firestore.FieldValue.increment(share.amount),
      });
      tx.set(db.collection("payments").doc(shareId), {
        shareId, ticketId: share.ticketId, citizenId: share.citizenId, amount: share.amount,
        method: share.pendingProvider, providerRef: share.pendingRef, receiptNumber: receipt, sandbox: false,
        confirmedBy: "payment-server", confirmedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
      tx.set(db.collection("notifications").doc(), {
        userId: share.citizenId, message: `Payment received. Receipt ${receipt}`, ticketId: share.ticketId,
        read: false, sentAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    });
    res.redirect(RETURN_URL);
  }
);

/** Push notification for every in-app notification (owner: new report, citizen: status, cost, payment…). */
exports.pushNotifications = onDocumentCreated("notifications/{id}", async (event) => {
  const n = event.data?.data();
  if (!n?.userId) return;
  const user = (await db.collection("users").doc(n.userId).get()).data();
  if (!user?.fcmToken) return;
  try {
    await admin.messaging().send({
      token: user.fcmToken,
      notification: { title: "HOFRA", body: String(n.message).slice(0, 200) },
      data: { ticketId: n.ticketId || "" },
      android: { notification: { channelId: "new_reports" } },
    });
  } catch (e) {
    logger.warn("Push failed", { user: n.userId, code: e.code });
  }
});
