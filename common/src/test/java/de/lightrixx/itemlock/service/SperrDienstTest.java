package de.lightrixx.itemlock.service;

import de.lightrixx.itemlock.model.Sperre;
import de.lightrixx.itemlock.storage.SperrSpeicher;
import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class SperrDienstTest {
    private static final Instant JETZT = Instant.parse("2026-11-21T12:00:00Z");
    private static Sperre sperre(String typ, Optional<Instant> ende) { return new Sperre("minecraft:" + typ, JETZT, ende, "Test", "Event"); }

    @Test void erstNachErfolgreicherSpeicherungSichtbar() throws Exception {
        var speicher = new Speicher();
        var dienst = new SperrDienst(speicher, Clock.fixed(JETZT, ZoneOffset.UTC));
        var mace = sperre("mace", Optional.empty());
        speicher.fehler = true;
        assertThrows(IOException.class, () -> dienst.setzen(mace, Optional.empty()));
        assertTrue(dienst.aktiveSperren().isEmpty());
        speicher.fehler = false;
        dienst.setzen(mace, Optional.empty());
        assertEquals(mace, dienst.aktiv("minecraft:mace").orElseThrow());
        assertThrows(UnsupportedOperationException.class, () -> dienst.aktiveSperren().clear());
        speicher.fehler = true;
        assertThrows(IOException.class, () -> dienst.entfernen(mace.material(), mace));
        assertTrue(dienst.aktiv(mace.material()).isPresent());
    }
    @Test void neustartUndAblaufOhneTickOderSchreibzugriff() throws Exception {
        var speicher = new Speicher();
        var mace = sperre("mace", Optional.of(JETZT.plusSeconds(30)));
        var dienst = new SperrDienst(speicher, Clock.fixed(JETZT, ZoneOffset.UTC));
        dienst.setzen(mace, Optional.empty());
        var nachNeustart = new SperrDienst(speicher, Clock.fixed(JETZT.plusSeconds(30), ZoneOffset.UTC));
        assertTrue(nachNeustart.aktiv(mace.material()).isEmpty());
        assertTrue(nachNeustart.aktiveSperren().isEmpty());
    }
    @Test void paralleleAdministratorenUeberschreibenSichNicht() throws Exception {
        var dienst = new SperrDienst(new Speicher(), Clock.fixed(JETZT, ZoneOffset.UTC));
        var alt = sperre("mace", Optional.empty());
        dienst.setzen(alt, Optional.empty());
        var neu = sperre("mace", Optional.of(JETZT.plusSeconds(60)));
        assertThrows(IllegalStateException.class, () -> dienst.setzen(neu, Optional.empty()));
        dienst.setzen(neu, Optional.of(alt));
        assertThrows(IllegalStateException.class, () -> dienst.entfernen(alt.material(), alt));
        dienst.entfernen(neu.material(), neu);
        assertTrue(dienst.aktiveSperren().isEmpty());
    }
    private static final class Speicher implements SperrSpeicher {
        private Map<String, Sperre> inhalt = Map.of();
        private boolean fehler;
        public Map<String, Sperre> laden() { return inhalt; }
        public void speichern(Map<String, Sperre> neu) throws IOException {
            if (fehler) throw new IOException("simulierter Schreibfehler");
            inhalt = Map.copyOf(neu);
        }
    }

    @Test void paketBleibtBeiKonfliktUndSchreibfehlerVollstaendigUnveraendert() throws Exception {
        var speicher = new Speicher();
        var dienst = new SperrDienst(speicher, Clock.fixed(JETZT, ZoneOffset.UTC));
        var mace = sperre("mace", Optional.empty()); var elytra = sperre("elytra", Optional.empty());
        speicher.fehler = true;
        assertThrows(IOException.class, () -> dienst.paket(Map.of(mace.material(), mace, elytra.material(), elytra), Set.of(), Map.of()));
        assertTrue(dienst.aktiveSperren().isEmpty());
        speicher.fehler = false;
        dienst.paket(Map.of(mace.material(), mace, elytra.material(), elytra), Set.of(), Map.of());
        assertEquals(2, new SperrDienst(speicher, Clock.fixed(JETZT, ZoneOffset.UTC)).aktiveSperren().size());
        assertThrows(IllegalStateException.class, () -> dienst.paket(Map.of(), Set.of(mace.material(), elytra.material()), Map.of(mace.material(), mace)));
        assertEquals(2, dienst.aktiveSperren().size());
        speicher.fehler = true;
        assertThrows(IOException.class, () -> dienst.paket(Map.of(), Set.of(mace.material(), elytra.material()), dienst.aktiveSperren()));
        assertEquals(2, dienst.aktiveSperren().size());
        speicher.fehler = false;
        dienst.paket(Map.of(), Set.of(mace.material(), elytra.material()), dienst.aktiveSperren());
        assertTrue(dienst.aktiveSperren().isEmpty());
    }
}
