package com.hofra.app.report;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TicketStatusTest {

    @Test
    public void openStatuses() {
        assertTrue(TicketStatus.PENDING.isOpen());
        assertTrue(TicketStatus.APPROVED.isOpen());
        assertTrue(TicketStatus.IN_REPAIR.isOpen());
        assertFalse(TicketStatus.REJECTED.isOpen());
        assertFalse(TicketStatus.FIXED.isOpen());
    }

    @Test
    public void parsing() {
        assertEquals(TicketStatus.PENDING, TicketStatus.fromString("PENDING"));
        assertNull(TicketStatus.fromString("pending?"));
        assertNull(TicketStatus.fromString(null));
    }
}
