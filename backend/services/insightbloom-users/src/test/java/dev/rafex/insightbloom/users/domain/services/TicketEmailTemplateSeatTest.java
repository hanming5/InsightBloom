package dev.rafex.insightbloom.users.domain.services;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TicketEmailTemplateSeatTest {

    @Test
    void seatedTicketEmailShowsTheSeatNameAndItsUuid() {
        final String html = TicketEmailTemplate.render("Concierto", "https://x.test/t", "cid:ticket-qr", "code",
                "Fila <A> · 1", "0b9f5c2e-seat");

        assertTrue(html.contains("Fila &lt;A&gt; · 1"), "el nombre del asiento se escapa");
        assertTrue(html.contains("0b9f5c2e-seat"), "el UUID del asiento siempre aparece");
    }

    @Test
    void seatWithoutNameStillShowsItsUuid() {
        final String block = TicketEmailTemplate.seatBlock(null, "0b9f5c2e-seat");

        assertTrue(block.contains("Asiento asignado"));
        assertTrue(block.contains("0b9f5c2e-seat"));
    }

    @Test
    void generalAdmissionEmailHasNoSeatBlock() {
        assertEquals(TicketEmailTemplate.render("Charla", "u", "q", "c"),
                TicketEmailTemplate.render("Charla", "u", "q", "c", null, null));
        assertEquals("", TicketEmailTemplate.seatBlock("Fila A", null));
    }
}
