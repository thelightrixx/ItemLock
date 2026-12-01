package de.lightrixx.itemlock.paper.gui;

import de.lightrixx.itemlock.model.Sperre;
import de.lightrixx.itemlock.paper.ItemLock;
import de.lightrixx.itemlock.paper.command.ItemLockBefehl;
import de.lightrixx.itemlock.paper.protection.Originale;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import static net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.*;

public final class Menues implements Listener {
    private record Entwurf(Material typ, String zeit, String grund, Optional<Sperre> erwartet) { }
    private record Eingabe(Entwurf entwurf, boolean zeit, long ende) { }
    private final ItemLock plugin;
    private final Originale originale;
    private final Set<UUID> offen;
    private final Map<UUID, Eingabe> eingaben = new ConcurrentHashMap<>();

    public Menues(ItemLock plugin, Originale originale, Set<UUID> offen) { this.plugin = plugin; this.originale = originale; this.offen = offen; }

    public void haupt(Player spieler) {
        if (!berechtigt(spieler)) return;
        eingaben.remove(spieler.getUniqueId());
        var menue = new Ansicht(spieler, 27, plugin.texte().text("menue.haupt"), () -> haupt(spieler));
        var slots = plugin.texte().daten().gui().haupt();
        knopf(menue, slots.get("katalog"), Material.CHEST, "menue.katalog-name", List.of(plugin.texte().text("menue.katalog-hinweis")), p -> katalog(p, "", 0, false));
        knopf(menue, slots.get("aktiv"), Material.BARRIER, "menue.aktiv-name", List.of(plugin.texte().text("menue.aktiv-hinweis")), p -> katalog(p, "", 0, true));
        knopf(menue, slots.get("hand"), Material.MACE, "menue.hand-name", List.of(plugin.texte().text("menue.hand-hinweis")), p -> {
            var gehalten = p.getInventory().getItemInMainHand();
            Material typ = originale.lesen(gehalten).orElse(gehalten).getType();
            if (typ.isAir()) plugin.texte().senden(p, "fehler.hand"); else editor(p, entwurf(typ));
        });
        spieler.openInventory(menue.inventar);
    }

    public void katalog(Player spieler, String filter, int angefragteSeite, boolean nurAktive) {
        if (!berechtigt(spieler)) return;
        eingaben.remove(spieler.getUniqueId());
        var gui = plugin.texte().daten().gui();
        var typen = Arrays.stream(Material.values()).filter(t -> !t.isLegacy() && t.isItem() && !t.isAir())
                .filter(t -> t.name().toLowerCase(Locale.ROOT).contains(filter.strip().toLowerCase(Locale.ROOT)))
                .filter(t -> !nurAktive || plugin.dienst().aktiv(t.getKey().toString()).isPresent()).sorted(Comparator.comparing(Enum::name)).toList();
        int seitengroesse = (gui.zeilen() - 1) * 9;
        int seiten = Math.max(1, (typen.size() + seitengroesse - 1) / seitengroesse);
        int seite = Math.clamp(angefragteSeite, 0, seiten - 1);
        var menue = new Ansicht(spieler, gui.zeilen() * 9, plugin.texte().text(nurAktive ? "menue.aktiv" : "menue.katalog", unparsed("seite", String.valueOf(seite + 1)), unparsed("seiten", String.valueOf(seiten))),
                () -> katalog(spieler, filter, seite, nurAktive));
        if (typen.isEmpty()) knopf(menue, 13, Material.BARRIER, "menue.leere-liste", List.of(), p -> { });
        for (int i = seite * seitengroesse; i < Math.min((seite + 1) * seitengroesse, typen.size()); i++) {
            Material typ = typen.get(i);
            var lore = new ArrayList<Component>();
            lore.add(plugin.texte().text("menue.typ", unparsed("material", typ.getKey().toString())));
            plugin.dienst().aktiv(typ.getKey().toString()).ifPresentOrElse(s -> {
                lore.add(plugin.texte().text("menue.gesperrt", plugin.texte().sperre(s)));
                lore.add(plugin.texte().text("menue.grund-zeile", plugin.texte().sperre(s)));
                lore.add(plugin.texte().text("menue.ersteller", plugin.texte().sperre(s)));
            }, () -> lore.add(plugin.texte().text("menue.frei")));
            menue.knopf(i % seitengroesse, icon(typ, plugin.texte().text("menue.item", plugin.texte().item(typ)), lore), p -> editor(p, entwurf(typ)));
        }
        if (seite > 0) knopf(menue, gui.vorherige(), Material.ARROW, "menue.vorherige", List.of(), p -> katalog(p, filter, seite - 1, nurAktive));
        knopf(menue, gui.zurueck(), Material.OAK_DOOR, "menue.zurueck", List.of(), this::haupt);
        if (seite + 1 < seiten) knopf(menue, gui.naechste(), Material.ARROW, "menue.naechste", List.of(), p -> katalog(p, filter, seite + 1, nurAktive));
        spieler.openInventory(menue.inventar);
    }

    private Entwurf entwurf(Material typ) {
        var aktiv = plugin.dienst().aktiv(typ.getKey().toString());
        String zeit = aktiv.map(s -> s.ende().map(e -> DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(e.atZone(plugin.texte().daten().zone()))).orElse("perm")).orElse("30m");
        return new Entwurf(typ, zeit, aktiv.map(Sperre::grund).orElse(""), aktiv);
    }

    private void editor(Player spieler, Entwurf entwurf) {
        if (!berechtigt(spieler)) return;
        eingaben.remove(spieler.getUniqueId());
        var menue = new Ansicht(spieler, 45, plugin.texte().text("menue.editor"), null);
        var slots = plugin.texte().daten().gui().editor();
        var lore = new ArrayList<Component>();
        lore.add(plugin.texte().text("menue.typ", unparsed("material", entwurf.typ().getKey().toString())));
        entwurf.erwartet().ifPresent(s -> { lore.add(plugin.texte().text("menue.gesperrt", plugin.texte().sperre(s))); lore.add(plugin.texte().text("menue.ersteller", plugin.texte().sperre(s))); });
        menue.knopf(slots.get("item"), icon(entwurf.typ(), plugin.texte().text("menue.item", plugin.texte().item(entwurf.typ())), lore), p -> { });
        for (var dauer : plugin.texte().daten().gui().dauern()) {
            menue.knopf(dauer.slot(), icon(Material.CLOCK, plugin.texte().text("menue.dauer", unparsed("dauer", dauer.wert())), List.of(plugin.texte().text("menue.dauer-hinweis"))),
                    p -> editor(p, new Entwurf(entwurf.typ(), dauer.wert(), entwurf.grund(), entwurf.erwartet())));
        }
        knopf(menue, slots.get("zeit"), Material.CLOCK, "menue.zeit", List.of(plugin.texte().text("menue.zeit-wert", unparsed("dauer", entwurf.zeit()))), p -> eingabe(p, entwurf, true));
        knopf(menue, slots.get("grund"), Material.WRITABLE_BOOK, "menue.grund", List.of(plugin.texte().text("menue.grund-wert", unparsed("grund", entwurf.grund()))), p -> eingabe(p, entwurf, false));
        knopf(menue, slots.get("bestaetigen"), Material.LIME_CONCRETE, "menue.bestaetigen", List.of(plugin.texte().text("menue.bestaetigen-hinweis")), p -> {
            try {
                var sperre = new Sperre(entwurf.typ().getKey().toString(), plugin.uhr().instant(), plugin.zeitParser().lesen(entwurf.zeit()), ItemLockBefehl.ersteller(p), entwurf.grund());
                plugin.setzen(p, sperre, entwurf.erwartet(), () -> { if (p.isOnline() && p.getOpenInventory().getTopInventory().getHolder() == menue) katalog(p, "", 0, true); });
            } catch (IllegalArgumentException e) { plugin.texte().senden(p, "fehler.eingabe", unparsed("detail", e.getMessage())); }
        });
        if (entwurf.erwartet().isPresent()) knopf(menue, slots.get("entfernen"), Material.RED_CONCRETE, "menue.entfernen", List.of(plugin.texte().text("menue.entfernen-hinweis")), p -> freigeben(p, entwurf));
        knopf(menue, slots.get("zurueck"), Material.OAK_DOOR, "menue.zurueck", List.of(), p -> katalog(p, "", 0, false));
        spieler.openInventory(menue.inventar);
    }

    private void freigeben(Player spieler, Entwurf entwurf) {
        if (!berechtigt(spieler)) return;
        var menue = new Ansicht(spieler, 27, plugin.texte().text("menue.bestaetigung"), null);
        knopf(menue, 11, Material.LIME_CONCRETE, "menue.ja", List.of(plugin.texte().itemname(entwurf.typ())), p -> plugin.entfernen(p, entwurf.erwartet().orElseThrow(),
                () -> { if (p.isOnline() && p.getOpenInventory().getTopInventory().getHolder() == menue) katalog(p, "", 0, true); }));
        knopf(menue, 15, Material.RED_CONCRETE, "menue.nein", List.of(), p -> editor(p, entwurf));
        spieler.openInventory(menue.inventar);
    }

    private void eingabe(Player spieler, Entwurf entwurf, boolean zeit) {
        eingaben.put(spieler.getUniqueId(), new Eingabe(entwurf, zeit, System.currentTimeMillis() + 120000));
        spieler.closeInventory();
        plugin.texte().senden(spieler, zeit ? "menue.chat-zeit" : "menue.chat-grund");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void chat(AsyncChatEvent event) {
        var eingabe = eingaben.remove(event.getPlayer().getUniqueId());
        if (eingabe == null) return;
        event.setCancelled(true);
        String wert = PlainTextComponentSerializer.plainText().serialize(event.message()).strip();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            var spieler = event.getPlayer();
            if (!spieler.isOnline() || !berechtigt(spieler)) return;
            if (eingabe.ende() < System.currentTimeMillis() || wert.equalsIgnoreCase("cancel")) { plugin.texte().senden(spieler, "fehler.chat-abbruch"); editor(spieler, eingabe.entwurf()); return; }
            try {
                var alt = eingabe.entwurf();
                if (eingabe.zeit()) {
                    plugin.zeitParser().lesen(wert);
                    editor(spieler, new Entwurf(alt.typ(), wert, alt.grund(), alt.erwartet()));
                } else {
                    if (wert.length() > 256 || wert.codePoints().anyMatch(Character::isISOControl)) throw new IllegalArgumentException("Der Grund darf höchstens 256 Zeichen und keine Steuerzeichen enthalten.");
                    editor(spieler, new Entwurf(alt.typ(), alt.zeit(), wert.equals("-") ? "" : wert, alt.erwartet()));
                }
            } catch (IllegalArgumentException e) { plugin.texte().senden(spieler, "fehler.eingabe", unparsed("detail", e.getMessage())); editor(spieler, eingabe.entwurf()); }
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void klicken(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Ansicht menue)) return;
        boolean vorherAbgebrochen = event.isCancelled();
        event.setCancelled(true);
        if (vorherAbgebrochen || !(event.getWhoClicked() instanceof Player spieler) || !menue.besitzer.equals(spieler.getUniqueId())) return;
        var aktion = menue.aktionen.get(event.getRawSlot());
        if (aktion == null || !event.isLeftClick() && !event.isRightClick() || event.isShiftClick()) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (spieler.isOnline() && spieler.getOpenInventory().getTopInventory().getHolder() == menue && berechtigt(spieler)) aktion.accept(spieler);
        });
    }
    @EventHandler(priority = EventPriority.HIGHEST)
    public void ziehen(InventoryDragEvent event) { if (event.getView().getTopInventory().getHolder() instanceof Ansicht) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void oeffnen(InventoryOpenEvent event) {
        if (event.getInventory().getHolder() instanceof Ansicht) offen.add(event.getPlayer().getUniqueId()); else offen.remove(event.getPlayer().getUniqueId());
    }
    @EventHandler(priority = EventPriority.MONITOR)
    public void schliessen(InventoryCloseEvent event) { offen.remove(event.getPlayer().getUniqueId()); }
    @EventHandler public void verlassen(PlayerQuitEvent event) { offen.remove(event.getPlayer().getUniqueId()); eingaben.remove(event.getPlayer().getUniqueId()); }

    public void aktualisieren() {
        for (var spieler : plugin.getServer().getOnlinePlayers()) if (spieler.getOpenInventory().getTopInventory().getHolder() instanceof Ansicht menue && menue.erneuern != null) menue.erneuern.run();
    }
    public void ablaufen() {
        long jetzt = System.currentTimeMillis();
        eingaben.forEach((id, eingabe) -> {
            if (eingabe.ende() < jetzt && eingaben.remove(id, eingabe)) {
                var spieler = plugin.getServer().getPlayer(id);
                if (spieler != null) plugin.texte().senden(spieler, "fehler.chat-abbruch");
            }
        });
    }
    public void beenden() {
        eingaben.clear();
        for (var spieler : plugin.getServer().getOnlinePlayers()) if (spieler.getOpenInventory().getTopInventory().getHolder() instanceof Ansicht) spieler.closeInventory();
        offen.clear();
    }
    private boolean berechtigt(Player spieler) {
        if (spieler.hasPermission("itemlock.manage")) return true;
        plugin.texte().senden(spieler, "fehler.recht");
        return false;
    }
    private void knopf(Ansicht menue, int slot, Material typ, String name, List<Component> lore, Consumer<Player> aktion) { menue.knopf(slot, icon(typ, plugin.texte().text(name), lore), aktion); }
    private ItemStack icon(Material typ, Component name, List<Component> lore) {
        var item = new ItemStack(typ);
        item.editMeta(meta -> { meta.displayName(name.decoration(TextDecoration.ITALIC, false)); meta.lore(lore.stream().map(c -> c.decoration(TextDecoration.ITALIC, false)).toList()); });
        return item;
    }
    private final class Ansicht implements VerwaltungsInventar {
        private final UUID besitzer;
        private final Inventory inventar;
        private final Map<Integer, Consumer<Player>> aktionen = new HashMap<>();
        private final Runnable erneuern;
        private Ansicht(Player spieler, int groesse, Component titel, Runnable erneuern) {
            this.besitzer = spieler.getUniqueId(); this.erneuern = erneuern;
            this.inventar = plugin.getServer().createInventory(this, groesse, titel);
        }
        private void knopf(int slot, ItemStack item, Consumer<Player> aktion) { inventar.setItem(slot, item); aktionen.put(slot, aktion); }
        @Override public Inventory getInventory() { return inventar; }
    }
}
