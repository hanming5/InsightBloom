package dev.rafex.insightbloom.users.adapters.outbound.sqlite;

import dev.rafex.insightbloom.users.application.usecases.DefineVenueSeatsUseCase;
import dev.rafex.insightbloom.users.application.usecases.GetConferenceSeatMapUseCase;
import dev.rafex.insightbloom.users.domain.model.Conference;
import dev.rafex.insightbloom.users.domain.model.VenueSeat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Zona, fila y número opcionales con texto visible derivado (TASK-REG-0002). */
class VenueSeatZoneRowNumberTest {

    @TempDir Path tempDir;

    @Test
    void structuredFieldsDeriveTheVisibleLabel() {
        assertEquals("Zona Platea · Fila C · Asiento 12", VenueSeat.composeLabel("Platea", "C", "12", "x"));
        assertEquals("Fila C · Asiento 12", VenueSeat.composeLabel(" ", "C", "12", null));
        assertEquals("Mesa 4", VenueSeat.composeLabel(null, "", null, " Mesa 4 "));
    }

    @Test
    void zoneRowAndNumberAreStoredAndShownInTheSeatMap() {
        final DatabaseManager db = new DatabaseManager(tempDir.resolve("users.db").toString());
        db.initialize();
        final var conferences = new SqliteConferenceRepository(db);
        final var seats = new SqliteVenueSeatRepository(db);
        final var reservations = new SqliteReservationRepository(db);
        final Conference event = new Conference("teatro", "Teatro", "owner");
        conferences.save(event);

        final var saved = new DefineVenueSeatsUseCase(conferences, seats, reservations).execute(event.getUuid(), "owner",
                List.of(new DefineVenueSeatsUseCase.SeatInput(null, null, "VIP", "C", "12", .1, .2),
                        new DefineVenueSeatsUseCase.SeatInput(null, "Mesa 4", .3, .4))).orElseThrow();

        final VenueSeat vip = seats.findByUuid(saved.get(0).getUuid()).orElseThrow();
        assertEquals("VIP", vip.getZone());
        assertEquals("C", vip.getRow());
        assertEquals("12", vip.getNumber());
        assertEquals("Zona VIP · Fila C · Asiento 12", vip.getLabel());

        final var map = new GetConferenceSeatMapUseCase(seats, reservations).execute(event.getUuid());
        final var vipView = map.stream().filter(s -> s.uuid().equals(vip.getUuid())).findFirst().orElseThrow();
        final var table = map.stream().filter(s -> s.uuid().equals(saved.get(1).getUuid())).findFirst().orElseThrow();
        assertEquals("Zona VIP · Fila C · Asiento 12", vipView.label());
        assertEquals("C", vipView.row());
        assertEquals("Mesa 4", table.label());
        assertNull(table.zone());
    }

    @Test
    void existingSeatsKeepTheirLabelAfterTheMigration() throws Exception {
        final String path = tempDir.resolve("legacy.db").toString();
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + path); Statement st = c.createStatement()) {
            st.executeUpdate("CREATE TABLE venue_seats (id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT NOT NULL UNIQUE,"
                    + " conference_uuid TEXT NOT NULL, label TEXT NOT NULL, x REAL NOT NULL, y REAL NOT NULL,"
                    + " created_at TEXT NOT NULL)");
            st.executeUpdate("INSERT INTO venue_seats (uuid, conference_uuid, label, x, y, created_at)"
                    + " VALUES ('s1', 'c1', 'A7', 0.1, 0.1, '2026-01-01T00:00:00Z')");
        }
        final DatabaseManager db = new DatabaseManager(path);
        db.initialize();

        final VenueSeat legacy = new SqliteVenueSeatRepository(db).findByUuid("s1").orElseThrow();
        assertEquals("A7", legacy.getLabel());
        assertNull(legacy.getZone());
        assertNull(legacy.getRow());
        assertNull(legacy.getNumber());
    }
}
