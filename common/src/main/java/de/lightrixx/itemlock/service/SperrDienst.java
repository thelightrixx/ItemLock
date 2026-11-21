package de.lightrixx.itemlock.service;

import de.lightrixx.itemlock.model.Sperre;
import de.lightrixx.itemlock.storage.SperrSpeicher;
import java.io.IOException;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class SperrDienst {
    private final SperrSpeicher speicher;
    private final Clock uhr;
    private volatile Map<String, Sperre> bestand;

    public SperrDienst(SperrSpeicher speicher, Clock uhr) throws IOException {
        this.speicher = Objects.requireNonNull(speicher);
        this.uhr = Objects.requireNonNull(uhr);
        this.bestand = Map.copyOf(speicher.laden());
    }

    public Optional<Sperre> aktiv(String material) {
        return Optional.ofNullable(bestand.get(material)).filter(s -> s.aktiv(uhr.instant()));
    }

    public Map<String, Sperre> aktiveSperren() {
        var jetzt = uhr.instant();
        var aktiv = new HashMap<String, Sperre>();
        bestand.forEach((typ, sperre) -> { if (sperre.aktiv(jetzt)) aktiv.put(typ, sperre); });
        return Map.copyOf(aktiv);
    }

    public synchronized void setzen(Sperre sperre, Optional<Sperre> erwartet) throws IOException {
        if (!aktiv(sperre.material()).equals(erwartet)) throw new IllegalStateException("Die Sperre wurde inzwischen geändert.");
        if (!sperre.aktiv(uhr.instant())) throw new IllegalArgumentException("Die angegebene Zeit ist bereits abgelaufen.");
        var neu = new HashMap<>(aktiveSperren());
        neu.put(sperre.material(), sperre);
        veroeffentlichen(neu);
    }

    public synchronized void entfernen(String material, Sperre erwartet) throws IOException {
        if (!aktiv(material).equals(Optional.of(erwartet))) throw new IllegalStateException("Die Sperre wurde inzwischen geändert oder ist abgelaufen.");
        var neu = new HashMap<>(aktiveSperren());
        neu.remove(material);
        veroeffentlichen(neu);
    }

    private void veroeffentlichen(Map<String, Sperre> neu) throws IOException {
        var unveraenderlich = Map.copyOf(neu);
        speicher.speichern(unveraenderlich);
        bestand = unveraenderlich;
    }
}
