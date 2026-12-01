package de.lightrixx.itemlock.paper;

import de.lightrixx.itemlock.protocol.PaketDienst;
import de.lightrixx.itemlock.model.Sperre;
import de.lightrixx.itemlock.paper.command.ItemLockBefehl;
import de.lightrixx.itemlock.paper.config.*;
import de.lightrixx.itemlock.paper.display.*;
import de.lightrixx.itemlock.paper.gui.*;
import de.lightrixx.itemlock.paper.protection.*;
import de.lightrixx.itemlock.paper.storage.*;
import de.lightrixx.itemlock.service.*;
import de.lightrixx.itemlock.util.StartBanner;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.IOException;
import java.time.Clock;
import java.util.*;
import java.util.concurrent.*;
import static net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed;

public final class ItemLock extends JavaPlugin {
    private de.lightrixx.itemlock.paper.update.PluginUpdater updater;
    private final Clock uhr = Clock.systemUTC();
    private final Set<UUID> bypass = ConcurrentHashMap.newKeySet();
    private final Set<UUID> offeneMenues = ConcurrentHashMap.newKeySet();
    private final Set<UUID> ausruestungsFehler = new HashSet<>();
    private Auftraege auftraege;
    private SperrDienst dienst;
    private Texte texte;
    private SchutzListener schutz;
    private Menues menues;
    private PaketDienst pakete;
    private Map<String, Sperre> letzterStand = Map.of();
    private boolean paketeGeladen;

    @Override public void onLoad() {
        pakete = PaketDienst.erstellen();
        pakete.laden(this);
        paketeGeladen = true;
    }

    @Override public void onEnable() {
        try {
            for (String zeile : StartBanner.zeilen(getPluginMeta().getVersion(), getServer().getName())) {
                getSLF4JLogger().info(zeile);
            }
            if (!paketeGeladen) throw new IllegalStateException("Die eingebettete Paketbibliothek wurde nicht geladen.");
            texte = new Texte(Konfiguration.laden(this));
            dienst = new SperrDienst(new YamlSperrSpeicher(getDataFolder().toPath().resolve("sperren.yml")), uhr);
            auftraege = new Auftraege();
            var originale = new Originale();
            var pruefung = new ItemPruefung(dienst, originale);
            schutz = new SchutzListener(this, pruefung, originale, texte);
            menues = new Menues(this, originale, offeneMenues);
            var platzhalter = new Platzhalter(pruefung, originale, texte);
            pakete.starten(platzhalter::anzeigen, bypass, offeneMenues, getSLF4JLogger());
            getServer().getPluginManager().registerEvents(schutz, this);
            getServer().getPluginManager().registerEvents(menues, this);
            var befehl = new ItemLockBefehl(this, originale);
            Objects.requireNonNull(getCommand("itemlock")).setExecutor(befehl);
            Objects.requireNonNull(getCommand("itemlock")).setTabCompleter(befehl);
            updater = de.lightrixx.itemlock.paper.update.PluginUpdater.starten(this, getFile().toPath(), "itemlock", "itemlock.update");
            de.lightrixx.itemlock.paper.command.FamilienBefehle.registrieren(this,
                    (sender, key, werte) -> texte().senden(sender, key, werte.entrySet().stream()
                            .map(e -> net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed(e.getKey(), e.getValue()))
                            .toArray(net.kyori.adventure.text.minimessage.tag.resolver.TagResolver[]::new)));
            aktualisieren(true);
            getServer().getScheduler().runTaskTimer(this, this::takt, 20, 20);
            getSLF4JLogger().info("ItemLock {} aktiv; {} Sperren, PacketEvents 2.14.0 eingebettet.", getPluginMeta().getVersion(), dienst.aktiveSperren().size());
        } catch (IOException | RuntimeException | LinkageError e) {
            getSLF4JLogger().error("ItemLock konnte nicht starten. Es besteht kein vollständiger Item-Schutz; vor Spielbetrieb den Fehler beheben.", e);
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    @Override public void onDisable() {
        if (updater != null) updater.beenden();
        if (auftraege != null) {
            try { auftraege.close(); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); getSLF4JLogger().error("Warten auf Speicheraufträge unterbrochen.", e); }
            catch (IllegalStateException e) { getSLF4JLogger().error("Speicherwarteschlange wird noch beendet.", e); }
        }
        if (pakete != null) pakete.anzeigeBeenden();
        if (menues != null) menues.beenden();
        if (schutz != null) for (var spieler : getServer().getOnlinePlayers()) {
            try { schutz.ausruestung(spieler, true); spieler.updateInventory(); if (pakete != null) pakete.auffrischen(spieler); }
            catch (RuntimeException e) { getSLF4JLogger().error("Ausrüstungsoriginal für {} konnte nicht wiederhergestellt werden. Spielerdaten erhalten!", spieler.getUniqueId(), e); }
        }
        if (pakete != null) pakete.close();
    }

    /** Eine Ausnahme darf die wiederkehrende Prüfung nicht dauerhaft beenden. */
    private void takt() {
        try { aktualisieren(false); }
        catch (RuntimeException e) { getSLF4JLogger().error("Regelmäßige Sperrprüfung fehlgeschlagen; ItemLock versucht es in der nächsten Sekunde erneut.", e); }
    }

    void aufMainThread(Runnable aufgabe) {
        if (!isEnabled()) return;
        try { getServer().getScheduler().runTask(this, aufgabe); }
        catch (IllegalPluginAccessException e) { getSLF4JLogger().debug("Aufgabe während des Stopps verworfen.", e); }
    }

    public void aktualisieren(boolean erzwingen) {
        var stand = dienst.aktiveSperren();
        boolean geaendert = !stand.equals(letzterStand);
        letzterStand = stand;
        for (var spieler : getServer().getOnlinePlayers()) {
            UUID id = spieler.getUniqueId();
            boolean hatteBypass = bypass.contains(id);
            boolean hatBypass = SchutzListener.bypass(spieler);
            if (hatBypass) bypass.add(id); else bypass.remove(id);
            try { schutz.ausruestung(spieler, false); ausruestungsFehler.remove(id); }
            catch (RuntimeException e) {
                if (ausruestungsFehler.add(id)) getSLF4JLogger().error("Ausrüstung für {} konnte nicht geprüft werden. Originaldaten erhalten und vor dem Event reparieren.", id, e);
            }
            if (erzwingen || geaendert || hatteBypass != hatBypass) { spieler.updateInventory(); pakete.auffrischen(spieler); }
        }
        bypass.removeIf(id -> getServer().getPlayer(id) == null);
        pakete.aufraeumen(getServer().getOnlinePlayers().stream().map(org.bukkit.entity.Player::getUniqueId).collect(java.util.stream.Collectors.toSet()));
        if (geaendert || erzwingen) menues.aktualisieren();
        menues.ablaufen();
    }

    public void setzen(CommandSender sender, Sperre sperre, Optional<Sperre> erwartet, Runnable danach) {
        speichern(sender, () -> { dienst.setzen(sperre, erwartet); return null; }, () -> {
            getSLF4JLogger().info("{} sperrt {} bis {}.", sender.getName(), sperre.material(), sperre.ende().map(Object::toString).orElse("perm"));
            texte.senden(sender, "sperre.gesetzt", texte.item(org.bukkit.Material.matchMaterial(sperre.material())), texte.sperre(sperre));
            danach.run();
        });
    }
    public void entfernen(CommandSender sender, Sperre sperre, Runnable danach) {
        speichern(sender, () -> { dienst.entfernen(sperre.material(), sperre); return null; }, () -> {
            getSLF4JLogger().info("{} gibt {} frei.", sender.getName(), sperre.material());
            var material = org.bukkit.Material.matchMaterial(sperre.material());
            texte.senden(sender, "sperre.entfernt", material == null ? unparsed("item", sperre.material()) : texte.item(material));
            danach.run();
        });
    }
    public void paket(CommandSender sender, Map<String, Sperre> setzen, Set<String> entfernen, Map<String, Sperre> erwartet, Runnable danach) {
        speichern(sender, () -> { dienst.paket(setzen, entfernen, erwartet); return null; }, () -> {
            getSLF4JLogger().info("{} ändert ein Sperrpaket: {} gesetzt, {} freigegeben.", sender.getName(), setzen.size(), entfernen.size());
            danach.run();
        });
    }
    private void speichern(CommandSender sender, Callable<Void> operation, Runnable danach) {
        auftraege.ausfuehren(operation).whenComplete((ignoriert, fehler) -> aufMainThread(() -> {
            if (fehler != null) {
                Throwable ursache = fehler instanceof CompletionException && fehler.getCause() != null ? fehler.getCause() : fehler;
                if (ursache instanceof RejectedExecutionException) texte.senden(sender, "fehler.ausgelastet");
                else if (ursache instanceof IllegalStateException) texte.senden(sender, "fehler.konflikt");
                else if (ursache instanceof IllegalArgumentException) texte.senden(sender, "fehler.eingabe", unparsed("detail", ursache.getMessage()));
                else { getSLF4JLogger().error("Sperränderung nicht gespeichert.", ursache); texte.senden(sender, "fehler.speichern"); }
            } else { aktualisieren(true); danach.run(); }
        }));
    }
    public void neuLaden(CommandSender sender) {
        try {
            var nextUpdates = updater == null ? null : updater.vorbereiten();
            var neu = Konfiguration.laden(this);
            texte.ersetzen(neu);
            if (nextUpdates != null) updater.uebernehmen(nextUpdates);
            aktualisieren(true);
            texte.senden(sender, "reload");
        } catch (IOException | RuntimeException e) { getSLF4JLogger().error("Konfiguration nicht übernommen.", e); texte.senden(sender, "fehler.reload"); }
    }
    public Clock uhr() { return uhr; }
    public SperrDienst dienst() { return dienst; }
    public Texte texte() { return texte; }
    public Menues menues() { return menues; }
    public ZeitParser zeitParser() { return new ZeitParser(uhr, texte.daten().zone()); }
    public int wartend() { return auftraege.wartend(); }
}
