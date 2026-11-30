package com.hofra.app.payment;

import com.hofra.app.R;

/** Ways to pay a share (US-06 online, US-07 cash / in person). */
public enum PaymentMethod {
    FLOUCI(R.string.pay_flouci, R.string.pay_flouci_desc, true),
    KONNECT(R.string.pay_konnect, R.string.pay_konnect_desc, true),
    D17(R.string.pay_d17, R.string.pay_d17_desc, true),
    CARD(R.string.pay_card, R.string.pay_card_desc, true),
    CASH(R.string.pay_cash, R.string.pay_cash_desc, false),
    IN_PERSON(R.string.pay_in_person, R.string.pay_in_person_desc, false);

    public final int label;
    public final int description;
    /** Online methods go through a payment provider; offline ones wait for the owner's confirmation. */
    public final boolean online;

    PaymentMethod(int label, int description, boolean online) {
        this.label = label;
        this.description = description;
        this.online = online;
    }

    public static PaymentMethod from(String s) {
        try {
            return s == null ? null : PaymentMethod.valueOf(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
