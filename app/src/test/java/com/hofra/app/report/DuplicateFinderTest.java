package com.hofra.app.report;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

/** Acceptance rule FR-03: a report within 20 m of an open ticket joins it. */
public class DuplicateFinderTest {

    private static final double LAT = 36.8065, LNG = 10.1815;

    private static DuplicateFinder.Candidate at(String id, double metersNorth, TicketStatus s) {
        return new DuplicateFinder.Candidate(id, LAT + GeoUtils.latitudeDelta(metersNorth), LNG, s);
    }

    private static String find(DuplicateFinder.Candidate... c) {
        return DuplicateFinder.findTicketToJoin(Arrays.asList(c), LAT, LNG, DuplicateFinder.RADIUS_METERS);
    }

    @Test
    public void noTicketsCreatesNewTicket() {
        assertNull(DuplicateFinder.findTicketToJoin(Collections.emptyList(), LAT, LNG, 20));
    }

    @Test
    public void openTicketWithin20mIsJoined() {
        assertEquals("t1", find(at("t1", 12, TicketStatus.PENDING)));
    }

    @Test
    public void ticketFartherThan20mIsNotJoined() {
        assertNull(find(at("t1", 25, TicketStatus.PENDING)));
    }

    @Test
    public void closedTicketsAreIgnored() {
        assertNull(find(at("fixed", 5, TicketStatus.FIXED), at("rejected", 3, TicketStatus.REJECTED)));
    }

    @Test
    public void approvedAndInRepairTicketsCanBeJoined() {
        assertEquals("a", find(at("a", 8, TicketStatus.APPROVED)));
        assertEquals("r", find(at("r", 8, TicketStatus.IN_REPAIR)));
    }

    @Test
    public void closestOpenTicketWins() {
        assertEquals("near", find(at("far", 18, TicketStatus.PENDING), at("near", 4, TicketStatus.APPROVED)));
    }

    @Test
    public void unknownStatusIsIgnored() {
        assertNull(find(at("x", 2, null)));
    }
}
