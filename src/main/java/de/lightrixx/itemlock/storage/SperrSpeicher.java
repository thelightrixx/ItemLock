package de.lightrixx.itemlock.storage;

import de.lightrixx.itemlock.model.Sperre;
import java.io.IOException;
import java.util.Map;

public interface SperrSpeicher {
    Map<String, Sperre> laden() throws IOException;
    void speichern(Map<String, Sperre> sperren) throws IOException;
}
