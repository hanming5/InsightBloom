package dev.rafex.insightbloom.users.adapters.outbound.sqlite;

import dev.rafex.insightbloom.users.application.usecases.DefineVenueSeatsUseCase;
import dev.rafex.insightbloom.users.application.usecases.GetConferenceSeatMapUseCase;
import dev.rafex.insightbloom.users.application.usecases.TicketUseCase;
import dev.rafex.insightbloom.users.domain.model.Conference;
import dev.rafex.insightbloom.users.domain.model.EventCapability;
import dev.rafex.insightbloom.users.domain.model.EventType;
import dev.rafex.insightbloom.users.domain.model.Reservation;
import dev.rafex.insightbloom.users.domain.model.Ticket;
import dev.rafex.insightbloom.users.domain.model.User;
import dev.rafex.insightbloom.users.domain.model.VenueSeat;
import dev.rafex.insightbloom.users.domain.ports.ConferenceMembershipRepository;
import dev.rafex.insightbloom.users.domain.ports.EmailPort;
import dev.rafex.insightbloom.users.domain.ports.EventTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Un asiento tiene a lo más un boleto vigente entre boletos y reservas heredadas (DEC-0045). */
class TicketSeatAssignmentTest {

    @TempDir Path tempDir;
    private DatabaseManager db;
    private SqliteTicketRepository tickets;
    private SqliteVenueSeatRepository seats;
    private SqliteReservationRepository reservations;
    private SqliteConferenceRepository conferences;
    private TicketUseCase useCase;
    private Conference event;
    private VenueSeat a1;
    private VenueSeat a2;

    @BeforeEach
    void setUp() {
        db = new DatabaseManager(tempDir.resolve("users.db").toString());
        db.initialize();
        conferences = new SqliteConferenceRepository(db);
        tickets = new SqliteTicketRepository(db);
        seats = new SqliteVenueSeatRepository(db);
        reservations = new SqliteReservationRepository(db);
        event = new Conference("concierto", "Concierto", "owner");
        event.setTicketSigningMode("ORGANIZER");
        event.setSeatingMode("SEATED");
        conferences.save(event);
        a1 = new VenueSeat(event.getUuid(), "Fila A · 1", .1, .1);
        a2 = new VenueSeat(event.getUuid(), "Fila A · 2", .2, .1);
        seats.save(a1);
        seats.save(a2);
        final EventTypeRepository eventTypes = mock(EventTypeRepository.class);
        when(eventTypes.findByKey("conference")).thenReturn(Optional.of(new EventType("conference", "Conferencia", null,
                Set.of(EventCapability.TICKETING_GENERAL, EventCapability.TICKETING_SEATED))));
        useCase = new TicketUseCase(conferences, eventTypes, tickets, mock(ConferenceMembershipRepository.class),
                mock(EmailPort.class), "", reservations);
        useCase.configureVenueSeats(seats);
    }

    private static User verifiedUser(final String uuid, final String email) {
        final User user = mock(User.class);
        when(user.getUuid()).thenReturn(uuid);
        when(user.getEmail()).thenReturn(email);
        when(user.isEmailVerified()).thenReturn(true);
        return user;
    }

    @Test
    void secondTicketForTheSameSeatIsRejected() {
        final Ticket first = useCase.issue(event.getUuid(), "owner", "ana@example.test", a1.getUuid());

        assertEquals("Fila A · 1", first.getSeatLabel());
        assertEquals("seat_already_taken", assertThrows(IllegalStateException.class,
                () -> useCase.issue(event.getUuid(), "owner", "beto@example.test", a1.getUuid())).getMessage());
    }

    @Test
    void databaseRejectsTwoActiveTicketsOnOneSeatEvenWithoutTheUseCaseCheck() {
        tickets.insert(new Ticket(event.getUuid(), "owner", null, a1.getUuid()));

        final RuntimeException duplicate = assertThrows(RuntimeException.class,
                () -> tickets.insert(new Ticket(event.getUuid(), "owner", null, a1.getUuid())));
        assertTrue(String.valueOf(duplicate.getMessage()).contains("UNIQUE constraint failed"), duplicate.getMessage());
    }

    @Test
    void revokedTicketFreesItsSeat() {
        final Ticket first = useCase.issue(event.getUuid(), "owner", null, a1.getUuid());
        useCase.revoke(event.getUuid(), first.getUuid(), "owner");

        final Ticket second = useCase.issue(event.getUuid(), "owner", null, a1.getUuid());

        assertEquals(a1.getUuid(), second.getSeatUuid());
    }

    @Test
    void seatFromAnotherEventIsRejected() {
        final Conference other = new Conference("otro", "Otro", "owner");
        other.setTicketSigningMode("ORGANIZER");
        conferences.save(other);
        final VenueSeat foreign = new VenueSeat(other.getUuid(), "B1", .5, .5);
        seats.save(foreign);

        assertEquals("seat_not_found", assertThrows(IllegalArgumentException.class,
                () -> useCase.issue(event.getUuid(), "owner", null, foreign.getUuid())).getMessage());
        assertEquals("seat_not_found", assertThrows(IllegalArgumentException.class,
                () -> useCase.issue(event.getUuid(), "owner", null, "no-existe")).getMessage());
    }

    @Test
    void seatMapMarksSeatsHeldByTicketsAsOccupied() {
        useCase.issue(event.getUuid(), "owner", null, a1.getUuid());
        final var seatMap = new GetConferenceSeatMapUseCase(seats, reservations);
        seatMap.configureOccupiedSeats(useCase::occupiedSeatUuids);

        final var view = seatMap.execute(event.getUuid());

        assertTrue(view.stream().filter(s -> s.uuid().equals(a1.getUuid())).findFirst().orElseThrow().occupied());
        assertFalse(view.stream().filter(s -> s.uuid().equals(a2.getUuid())).findFirst().orElseThrow().occupied());
    }

    @Test
    void ticketIsRejectedForASeatHeldByALegacyReservation() {
        reservations.insertNew(new Reservation(event.getUuid(), "legado", a1.getUuid()));

        assertEquals("seat_already_taken", assertThrows(IllegalStateException.class,
                () -> useCase.issue(event.getUuid(), "owner", null, a1.getUuid())).getMessage());
    }

    @Test
    void venueMapCannotDropASeatThatHasATicket() {
        useCase.issue(event.getUuid(), "owner", null, a1.getUuid());
        final var define = new DefineVenueSeatsUseCase(conferences, seats, reservations);
        define.configureOccupiedSeats(useCase::occupiedSeatUuids);

        assertEquals("seat_has_active_reservation", assertThrows(IllegalStateException.class,
                () -> define.execute(event.getUuid(), "owner",
                        List.of(new DefineVenueSeatsUseCase.SeatInput(a2.getUuid(), "Fila A · 2", .2, .1)))).getMessage());
    }

    @Test
    void attendeeChoosingASeatGetsOneProtectedTicketWithThatSeat() {
        final User ana = verifiedUser("ana", "ana@example.test");

        final Ticket ticket = useCase.requestSeat(event.getUuid(), ana, a2.getUuid());
        final Ticket again = useCase.requestSeat(event.getUuid(), ana, a1.getUuid());

        assertEquals(a2.getUuid(), ticket.getSeatUuid());
        assertEquals("Fila A · 2", ticket.getSeatLabel());
        assertTrue(ticket.isDeviceProtected());
        assertEquals(ticket.getUuid(), again.getUuid(), "pedir otro asiento devuelve el boleto que ya tiene");
        assertEquals(1, tickets.findByConference(event.getUuid()).size());
        assertTrue(reservations.findByConference(event.getUuid()).isEmpty(), "no crea reservas heredadas");
    }

    @Test
    void attendeeNeedsAVerifiedEmailToChooseASeat() {
        final User unverified = mock(User.class);
        when(unverified.getUuid()).thenReturn("sin-verificar");
        when(unverified.getEmail()).thenReturn("x@example.test");

        assertEquals("verified_email_required", assertThrows(IllegalStateException.class,
                () -> useCase.requestSeat(event.getUuid(), unverified, a1.getUuid())).getMessage());
    }

    @Test
    void seatedBatchTakesTheNextFreeSeatsInNaturalOrder() {
        final VenueSeat a10 = new VenueSeat(event.getUuid(), "Fila A · 10", .3, .1);
        seats.save(a10);
        useCase.issue(event.getUuid(), "owner", null, a1.getUuid());

        final List<Ticket> batch = useCase.issueBatchProtected(event.getUuid(), "owner", 2, 1, "ONE_TIME_LINK");

        assertEquals(List.of(a2.getUuid(), a10.getUuid()), batch.stream().map(Ticket::getSeatUuid).toList());
        assertEquals(List.of("Fila A · 2", "Fila A · 10"), batch.stream().map(Ticket::getSeatLabel).toList());
    }

    @Test
    void seatedBatchIssuesNothingWhenThereAreNotEnoughFreeSeats() {
        useCase.issue(event.getUuid(), "owner", null, a1.getUuid());

        assertEquals("not_enough_free_seats", assertThrows(IllegalStateException.class,
                () -> useCase.issueBatchProtected(event.getUuid(), "owner", 2, 1, "ONE_TIME_LINK")).getMessage());
        assertEquals(1, tickets.findByConference(event.getUuid()).size());
    }

    @Test
    void indexIsNotCreatedOverExistingDuplicatesAndTheServiceStillStarts(@TempDir final Path otherDir) throws SQLException {
        final DatabaseManager legacy = new DatabaseManager(otherDir.resolve("legacy.db").toString());
        legacy.initialize();
        try (var conn = legacy.getConnection(); var stmt = conn.createStatement()) {
            stmt.executeUpdate("DROP INDEX idx_tickets_active_seat");
        }
        final var legacyTickets = new SqliteTicketRepository(legacy);
        legacyTickets.insert(new Ticket("evento", "owner", null, "asiento"));
        legacyTickets.insert(new Ticket("evento", "owner", null, "asiento"));

        assertDoesNotThrow(legacy::initialize);
        assertEquals(2, legacyTickets.findByConference("evento").size());
    }
}
