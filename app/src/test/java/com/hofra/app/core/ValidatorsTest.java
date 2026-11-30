package com.hofra.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ValidatorsTest {

    @Test
    public void tunisianNumbersAreNormalised() {
        assertEquals("+21622123456", Validators.toE164Tunisia("22 123 456"));
        assertEquals("+21698765432", Validators.toE164Tunisia("+216 98 765 432"));
        assertEquals("+21655111222", Validators.toE164Tunisia("0021655111222"));
    }

    @Test
    public void invalidNumbersAreRejected() {
        assertNull(Validators.toE164Tunisia("1234567"));       // too short
        assertNull(Validators.toE164Tunisia("12345678"));      // cannot start with 1
        assertNull(Validators.toE164Tunisia("+33612345678"));  // other country
        assertNull(Validators.toE164Tunisia(null));
    }

    @Test
    public void loginIdIsDerivedFromPhone() {
        assertEquals("21622123456@phone.hofra.app", Validators.loginIdForPhone("+21622123456"));
    }

    @Test
    public void passwordStrength() {
        assertTrue(Validators.isStrongPassword("hofra2026"));
        assertFalse(Validators.isStrongPassword("short1"));
        assertFalse(Validators.isStrongPassword("onlyletters"));
        assertFalse(Validators.isStrongPassword("12345678"));
    }

    @Test
    public void smsCodeAndName() {
        assertTrue(Validators.isValidSmsCode("123456"));
        assertFalse(Validators.isValidSmsCode("12345"));
        assertTrue(Validators.isValidName("Aziz"));
        assertFalse(Validators.isValidName(" a "));
    }

    @Test
    public void costRules() {
        assertTrue(Validators.isValidCost(450));
        assertTrue(Validators.isValidCost(12.345));
        assertFalse(Validators.isValidCost(0));
        assertFalse(Validators.isValidCost(-5));
        assertFalse(Validators.isValidCost(1.2345));   // below one millime
    }

    @Test
    public void cleanTextTrimsAndLimits() {
        assertEquals("a b", Validators.cleanText("  a \n  b  ", 10));
        assertEquals("abc", Validators.cleanText("abcdef", 3));
        assertEquals("", Validators.cleanText(null, 3));
    }

    @Test
    public void adminCannotBeSelfAssigned() {
        assertFalse(Role.ADMIN.selfAssignable());
        assertTrue(Role.CITIZEN.selfAssignable());
        assertEquals(Role.CITIZEN, Role.from("HACKER"));
    }
}
