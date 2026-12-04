package dev.rafex.insightbloom.users.application.usecases;

import dev.rafex.insightbloom.users.domain.model.VenueSeat;
import dev.rafex.insightbloom.users.domain.ports.ConferenceRepository;
import dev.rafex.insightbloom.users.domain.ports.ReservationRepository;
import dev.rafex.insightbloom.users.domain.ports.VenueSeatRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Reemplazo completo del mapa de asientos de una conferencia (organizer-only). */
public class DefineVenueSeatsUseCase {
    private final ConferenceRepository conferenceRepository;
    private final VenueSeatRepository venueSeatRepository;
    private final ReservationRepository reservationRepository;

    public DefineVenueSeatsUseCase(final ConferenceRepository conferenceRepository,
                                    final VenueSeatRepository venueSeatRepository,
                                    final ReservationRepository reservationRepository) {
        this.conferenceRepository = conferenceRepository;
        this.venueSeatRepository = venueSeatRepository;
        this.reservationRepository = reservationRepository;
    }

    private java.util.function.Function<String, Set<String>> occupiedSeats;

    /** Asientos con boleto activo o reserva; sin configurar solo se consideran reservas. */
    public void configureOccupiedSeats(final java.util.function.Function<String, Set<String>> occupiedSeats) {
        this.occupiedSeats = occupiedSeats;
    }

    /** Zona, fila y número son opcionales; si alguno viene, el texto visible se deriva de ellos. */
    public record SeatInput(String uuid, String label, String zone, String row, String number,
                            double x, double y) {
        public SeatInput(final String uuid, final String label, final double x, final double y) {
            this(uuid, label, null, null, null, x, y);
        }
    }

    public Optional<List<VenueSeat>> execute(final String conferenceUuid, final String requestingUserUuid,
                                              final List<SeatInput> seats) {
        return conferenceRepository.findByUuid(conferenceUuid)
                .filter(c -> c.getCreatedByUserUuid().equals(requestingUserUuid))
                .map(c -> {
                    final Set<String> keptUuids = seats.stream()
                            .map(SeatInput::uuid).filter(java.util.Objects::nonNull).collect(Collectors.toSet());
                    final Set<String> reservedSeatUuids = occupiedSeats != null ? occupiedSeats.apply(conferenceUuid)
                            : reservationRepository.findByConference(conferenceUuid)
                            .stream().map(dev.rafex.insightbloom.users.domain.model.Reservation::getSeatUuid)
                            .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
                    final boolean removesReservedSeat = venueSeatRepository.findByConference(conferenceUuid).stream()
                            .map(VenueSeat::getUuid)
                            .anyMatch(uuid -> reservedSeatUuids.contains(uuid) && !keptUuids.contains(uuid));
                    if (removesReservedSeat) {
                        throw new IllegalStateException("seat_has_active_reservation");
                    }
                    venueSeatRepository.deleteByConference(conferenceUuid);
                    final List<VenueSeat> result = seats.stream().map(s -> {
                        final String uuid = s.uuid() != null ? s.uuid() : UUID.randomUUID().toString();
                        final VenueSeat seat = new VenueSeat(uuid, conferenceUuid, s.label(), s.zone(), s.row(), s.number(),
                                s.x(), s.y(), Instant.now());
                        venueSeatRepository.save(seat);
                        return seat;
                    }).toList();
                    return result;
                });
    }
}
