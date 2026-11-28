package de.lightrixx.itemlock.paper.config;

import de.lightrixx.itemlock.paper.storage.YamlDatei;
import de.lightrixx.itemlock.service.ZeitParser;
import org.bukkit.Material;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.IOException;
import java.time.Clock;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SperrVorlagen {
    public record Vorlage(String name, String beschreibung, String dauer, String grund, List<Material> items) {
        public Vorlage { items = List.copyOf(items); }
    }
    private SperrVorlagen() {}
    public static Map<String, Vorlage> laden(JavaPlugin plugin, ZoneId zone) throws IOException {
        var path = plugin.getDataFolder().toPath().resolve("config/presets.yml");
        if (!java.nio.file.Files.exists(path)) plugin.saveResource("config/presets.yml", false);
        var yaml = YamlDatei.lesen(path);
        var presets = yaml.getConfigurationSection("vorlagen");
        if (presets == null) throw new IOException("Abschnitt vorlagen fehlt in presets.yml.");
        if (presets.getKeys(false).size() > 64) throw new IOException("Höchstens 64 Eventvorlagen sind erlaubt.");
        var result = new LinkedHashMap<String, Vorlage>();
        try {
            for (String name : presets.getKeys(false)) {
                String base = "vorlagen." + name;
                if (!name.matches("[a-z][a-z0-9_-]{0,31}") || !yaml.isConfigurationSection(base)) throw new IllegalArgumentException("Ungültiger Vorlagenname: " + name);
                Object description = yaml.get(base + ".beschreibung", name), duration = yaml.get(base + ".dauer", "2h"), reason = yaml.get(base + ".grund", name);
                if (!(description instanceof String text) || text.length() > 120 || !(duration instanceof String time) || !(reason instanceof String grund) || grund.length() > 256) throw new IllegalArgumentException("Ungültige Texte in " + name);
                if (text.codePoints().anyMatch(Character::isISOControl) || grund.codePoints().anyMatch(Character::isISOControl)) throw new IllegalArgumentException("Steuerzeichen in " + name);
                if (!time.matches("(?i)perm|([0-9]+[smhdw])+")) throw new IllegalArgumentException("Vorlagen verwenden eine Dauer wie 2h oder perm: " + name);
                new ZeitParser(Clock.systemUTC(), zone).lesen(time);
                if (!(yaml.get(base + ".items") instanceof List<?> names) || names.isEmpty() || names.size() > 256) throw new IllegalArgumentException("1–256 Items erwartet: " + name);
                var materials = new java.util.ArrayList<Material>();
                for (Object raw : names) {
                    if (!(raw instanceof String item)) throw new IllegalArgumentException("Itemname als Text erwartet: " + name);
                    var material = Material.matchMaterial(item);
                    if (material == null || !material.isItem() || material.isAir() || material.isLegacy() || materials.contains(material)) throw new IllegalArgumentException("Ungültiges oder doppeltes Item in " + name + ": " + item);
                    materials.add(material);
                }
                result.put(name, new Vorlage(name, text, time, grund, materials));
            }
            return Map.copyOf(result);
        } catch (RuntimeException failure) { throw new IOException("Ungültige Eventvorlage: " + failure.getMessage(), failure); }
    }
}
