package dev.rafex.insightbloom.users.domain.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Asiento del recinto. {@code zone}, {@code row} y {@code number} son opcionales: si alguno está
 * presente, el texto visible ({@link #getLabel()}) se deriva de ellos ("Zona A · Fila C · Asiento 12");
 * si no, se conserva el label libre (asientos existentes). El UUID siempre acompaña al texto visible.
 */
public class VenueSeat {
    private final String uuid;
    private final String conferenceUuid;
    private final String label;
    private final String zone;
    private final String row;
    private final String number;
    private final double x; // 0.0-1.0 relativo al ancho de la imagen del recinto
    private final double y; // 0.0-1.0 relativo al alto de la imagen del recinto
    private final Instant createdAt;

    public VenueSeat(final String conferenceUuid, final String label, final double x, final double y) {
        this(UUID.randomUUID().toString(), conferenceUuid, label, null, null, null, x, y, Instant.now());
    }

    public VenueSeat(final String uuid, final String conferenceUuid, final String label, final double x,
                      final double y, final Instant createdAt) {
        this(uuid, conferenceUuid, label, null, null, null, x, y, createdAt);
    }

    public VenueSeat(final String uuid, final String conferenceUuid, final String label, final String zone,
                      final String row, final String number, final double x, final double y,
                      final Instant createdAt) {
        this.uuid = uuid;
        this.conferenceUuid = conferenceUuid;
        this.zone = clean(zone);
        this.row = clean(row);
        this.number = clean(number);
        this.label = composeLabel(this.zone, this.row, this.number, label);
        this.x = x;
        this.y = y;
        this.createdAt = createdAt;
    }

    /** Texto visible: estructurado si hay zona, fila o número; si no, el label libre. */
    public static String composeLabel(final String zone, final String row, final String number,
                                      final String fallback) {
        final List<String> parts = new ArrayList<>();
        if (clean(zone) != null) parts.add("Zona " + clean(zone));
        if (clean(row) != null) parts.add("Fila " + clean(row));
        if (clean(number) != null) parts.add("Asiento " + clean(number));
        if (!parts.isEmpty()) return String.join(" · ", parts);
        final String free = clean(fallback);
        return free != null ? free : "";
    }

    private static String clean(final String value) {
        if (value == null) return null;
        final String trimmed = value.trim();
        return trimmed.isEmpty() || "null".equals(trimmed) ? null : trimmed;
    }

    public String getUuid() { return uuid; }
    public String getConferenceUuid() { return conferenceUuid; }
    public String getLabel() { return label; }
    public String getZone() { return zone; }
    public String getRow() { return row; }
    public String getNumber() { return number; }
    public double getX() { return x; }
    public double getY() { return y; }
    public Instant getCreatedAt() { return createdAt; }
}
