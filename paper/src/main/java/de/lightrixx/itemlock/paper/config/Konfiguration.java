package de.lightrixx.itemlock.paper.config;

import de.lightrixx.itemlock.paper.storage.YamlDatei;
import de.lightrixx.itemlock.service.ZeitParser;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

public final class Konfiguration {
    public record Dauer(String wert, int slot) { }
    public record Gui(Material platzhalter, int zeilen, int vorherige, int zurueck, int naechste,
                      Map<String, Integer> haupt, Map<String, Integer> editor, List<Dauer> dauern) { }
    public record Daten(ZoneId zone, long hinweisMillis, Gui gui, Map<String, String> texte, String standardDauer,
                        Map<String, SperrVorlagen.Vorlage> vorlagen) {
        public Daten(ZoneId zone, long hinweisMillis, Gui gui, Map<String, String> texte, String standardDauer) { this(zone, hinweisMillis, gui, texte, standardDauer, Map.of()); }
        public Daten { vorlagen = Map.copyOf(vorlagen); }
    }
    private Konfiguration() { }

    public static Daten laden(JavaPlugin plugin) throws IOException {
        var general = datei(plugin, "general.yml");
        var gui = datei(plugin, "gui.yml");
        var nachrichten = datei(plugin, "messages.yml");
        try {
            ZoneId zone = ZoneId.of(text(general, "zeitzone"));
            int abstand = zahl(general, "hinweis-abstand-ms", 0, 60000);
            String standardDauer = freiwillig(general, "standard-dauer", "2h");
            if (!standardDauer.matches("(?i)([0-9]+[smhdw])+")) throw new IllegalArgumentException("standard-dauer muss eine Dauer wie 30m oder 2h sein (kein perm).");
            new ZeitParser(Clock.systemUTC(), zone).lesen(standardDauer);
            Material platzhalter = Material.matchMaterial(text(gui, "platzhalter"));
            if (platzhalter == null || !platzhalter.isItem() || platzhalter.isAir()) throw new IllegalArgumentException("Ungültiger Platzhalter.");
            int zeilen = zahl(gui, "seiten.zeilen", 3, 6);
            int vorherige = zahl(gui, "seiten.vorherige", (zeilen - 1) * 9, zeilen * 9 - 1);
            int zurueck = zahl(gui, "seiten.zurueck", (zeilen - 1) * 9, zeilen * 9 - 1);
            int naechste = zahl(gui, "seiten.naechste", (zeilen - 1) * 9, zeilen * 9 - 1);
            eindeutig(List.of(vorherige, zurueck, naechste));
            var haupt = slots(gui, "haupt", 27, "katalog", "aktiv", "hand");
            var editor = slots(gui, "editor", 45, "item", "zeit", "grund", "bestaetigen", "entfernen", "zurueck");
            var dauern = new ArrayList<Dauer>();
            for (var eintrag : gui.getMapList("dauern")) {
                if (!(eintrag.get("wert") instanceof String wert) || !(eintrag.get("slot") instanceof Integer slot) || slot < 0 || slot >= 45) throw new IllegalArgumentException("Ungültige Dauer-Schaltfläche.");
                new ZeitParser(Clock.systemUTC(), zone).lesen(wert);
                dauern.add(new Dauer(wert, slot));
            }
            if (dauern.isEmpty() || dauern.size() > 12) throw new IllegalArgumentException("1 bis 12 Dauer-Schaltflächen erwartet.");
            var editorSlots = new ArrayList<>(editor.values());
            dauern.forEach(d -> editorSlots.add(d.slot()));
            eindeutig(editorSlots);
            var texte = new HashMap<String, String>();
            try (var quelle = Objects.requireNonNull(plugin.getResource("config/messages.yml"))) {
                var standard = YamlDatei.parsen(new String(quelle.readAllBytes(), StandardCharsets.UTF_8), "Standardnachrichten");
                for (String key : standard.getKeys(true)) if (standard.isString(key)) {
                    boolean neu = key.startsWith("standard-") || key.startsWith("vorlage.") || key.equals("hilfe.vorlagen") || key.equals("hilfe.verlaengern") || key.equals("version");
                    texte.put(key, neu ? freiwillig(nachrichten, key, standard.getString(key)) : text(nachrichten, key));
                }
            }
            return new Daten(zone, abstand, new Gui(platzhalter, zeilen, vorherige, zurueck, naechste, haupt, editor, List.copyOf(dauern)), Map.copyOf(texte), standardDauer, SperrVorlagen.laden(plugin, zone));
        } catch (IllegalArgumentException | DateTimeException | NullPointerException e) { throw new IOException("Ungültige ItemLock-Konfiguration: " + e.getMessage(), e); }
    }

    private static YamlConfiguration datei(JavaPlugin plugin, String name) throws IOException {
        var pfad = plugin.getDataFolder().toPath().resolve("config").resolve(name);
        if (!java.nio.file.Files.exists(pfad)) plugin.saveResource("config/" + name, false);
        return YamlDatei.lesen(pfad);
    }
    private static String text(YamlConfiguration yaml, String key) {
        if (!(yaml.get(key) instanceof String wert) || wert.isBlank()) throw new IllegalArgumentException("Textfeld fehlt: " + key);
        return wert;
    }
    /** Neue Schlüssel bleiben für bestehende Installationen optional; der Standardwert gilt nur, wenn er fehlt. */
    private static String freiwillig(YamlConfiguration yaml, String key, String standard) {
        var wert = yaml.get(key);
        if (wert == null) return standard;
        if (!(wert instanceof String text) || text.isBlank()) throw new IllegalArgumentException("Ungültiger Wert für " + key + ".");
        return text;
    }
    private static int zahl(YamlConfiguration yaml, String key, int min, int max) {
        if (!(yaml.get(key) instanceof Integer wert) || wert < min || wert > max) throw new IllegalArgumentException("Ungültiger Wert für " + key + " (" + min + "–" + max + ").");
        return wert;
    }
    private static Map<String, Integer> slots(YamlConfiguration yaml, String prefix, int groesse, String... namen) {
        var ergebnis = new HashMap<String, Integer>();
        for (String name : namen) ergebnis.put(name, zahl(yaml, prefix + "." + name, 0, groesse - 1));
        eindeutig(ergebnis.values());
        return Map.copyOf(ergebnis);
    }
    private static void eindeutig(Collection<Integer> slots) {
        if (new HashSet<>(slots).size() != slots.size()) throw new IllegalArgumentException("Menüplätze überschneiden sich.");
    }
}
