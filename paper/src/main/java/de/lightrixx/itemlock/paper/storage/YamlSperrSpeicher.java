package de.lightrixx.itemlock.paper.storage;

import de.lightrixx.itemlock.model.Sperre;
import de.lightrixx.itemlock.storage.SperrSpeicher;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;

public final class YamlSperrSpeicher implements SperrSpeicher {
    private final Path pfad;
    public YamlSperrSpeicher(Path pfad) { this.pfad = pfad; }

    @Override public Map<String, Sperre> laden() throws IOException {
        if (!Files.exists(pfad)) {
            if (Files.exists(pfad.resolveSibling(pfad.getFileName() + ".bak"))) throw new IOException("Sperrdatei fehlt, aber Sicherung vorhanden: " + pfad);
            speichern(Map.of());
            return Map.of();
        }
        var yaml = YamlDatei.lesen(pfad);
        if (!Integer.valueOf(1).equals(yaml.get("format")) || !(yaml.get("sperren") instanceof List<?> liste)) throw new IOException("Ungültiges Sperrformat: " + pfad);
        if (liste.size() > 5000) throw new IOException("Zu viele Sperren: " + pfad);
        var ergebnis = new HashMap<String, Sperre>();
        try {
            for (Object wert : liste) {
                if (!(wert instanceof Map<?, ?> eintrag)) throw new IllegalArgumentException("Sperre ist kein Objekt.");
                var ende = text(eintrag, "ende");
                var sperre = new Sperre(text(eintrag, "material"), Instant.parse(text(eintrag, "erstellt")),
                        ende.equals("perm") ? Optional.empty() : Optional.of(Instant.parse(ende)), text(eintrag, "ersteller"), text(eintrag, "grund"));
                if (ergebnis.putIfAbsent(sperre.material(), sperre) != null) throw new IllegalArgumentException("Doppelter Itemtyp: " + sperre.material());
            }
        } catch (RuntimeException e) { throw new IOException("Ungültiger Sperrbestand: " + pfad, e); }
        return Map.copyOf(ergebnis);
    }

    private String text(Map<?, ?> daten, String key) {
        if (!(daten.get(key) instanceof String wert)) throw new IllegalArgumentException("Textfeld fehlt: " + key);
        return wert;
    }

    @Override public void speichern(Map<String, Sperre> sperren) throws IOException {
        var yaml = new YamlConfiguration();
        yaml.set("format", 1);
        var liste = sperren.values().stream().sorted(Comparator.comparing(Sperre::material)).map(s -> {
            var daten = new LinkedHashMap<String, Object>();
            daten.put("material", s.material()); daten.put("erstellt", s.erstellt().toString());
            daten.put("ende", s.ende().map(Instant::toString).orElse("perm"));
            daten.put("ersteller", s.ersteller()); daten.put("grund", s.grund());
            return daten;
        }).toList();
        yaml.set("sperren", liste);
        YamlDatei.speichern(pfad, yaml.saveToString());
    }
}
