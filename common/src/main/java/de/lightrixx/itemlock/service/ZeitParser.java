package de.lightrixx.itemlock.service;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.Instant;
import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Objects;
import java.util.regex.Pattern;

public final class ZeitParser {
    private static final Pattern DAUER = Pattern.compile("([0-9]+)([smhdw])");
    private final Clock uhr;
    private final ZoneId zone;

    public ZeitParser(Clock uhr, ZoneId zone) {
        this.uhr = Objects.requireNonNull(uhr);
        this.zone = Objects.requireNonNull(zone);
    }

    public Optional<Instant> lesen(String eingabe) {
        String wert = Objects.requireNonNull(eingabe).strip().toLowerCase(Locale.ROOT);
        if (wert.isEmpty() || wert.length() > 128) throw ungueltig();
        if (wert.equals("perm")) return Optional.empty();
        Instant jetzt = uhr.instant();
        try {
            var matcher = DAUER.matcher(wert);
            if (matcher.find()) {
                matcher.reset();
                long sekunden = 0;
                int position = 0;
                var einheiten = new HashSet<String>();
                while (matcher.find()) {
                    if (matcher.start() != position || !einheiten.add(matcher.group(2))) throw ungueltig();
                    long faktor = switch (matcher.group(2)) { case "s" -> 1; case "m" -> 60; case "h" -> 3600; case "d" -> 86400; case "w" -> 604800; default -> throw ungueltig(); };
                    sekunden = Math.addExact(sekunden, Math.multiplyExact(Long.parseLong(matcher.group(1)), faktor));
                    position = matcher.end();
                }
                if (position != wert.length() || sekunden <= 0) throw ungueltig();
                return Optional.of(jetzt.plus(Duration.ofSeconds(sekunden)));
            }
            Instant ende;
            if (wert.matches("[0-9]{2}:[0-9]{2}(:[0-9]{2})?")) {
                ende = lokal(LocalDateTime.of(jetzt.atZone(zone).toLocalDate(), LocalTime.parse(wert)));
            } else {
                String datum = eingabe.strip().replace('@', 'T');
                try { ende = OffsetDateTime.parse(datum).toInstant(); }
                catch (DateTimeException ignored) { ende = lokal(LocalDateTime.parse(datum)); }
            }
            if (!ende.isAfter(jetzt)) throw new IllegalArgumentException("Die Endzeit muss in der Zukunft liegen. Für morgen ein Datum angeben.");
            return Optional.of(ende);
        } catch (DateTimeException | ArithmeticException e) {
            throw new IllegalArgumentException("Ungültige Zeit. Beispiele: 30m, 2h30m, 20:00, 2026-11-22T20:00, perm.", e);
        }
    }

    private Instant lokal(LocalDateTime datum) {
        var offsets = zone.getRules().getValidOffsets(datum);
        if (offsets.size() != 1) throw new IllegalArgumentException("Diese Uhrzeit ist wegen der Zeitumstellung nicht eindeutig. Bitte mit UTC-Offset angeben.");
        return datum.toInstant(offsets.getFirst());
    }

    private IllegalArgumentException ungueltig() {
        return new IllegalArgumentException("Ungültige Dauer. Beispiele: 30m, 2h30m, 1d, perm.");
    }
}
