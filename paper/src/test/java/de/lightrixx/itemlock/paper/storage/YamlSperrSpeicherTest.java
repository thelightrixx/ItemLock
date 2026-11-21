package de.lightrixx.itemlock.paper.storage;

import de.lightrixx.itemlock.model.Sperre;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class YamlSperrSpeicherTest {
    @TempDir Path ordner;
    @Test void neustartUnicodeUndVorgaengersicherung() throws Exception {
        var pfad = ordner.resolve("sperren.yml");
        var speicher = new YamlSperrSpeicher(pfad);
        assertTrue(speicher.laden().isEmpty());
        var sperre = new Sperre("minecraft:mace", Instant.parse("2026-11-21T12:00:00Z"), Optional.empty(), "Admin", "Für das Brücken-Event");
        speicher.speichern(Map.of(sperre.material(), sperre));
        assertEquals(Map.of(sperre.material(), sperre), new YamlSperrSpeicher(pfad).laden());
        String vorher = Files.readString(pfad);
        speicher.speichern(Map.of());
        assertEquals(vorher, Files.readString(ordner.resolve("sperren.yml.bak")));
        assertTrue(new YamlSperrSpeicher(pfad).laden().isEmpty());
    }
    @Test void beschaedigteDateienWerdenErhalten() throws Exception {
        var pfad = ordner.resolve("sperren.yml");
        for (String inhalt : List.of("format: 1\nformat: 1\nsperren: []\n", "format: 2\nsperren: []\n", "format: 1\nsperren: kaputt\n", "format: [\n")) {
            Files.writeString(pfad, inhalt);
            assertThrows(IOException.class, () -> new YamlSperrSpeicher(pfad).laden());
            assertEquals(inhalt, Files.readString(pfad));
        }
    }
    @Test void fehlendeHauptdateiWirdNichtAlsLeererBestandInterpretiert() throws Exception {
        Files.writeString(ordner.resolve("sperren.yml.bak"), "format: 1\nsperren: []\n");
        assertThrows(IOException.class, () -> new YamlSperrSpeicher(ordner.resolve("sperren.yml")).laden());
        assertFalse(Files.exists(ordner.resolve("sperren.yml")));
    }
    @Test void doppelteRegelnUndUngueltigeDatenWerdenAbgewiesen() throws Exception {
        var pfad = ordner.resolve("sperren.yml");
        String eintrag = "  - material: minecraft:mace\n    erstellt: '2026-11-21T12:00:00Z'\n    ende: perm\n    ersteller: Admin\n    grund: Event\n";
        Files.writeString(pfad, "format: 1\nsperren:\n" + eintrag + eintrag);
        assertThrows(IOException.class, () -> new YamlSperrSpeicher(pfad).laden());
        Files.writeString(pfad, "format: 1\nsperren:\n" + eintrag.replace("ende: perm", "ende: kaputt"));
        assertThrows(IOException.class, () -> new YamlSperrSpeicher(pfad).laden());
    }
    @Test void keineTemporaerenDateienNachErsetzfehler() throws Exception {
        var pfad = Files.createDirectory(ordner.resolve("sperren.yml"));
        Files.writeString(pfad.resolve("erhalten.txt"), "behalten");
        assertThrows(IOException.class, () -> YamlDatei.speichern(pfad, "neu"));
        assertEquals("behalten", Files.readString(pfad.resolve("erhalten.txt")));
        try (var dateien = Files.list(ordner)) { assertEquals(1, dateien.count()); }
    }
    @Test void kurzzeitigeWindowsDateisperreWirdUeberstanden() throws Exception {
        var pfad = ordner.resolve("sperren.yml");
        YamlDatei.speichern(pfad, "vorher");
        var versuche = new java.util.concurrent.atomic.AtomicInteger();
        YamlDatei.speichern(pfad, "nachher", (quelle, ziel) -> {
            if (ziel.equals(pfad) && versuche.incrementAndGet() <= 2) throw new AccessDeniedException(ziel.toString());
            Files.move(quelle, ziel, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        });
        assertTrue(versuche.get() >= 3 && versuche.get() <= 10);
        assertEquals("nachher", Files.readString(pfad));
        assertEquals("vorher", Files.readString(ordner.resolve("sperren.yml.bak")));
        try (var dateien = Files.list(ordner)) { assertEquals(2, dateien.count()); }
    }
    @Test void dauerhafteDateisperreBleibtEinFehlerUndErhaeltDenAltbestand() throws Exception {
        var pfad = ordner.resolve("sperren.yml");
        YamlDatei.speichern(pfad, "vorher");
        var versuche = new java.util.concurrent.atomic.AtomicInteger();
        assertThrows(AccessDeniedException.class, () -> YamlDatei.speichern(pfad, "nachher", (quelle, ziel) -> {
            if (ziel.equals(pfad)) { versuche.incrementAndGet(); throw new AccessDeniedException(ziel.toString()); }
            Files.move(quelle, ziel, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        }));
        assertEquals(10, versuche.get());
        assertEquals("vorher", Files.readString(pfad));
        try (var dateien = Files.list(ordner)) { assertEquals(2, dateien.count()); }
    }
}
