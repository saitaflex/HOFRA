package com.hofra.app.core;

/** Actors of the use case diagram. ADMIN accounts are created by the team (never from the app). */
public enum Role {
    CITIZEN, OWNER, WORKER, ADMIN;

    public static Role from(String value) {
        if (value == null) return CITIZEN;
        try {
            return Role.valueOf(value);
        } catch (IllegalArgumentException e) {
            return CITIZEN;
        }
    }

    /** Roles a visitor may pick when creating an account. */
    public boolean selfAssignable() {
        return this != ADMIN;
    }
}
