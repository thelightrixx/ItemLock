package de.lightrixx.itemlock.paper.storage;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

public final class YamlDatei {
    private static final int MAX_BYTES = 2 * 1024 * 1024;
    private YamlDatei() { }

    public static YamlConfiguration lesen(Path pfad) throws IOException {
        if (Files.size(pfad) > MAX_BYTES) throw new IOException("YAML-Datei ist größer als 2 MiB: " + pfad);
        return parsen(Files.readString(pfad), pfad.toString());
    }

    public static YamlConfiguration parsen(String inhalt, String quelle) throws IOException {
        try {
            var optionen = new LoaderOptions();
            optionen.setAllowDuplicateKeys(false);
            optionen.setCodePointLimit(2 * 1024 * 1024);
            new Yaml(new SafeConstructor(optionen)).load(inhalt);
            var yaml = new YamlConfiguration();
            yaml.loadFromString(inhalt);
            return yaml;
        } catch (InvalidConfigurationException | YAMLException e) {
            throw new IOException("Ungültiges YAML: " + quelle, e);
        }
    }

    public static void speichern(Path pfad, String inhalt) throws IOException {
        speichern(pfad, inhalt, (quelle, ziel) -> Files.move(quelle, ziel, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING));
    }

    static void speichern(Path pfad, String inhalt, Austausch austausch) throws IOException {
        byte[] bytes = inhalt.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_BYTES) throw new IOException("YAML-Datei würde größer als 2 MiB; bisheriger Stand und Sicherung bleiben erhalten: " + pfad);
        Files.createDirectories(pfad.toAbsolutePath().getParent());
        if (Files.exists(pfad)) atomar(pfad.resolveSibling(pfad.getFileName() + ".bak"), Files.readAllBytes(pfad), austausch);
        atomar(pfad, bytes, austausch);
    }

    private static void atomar(Path ziel, byte[] bytes, Austausch austausch) throws IOException {
        Path temp = Files.createTempFile(ziel.toAbsolutePath().getParent(), ziel.getFileName().toString(), ".tmp");
        try {
            try (var kanal = FileChannel.open(temp, StandardOpenOption.WRITE)) {
                var puffer = ByteBuffer.wrap(bytes);
                while (puffer.hasRemaining()) kanal.write(puffer);
                kanal.force(true);
            }
            ersetzen(temp, ziel, austausch);
        } catch (IOException | RuntimeException e) {
            try { Files.deleteIfExists(temp); } catch (IOException aufraeumen) { e.addSuppressed(aufraeumen); }
            throw e;
        }
    }

    private static void ersetzen(Path quelle, Path ziel, Austausch austausch) throws IOException {
        for (int versuch = 1; ; versuch++) {
            try { austausch.ersetzen(quelle, ziel); return; }
            catch (AccessDeniedException e) {
                if (versuch == 10) throw e;
                try { Thread.sleep(25); }
                catch (InterruptedException unterbrochen) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Dateiaustausch unterbrochen: " + ziel, unterbrochen);
                }
            }
        }
    }

    @FunctionalInterface interface Austausch { void ersetzen(Path quelle, Path ziel) throws IOException; }
}
