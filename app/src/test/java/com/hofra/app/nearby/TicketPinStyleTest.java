package com.hofra.app.nearby;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class TicketPinStyleTest {

    @Test
    public void knownStatusesMapToExpectedColorsAndKinds() {
        TicketPinStyle.Style pending = TicketPinStyle.fromStatus("PENDING");
        assertEquals(TicketPinStyle.StatusKind.PENDING, pending.statusKind);
        assertEquals(TicketPinStyle.PinColor.ORANGE, pending.pinColor);
        assertEquals(30.0f, pending.hue, 0.01f);

        TicketPinStyle.Style approved = TicketPinStyle.fromStatus("APPROVED");
        assertEquals(TicketPinStyle.StatusKind.APPROVED, approved.statusKind);
        assertEquals(TicketPinStyle.PinColor.BLUE, approved.pinColor);
        assertEquals(240.0f, approved.hue, 0.01f);

        TicketPinStyle.Style rejected = TicketPinStyle.fromStatus("REJECTED");
        assertEquals(TicketPinStyle.StatusKind.REJECTED, rejected.statusKind);
        assertEquals(TicketPinStyle.PinColor.RED, rejected.pinColor);
        assertEquals(0.0f, rejected.hue, 0.01f);

        TicketPinStyle.Style inRepair = TicketPinStyle.fromStatus("IN_REPAIR");
        assertEquals(TicketPinStyle.StatusKind.IN_REPAIR, inRepair.statusKind);
        assertEquals(TicketPinStyle.PinColor.YELLOW, inRepair.pinColor);
        assertEquals(60.0f, inRepair.hue, 0.01f);

        TicketPinStyle.Style fixed = TicketPinStyle.fromStatus("FIXED");
        assertEquals(TicketPinStyle.StatusKind.FIXED, fixed.statusKind);
        assertEquals(TicketPinStyle.PinColor.GREEN, fixed.pinColor);
        assertEquals(120.0f, fixed.hue, 0.01f);
    }

    @Test
    public void lowerCaseAndWhitespaceStatusIsHandled() {
        TicketPinStyle.Style style = TicketPinStyle.fromStatus("  approved ");
        assertEquals(TicketPinStyle.StatusKind.APPROVED, style.statusKind);
        assertEquals(TicketPinStyle.PinColor.BLUE, style.pinColor);
    }

    @Test
    public void unknownAndNullStatusMapToGreyWithoutCrashing() {
        TicketPinStyle.Style nullStyle = TicketPinStyle.fromStatus(null);
        assertEquals(TicketPinStyle.StatusKind.UNKNOWN, nullStyle.statusKind);
        assertEquals(TicketPinStyle.PinColor.GREY, nullStyle.pinColor);

        TicketPinStyle.Style blankStyle = TicketPinStyle.fromStatus("   ");
        assertEquals(TicketPinStyle.StatusKind.UNKNOWN, blankStyle.statusKind);
        assertEquals(TicketPinStyle.PinColor.GREY, blankStyle.pinColor);

        TicketPinStyle.Style unknownStyle = TicketPinStyle.fromStatus("ARCHIVED");
        assertEquals(TicketPinStyle.StatusKind.UNKNOWN, unknownStyle.statusKind);
        assertEquals(TicketPinStyle.PinColor.GREY, unknownStyle.pinColor);
    }
}
