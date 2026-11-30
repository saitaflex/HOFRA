package com.hofra.app.payment;

import android.app.Activity;

import com.hofra.app.BuildConfig;
import com.hofra.app.ticket.Share;

/**
 * Online payment (US-06). Two implementations:
 * <ul>
 *   <li>{@link ServerPaymentGateway}: production. A Cloud Function (functions/index.js) holds the merchant
 *   keys, creates the payment at Flouci / Konnect / D17 and confirms it by webhook. Secrets never ship
 *   in the APK.</li>
 *   <li>{@link SandboxPaymentGateway}: test mode for demos on the free Firebase plan. Clearly labelled,
 *   no real money; allowed by the Firestore rules only while config/app.paymentsSandbox is true.</li>
 * </ul>
 */
public interface PaymentGateway {

    /** Result reported back to the screen. */
    interface Callback {
        void onPaid(String receiptNumber);
        void onPendingRedirect();       // provider page opened; confirmation arrives by webhook
        void onFailed(Exception e);
    }

    void pay(Activity activity, Share share, PaymentMethod method, Callback callback);

    static PaymentGateway create() {
        return BuildConfig.PAYMENTS_SANDBOX ? new SandboxPaymentGateway() : new ServerPaymentGateway();
    }
}
