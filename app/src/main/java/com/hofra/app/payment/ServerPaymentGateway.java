package com.hofra.app.payment;

import android.app.Activity;
import android.net.Uri;

import androidx.browser.customtabs.CustomTabsIntent;

import com.google.firebase.functions.FirebaseFunctions;
import com.hofra.app.ticket.Share;

import java.util.HashMap;
import java.util.Map;

/**
 * Production checkout: the callable Cloud Function "createPayment" validates the share server-side,
 * creates the provider payment with secret keys and returns the provider's checkout URL. The provider
 * then calls the "paymentWebhook" function, which marks the share PAID (clients cannot do that).
 */
final class ServerPaymentGateway implements PaymentGateway {

    @Override
    public void pay(Activity activity, Share share, PaymentMethod method, Callback cb) {
        Map<String, Object> req = new HashMap<>();
        req.put("shareId", share.id);
        req.put("method", method.name());
        FirebaseFunctions.getInstance("europe-west1").getHttpsCallable("createPayment").call(req)
                .addOnSuccessListener(activity, r -> {
                    Object data = r.getData();
                    String url = data instanceof Map ? (String) ((Map<?, ?>) data).get("checkoutUrl") : null;
                    if (url == null || !url.startsWith("https://")) {
                        cb.onFailed(new IllegalStateException("No checkout URL"));
                        return;
                    }
                    new CustomTabsIntent.Builder().build().launchUrl(activity, Uri.parse(url));
                    cb.onPendingRedirect();
                })
                .addOnFailureListener(activity, cb::onFailed);
    }
}
