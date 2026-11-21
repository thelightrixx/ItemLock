package de.lightrixx.itemlock.model;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public record Sperre(String material, Instant erstellt, Optional<Instant> ende, String ersteller, String grund) {
    public Sperre {
        material = Objects.requireNonNull(material).toLowerCase(Locale.ROOT);
        if (!material.matches("minecraft:[a-z0-9_]+")) throw new IllegalArgumentException("Ungültiger Itemtyp: " + material);
        Objects.requireNonNull(erstellt);
        Objects.requireNonNull(ende);
        ersteller = Objects.requireNonNull(ersteller).strip();
        grund = Objects.requireNonNull(grund).strip();
        if (ersteller.isEmpty() || ersteller.length() > 128 || grund.length() > 256) throw new IllegalArgumentException("Ungültiger Ersteller oder Grund.");
        if (grund.codePoints().anyMatch(Character::isISOControl) || ersteller.codePoints().anyMatch(Character::isISOControl)) throw new IllegalArgumentException("Steuerzeichen sind nicht erlaubt.");
        if (ende.isPresent() && !ende.get().isAfter(erstellt)) throw new IllegalArgumentException("Das Ende muss nach dem Beginn liegen.");
    }

    public boolean aktiv(Instant jetzt) {
        return ende.isEmpty() || jetzt.isBefore(ende.get());
    }
}
