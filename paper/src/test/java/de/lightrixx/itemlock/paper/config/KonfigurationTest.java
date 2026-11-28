package de.lightrixx.itemlock.paper.config;

import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.Material;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import org.mockito.MockedStatic;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class KonfigurationTest {
    @TempDir Path ordner;
    private final JavaPlugin plugin = mock(JavaPlugin.class);
    private MockedStatic<Material> materialien;

    @BeforeEach void vorbereiten() throws Exception {
        var platzhalter = mock(Material.class);
        when(platzhalter.isItem()).thenReturn(true);
        materialien = mockStatic(Material.class);
        materialien.when(() -> Material.matchMaterial("GRAY_STAINED_GLASS_PANE")).thenReturn(platzhalter);
        materialien.when(() -> Material.matchMaterial("mace")).thenReturn(platzhalter);
        var elytra = mock(Material.class);
        when(elytra.isItem()).thenReturn(true);
        materialien.when(() -> Material.matchMaterial("elytra")).thenReturn(elytra);
        when(plugin.getDataFolder()).thenReturn(ordner.toFile());
        when(plugin.getResource(anyString())).thenAnswer(a -> getClass().getClassLoader().getResourceAsStream(a.getArgument(0)));
        Files.createDirectories(ordner.resolve("config"));
        for (String name : new String[]{"general.yml", "gui.yml", "messages.yml", "presets.yml"}) {
            try (var quelle = getClass().getClassLoader().getResourceAsStream("config/" + name)) {
                Files.copy(quelle, ordner.resolve("config/" + name));
            }
        }
    }

    @AfterEach void aufraeumen() { materialien.close(); }

    @Test void ausgelieferteKonfigurationIstVollstaendigUndUnveraenderlich() throws Exception {
        var daten = Konfiguration.laden(plugin);
        assertEquals(ZoneId.of("Europe/Berlin"), daten.zone());
        assertEquals(6, daten.gui().dauern().size());
        assertTrue(daten.texte().containsKey("sperre.gesetzt"));
        assertThrows(UnsupportedOperationException.class, () -> daten.texte().clear());
    }

    @Test void doppelteSlotsWerdenVorDerUebernahmeAbgewiesen() throws Exception {
        aendern("gui.yml", "grund: 30", "grund: 28");
        assertThrows(IOException.class, () -> Konfiguration.laden(plugin));
    }

    @Test void ungueltigeZoneUndGrenzwerteWerdenAbgewiesen() throws Exception {
        aendern("general.yml", "Europe/Berlin", "Keine/Zone");
        assertThrows(IOException.class, () -> Konfiguration.laden(plugin));
        aendern("general.yml", "Keine/Zone", "Europe/Berlin");
        aendern("general.yml", "hinweis-abstand-ms: 1000", "hinweis-abstand-ms: 60001");
        assertThrows(IOException.class, () -> Konfiguration.laden(plugin));
    }

    @Test void fehlendeNachrichtenUndDoppelteYamlSchluesselSindFehler() throws Exception {
        aendern("messages.yml", "kein-grund:", "anderer-schluessel:");
        assertThrows(IOException.class, () -> Konfiguration.laden(plugin));
        aendern("messages.yml", "anderer-schluessel:", "kein-grund:");
        Files.writeString(ordner.resolve("config/general.yml"), "zeitzone: UTC\nzeitzone: Europe/Berlin\nhinweis-abstand-ms: 1000\n");
        assertThrows(IOException.class, () -> Konfiguration.laden(plugin));
    }

    @Test void standardDauerIstFuerBestehendeDateienOptionalUndWirdGeprueft() throws Exception {
        var pfad = ordner.resolve("config/general.yml");
        Files.writeString(pfad, Files.readString(pfad).replace("standard-dauer: 2h\n", ""));
        assertEquals("2h", Konfiguration.laden(plugin).standardDauer());
        aendern("general.yml", "hinweis-abstand-ms: 1000", "hinweis-abstand-ms: 1000\nstandard-dauer: perm");
        assertThrows(IOException.class, () -> Konfiguration.laden(plugin));
        aendern("general.yml", "standard-dauer: perm", "standard-dauer: 2x");
        assertThrows(IOException.class, () -> Konfiguration.laden(plugin));
    }

    private void aendern(String datei, String vorher, String nachher) throws IOException {
        Path pfad = ordner.resolve("config/" + datei);
        Files.writeString(pfad, Files.readString(pfad).replace(vorher, nachher));
    }

    @Test void vorlagenWerdenVollstaendigGeprueftUndNeueTexteBleibenOptional() throws Exception {
        var nachrichten = ordner.resolve("config/messages.yml");
        String original = Files.readString(nachrichten);
        Files.writeString(nachrichten, original.substring(0, original.indexOf("version: 'ItemLock")));
        var daten = Konfiguration.laden(plugin);
        assertEquals(2, daten.vorlagen().size());
        assertTrue(daten.texte().containsKey("vorlage.vorschau"));
        aendern("presets.yml", "- mace", "- kein_item");
        assertThrows(IOException.class, () -> Konfiguration.laden(plugin));
        aendern("presets.yml", "- kein_item", "- mace\n      - mace");
        assertThrows(IOException.class, () -> Konfiguration.laden(plugin));
    }
}
