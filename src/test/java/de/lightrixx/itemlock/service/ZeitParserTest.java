package de.lightrixx.itemlock.service;

import org.junit.jupiter.api.Test;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class ZeitParserTest {
    private final Clock uhr = Clock.fixed(Instant.parse("2026-11-21T12:00:00Z"), ZoneOffset.UTC);
    private final ZeitParser parser = new ZeitParser(uhr, ZoneId.of("Europe/Berlin"));

    @Test void zusammengesetzteDauerUndPermanent() {
        assertEquals(Instant.parse("2026-11-21T14:30:00Z"), parser.lesen("2h30m").orElseThrow());
        assertEquals(Instant.parse("2026-11-28T12:00:00Z"), parser.lesen("1w").orElseThrow());
        assertTrue(parser.lesen("perm").isEmpty());
    }
    @Test void uhrzeitDatumUndOffset() {
        assertEquals(Instant.parse("2026-11-21T19:00:00Z"), parser.lesen("20:00").orElseThrow());
        assertEquals(Instant.parse("2026-11-22T19:00:00Z"), parser.lesen("2026-11-22T20:00").orElseThrow());
        assertEquals(Instant.parse("2026-11-22T18:00:00Z"), parser.lesen("2026-11-22T20:00+02:00").orElseThrow());
    }
    @Test void ungueltigeDauernUndVergangenheit() {
        for (String wert : new String[]{"0m", "-1m", "1h1h", "1hXYZ", "999999999999999999999d", "gar nichts", "12:00", "2020-01-01T20:00"}) {
            assertThrows(IllegalArgumentException.class, () -> parser.lesen(wert), wert);
        }
    }
    @Test void zeitumstellungWirdNichtStillschweigendGeraten() {
        var frueh = new ZeitParser(Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC), ZoneId.of("Europe/Berlin"));
        assertThrows(IllegalArgumentException.class, () -> frueh.lesen("2026-03-29T02:30"));
        assertThrows(IllegalArgumentException.class, () -> frueh.lesen("2026-10-25T02:30"));
        assertEquals(Instant.parse("2026-10-25T01:30:00Z"), frueh.lesen("2026-10-25T02:30+01:00").orElseThrow());
    }
    @Test void leereUndUebergrosseEingabenWerdenAbgewiesen() {
        for (String wert : new String[]{"", "   ", "1".repeat(129) + "s"}) {
            assertThrows(IllegalArgumentException.class, () -> parser.lesen(wert));
        }
    }
    @Test void einheitlicherZeitpunktAuchBeiMitternachtswechsel() {
        var tickend = new Clock() {
            private Instant jetzt = Instant.parse("2026-11-21T22:59:59Z");
            @Override public ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(ZoneId zone) { return this; }
            @Override public Instant instant() { var stand = jetzt; jetzt = jetzt.plusSeconds(2); return stand; }
        };
        var parser = new ZeitParser(tickend, ZoneId.of("Europe/Berlin"));
        assertEquals(Instant.parse("2026-11-21T23:00:00Z"), parser.lesen("2026-11-22T00:00").orElseThrow());
    }
}
