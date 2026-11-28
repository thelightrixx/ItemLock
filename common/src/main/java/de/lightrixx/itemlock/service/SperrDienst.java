package de.lightrixx.itemlock.service;

import de.lightrixx.itemlock.model.Sperre;
import de.lightrixx.itemlock.storage.SperrSpeicher;
import java.io.IOException;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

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

    /** Eine Eventvorlage wird entweder vollständig gespeichert oder überhaupt nicht übernommen. */
    public synchronized void paket(Map<String, Sperre> setzen, Set<String> entfernen, Map<String, Sperre> erwartet) throws IOException {
        setzen = Map.copyOf(setzen); entfernen = Set.copyOf(entfernen); erwartet = Map.copyOf(erwartet);
        var betroffen = new java.util.HashSet<>(setzen.keySet()); betroffen.addAll(entfernen);
        if (betroffen.isEmpty() || betroffen.size() > 5000 || setzen.keySet().stream().anyMatch(entfernen::contains)) throw new IllegalArgumentException("Ungültiges Sperrpaket.");
        var jetzt = uhr.instant();
        for (String typ : betroffen) {
            if (!Objects.equals(aktiv(typ).orElse(null), erwartet.get(typ))) throw new IllegalStateException("Eine Sperre des Pakets wurde inzwischen geändert oder ist abgelaufen.");
            Sperre neu = setzen.get(typ);
            if (neu != null && (!typ.equals(neu.material()) || !neu.aktiv(jetzt))) throw new IllegalArgumentException("Ungültige oder abgelaufene Paketsperre: " + typ);
        }
        var neu = new HashMap<>(aktiveSperren());
        entfernen.forEach(neu::remove); neu.putAll(setzen);
        if (neu.size() > 5000) throw new IllegalArgumentException("Höchstens 5000 aktive Sperren sind erlaubt.");
        veroeffentlichen(neu);
    }

    private void veroeffentlichen(Map<String, Sperre> neu) throws IOException {
        var unveraenderlich = Map.copyOf(neu);
        speicher.speichern(unveraenderlich);
        bestand = unveraenderlich;
    }
}
