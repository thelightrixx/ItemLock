package de.lightrixx.itemlock.paper.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class YamlSchreibgrenzeTest {
    @Test void zuGrosseUtf8DatenVeraendernWederDateiNochVorgaenger(@TempDir Path directory) throws Exception {
        var file = directory.resolve("test.yml");
        YamlDatei.speichern(file, "wert: erster\n");
        YamlDatei.speichern(file, "wert: zweiter\n");
        String old = Files.readString(file), backup = Files.readString(directory.resolve("test.yml.bak"));
        String tooLarge = "wert: " + "ä".repeat(1024 * 1024);
        assertThrows(IOException.class, () -> YamlDatei.speichern(file, tooLarge));
        assertEquals(old, Files.readString(file)); assertEquals(backup, Files.readString(directory.resolve("test.yml.bak")));
        assertEquals("zweiter", YamlDatei.lesen(file).getString("wert"));
    }
}
