package de.lightrixx.itemlock.paper.command;

import de.lightrixx.itemlock.model.Sperre;
import de.lightrixx.itemlock.paper.ItemLock;
import de.lightrixx.itemlock.paper.protection.Originale;
import de.lightrixx.itemlock.paper.config.SperrVorlagen.Vorlage;
import org.bukkit.Material;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import java.util.*;
import static net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed;

public final class ItemLockBefehl implements CommandExecutor, TabCompleter {
    private static final List<String> ZEITBEISPIELE = List.of("15m", "30m", "1h", "2h30m", "1d", "20:00", "perm");
    private final ItemLock plugin;
    private final Originale originale;
    private final Map<String, Plan> plaene = new LinkedHashMap<>();
    private record Plan(Vorlage vorlage, Map<String, Sperre> setzen, Set<String> entfernen,
                        Map<String, Sperre> erwartet, long erstellt) { }

    public ItemLockBefehl(ItemLock plugin, Originale originale) { this.plugin = plugin; this.originale = originale; }

    /** Fehler, der eine eigene Nachricht aus messages.yml besitzt. */
    private static final class Meldung extends RuntimeException {
        private final String schluessel;
        Meldung(String schluessel, String wert) { super(wert == null ? "" : wert); this.schluessel = schluessel; }
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "menu" : unterbefehl(args[0]);
        String recht = switch (sub) { case "lock", "unlock", "extend", "menu" -> "itemlock.manage"; case "preset" -> args.length > 1 && List.of("apply", "release", "confirm", "cancel").contains(args[1].toLowerCase(Locale.ROOT)) ? "itemlock.manage" : "itemlock.view"; case "reload" -> "itemlock.reload"; case "diagnostics" -> "itemlock.diagnostics"; case "version" -> "itemlock.version"; default -> "itemlock.view"; };
        if (args.length == 0 && !sender.hasPermission("itemlock.manage")) { sub = "list"; recht = "itemlock.view"; }
        if (!sender.hasPermission(recht)) { plugin.texte().senden(sender, "fehler.recht"); return true; }
        try {
            switch (sub) {
                case "menu" -> {
                    if (!(sender instanceof Player spieler)) throw new Meldung("fehler.spieler", sender.getName());
                    if (args.length > 1) plugin.menues().katalog(spieler, String.join(" ", Arrays.copyOfRange(args, 1, args.length)), 0, false);
                    else plugin.menues().haupt(spieler);
                }
                case "lock" -> sperren(sender, args);
                case "unlock" -> freigeben(sender, args);
                case "extend" -> verlaengern(sender, args);
                case "preset" -> vorlage(sender, args);
                case "version" -> {
                    if (args.length != 1) { syntax(sender, "/itemlock version"); break; }
                    plugin.texte().senden(sender, "version", unparsed("version", plugin.getPluginMeta().getVersion()));
                }
                case "info" -> {
                    if (args.length != 2) { syntax(sender, "/itemlock info <Itemtyp|hand>"); break; }
                    Material typ = material(sender, args[1]);
                    plugin.dienst().aktiv(typ.getKey().toString()).ifPresentOrElse(s -> plugin.texte().senden(sender, "sperre.info", plugin.texte().item(typ), plugin.texte().sperre(s)),
                            () -> plugin.texte().senden(sender, "fehler.nicht-gesperrt", plugin.texte().item(typ)));
                }
                case "list" -> liste(sender, args);
                case "reload" -> { if (args.length == 1) plugin.neuLaden(sender); else syntax(sender, "/itemlock reload"); }
                case "diagnostics" -> {
                    if (args.length != 1) { syntax(sender, "/itemlock diagnostics"); break; }
                    plugin.texte().senden(sender, "diagnostics", unparsed("version", plugin.getPluginMeta().getVersion()), unparsed("paper", plugin.getServer().getMinecraftVersion()),
                            unparsed("anzahl", String.valueOf(plugin.dienst().aktiveSperren().size())), unparsed("warteschlange", String.valueOf(plugin.wartend())), unparsed("anzeige", "PacketEvents 2.14.0 (eingebettet)"));
                }
                default -> hilfe(sender);
            }
        } catch (Meldung e) {
            plugin.texte().senden(sender, e.schluessel, unparsed("eingabe", e.getMessage()));
        } catch (IllegalArgumentException e) {
            plugin.texte().senden(sender, "fehler.eingabe", unparsed("detail", e.getMessage() == null ? "" : e.getMessage()));
        }
        return true;
    }

    /**
     * Sperrt das Item in der Haupthand auch ohne Argumente. Ist das erste Argument eine Zeit, gilt es für das
     * gehaltene Item; ist es ein Itemtyp, für alle Exemplare dieses Typs.
     */
    private void sperren(CommandSender sender, String[] args) {
        Material typ;
        int zeitAb;
        if (args.length == 1) {
            typ = hand(sender);
            zeitAb = 1;
        } else if (args[1].equalsIgnoreCase("hand")) {
            typ = hand(sender);
            zeitAb = 2;
        } else {
            Material direkt = itemTyp(args[1]);
            if (direkt != null) { typ = direkt; zeitAb = 2; }
            else if (istZeit(args[1])) { typ = hand(sender); zeitAb = 1; }
            else throw new Meldung("fehler.material", args[1]);
        }
        String zeit = zeitAb < args.length ? args[zeitAb] : plugin.texte().daten().standardDauer();
        String grund = String.join(" ", Arrays.copyOfRange(args, Math.min(zeitAb + 1, args.length), args.length));
        var sperre = new Sperre(typ.getKey().toString(), plugin.uhr().instant(), plugin.zeitParser().lesen(zeit), ersteller(sender), grund);
        plugin.setzen(sender, sperre, plugin.dienst().aktiv(sperre.material()), () -> { });
    }

    private void freigeben(CommandSender sender, String[] args) {
        if (args.length > 2) { syntax(sender, "/itemlock unlock [Itemtyp|hand]"); return; }
        Material typ = args.length == 1 ? hand(sender) : material(sender, args[1]);
        var sperre = plugin.dienst().aktiv(typ.getKey().toString());
        if (sperre.isEmpty()) plugin.texte().senden(sender, "fehler.nicht-gesperrt", plugin.texte().item(typ));
        else plugin.entfernen(sender, sperre.get(), () -> { });
    }

    private void liste(CommandSender sender, String[] args) {
        if (args.length > 2) { syntax(sender, "/itemlock list [Seite]"); return; }
        var sperren = plugin.dienst().aktiveSperren().values().stream().sorted(Comparator.comparing(Sperre::material)).toList();
        if (sperren.isEmpty()) { plugin.texte().senden(sender, "liste.leer"); return; }
        int seiten = (sperren.size() + 11) / 12;
        int seite;
        try { seite = args.length == 2 ? Integer.parseInt(args[1]) : 1; }
        catch (NumberFormatException e) { syntax(sender, "/itemlock list [1–" + seiten + "]"); return; }
        if (seite < 1 || seite > seiten) { syntax(sender, "/itemlock list [1–" + seiten + "]"); return; }
        plugin.texte().senden(sender, "liste.titel", unparsed("anzahl", String.valueOf(sperren.size())));
        for (var sperre : sperren.subList((seite - 1) * 12, Math.min(seite * 12, sperren.size()))) {
            Material typ = Material.matchMaterial(sperre.material());
            plugin.texte().senden(sender, "sperre.info", typ == null ? unparsed("item", sperre.material()) : plugin.texte().item(typ), plugin.texte().sperre(sperre));
        }
        plugin.texte().senden(sender, "liste.seite", unparsed("seite", String.valueOf(seite)), unparsed("seiten", String.valueOf(seiten)));
    }

    private void verlaengern(CommandSender sender, String[] args) {
        if (args.length != 3 || !args[2].matches("(?i)([0-9]+[smhdw])+")) { syntax(sender, "/itemlock extend <Itemtyp|hand> <Dauer, z. B. 30m>"); return; }
        Material typ = material(sender, args[1]);
        var alt = plugin.dienst().aktiv(typ.getKey().toString());
        if (alt.isEmpty()) { plugin.texte().senden(sender, "fehler.nicht-gesperrt", plugin.texte().item(typ)); return; }
        if (alt.get().ende().isEmpty()) { plugin.texte().senden(sender, "vorlage.permanent"); return; }
        var jetzt = plugin.uhr().instant();
        var dauer = java.time.Duration.between(jetzt, plugin.zeitParser().lesen(args[2]).orElseThrow());
        var neu = new Sperre(alt.get().material(), alt.get().erstellt(), Optional.of(alt.get().ende().get().plus(dauer)), ersteller(sender), alt.get().grund());
        plugin.setzen(sender, neu, alt, () -> {});
    }

    private void vorlage(CommandSender sender, String[] args) {
        String aktion = args.length < 2 ? "list" : args[1].toLowerCase(Locale.ROOT);
        var vorlagen = plugin.texte().daten().vorlagen();
        String absender = sender instanceof Player p ? p.getUniqueId().toString() : "console:" + sender.getName();
        long jetzt = plugin.uhr().millis();
        plaene.entrySet().removeIf(e -> jetzt - e.getValue().erstellt() > 60_000);
        if (aktion.equals("cancel") && args.length == 2) { plaene.remove(absender); plugin.texte().senden(sender, "vorlage.abgebrochen"); return; }
        if (aktion.equals("confirm") && args.length == 2) {
            Plan plan = plaene.remove(absender);
            if (plan == null || !plan.vorlage().equals(vorlagen.get(plan.vorlage().name()))) { plugin.texte().senden(sender, "vorlage.abgelaufen"); return; }
            plugin.paket(sender, plan.setzen(), plan.entfernen(), plan.erwartet(), () -> plugin.texte().senden(sender, "vorlage.gespeichert", unparsed("anzahl", String.valueOf(plan.setzen().size() + plan.entfernen().size()))));
            return;
        }
        if (aktion.equals("list") && args.length <= 2) {
            if (vorlagen.isEmpty()) plugin.texte().senden(sender, "vorlage.leer");
            vorlagen.values().stream().sorted(Comparator.comparing(Vorlage::name)).forEach(v -> plugin.texte().senden(sender, "vorlage.eintrag", unparsed("name", v.name()), unparsed("beschreibung", v.beschreibung()), unparsed("anzahl", String.valueOf(v.items().size())), unparsed("dauer", v.dauer())));
            return;
        }
        if (args.length < 3 || args.length > 4 || !List.of("show", "apply", "release").contains(aktion) || (!aktion.equals("apply") && args.length != 3)) { syntax(sender, "/itemlock preset list|show <Name>|apply <Name> [Dauer]|release <Name>|confirm|cancel"); return; }
        Vorlage v = vorlagen.get(args[2].toLowerCase(Locale.ROOT));
        if (v == null) { plugin.texte().senden(sender, "vorlage.unbekannt", unparsed("name", args[2])); return; }
        plugin.texte().senden(sender, "vorlage.details", unparsed("name", v.name()), unparsed("items", String.join(", ", v.items().stream().map(Material::name).toList())), unparsed("grund", v.grund()), unparsed("dauer", v.dauer()));
        if (aktion.equals("show")) return;
        var setzen = new HashMap<String, Sperre>(); var entfernen = new HashSet<String>(); var erwartet = new HashMap<String, Sperre>();
        String zeit = args.length == 4 ? args[3] : v.dauer();
        if (!zeit.matches("(?i)perm|([0-9]+[smhdw])+")) throw new IllegalArgumentException("Eine Dauer wie 30m oder perm angeben.");
        var ende = plugin.zeitParser().lesen(zeit);
        for (Material typ : v.items()) {
            String key = typ.getKey().toString();
            var bisher = plugin.dienst().aktiv(key); bisher.ifPresent(s -> erwartet.put(key, s));
            if (aktion.equals("apply")) setzen.put(key, new Sperre(key, plugin.uhr().instant(), ende, ersteller(sender), v.grund()));
            else if (bisher.isPresent()) entfernen.add(key);
        }
        if (setzen.isEmpty() && entfernen.isEmpty()) { plugin.texte().senden(sender, "vorlage.keine-aenderung"); return; }
        if (plaene.size() >= 128) plaene.remove(plaene.keySet().iterator().next());
        plaene.put(absender, new Plan(v, Map.copyOf(setzen), Set.copyOf(entfernen), Map.copyOf(erwartet), jetzt));
        var betroffen = new TreeSet<>(setzen.keySet()); betroffen.addAll(entfernen);
        plugin.texte().senden(sender, "vorlage.vorschau", unparsed("aktion", aktion.equals("apply") ? "serverweit sperren und vorhandene Sperren ersetzen" : "serverweit freigeben"), unparsed("anzahl", String.valueOf(betroffen.size())), unparsed("items", String.join(", ", betroffen)), unparsed("ende", aktion.equals("apply") ? ende.map(Object::toString).orElse("perm") : "entfällt"));
    }

    public Material material(CommandSender sender, String eingabe) {
        if (eingabe.equalsIgnoreCase("hand")) return hand(sender);
        Material typ = itemTyp(eingabe);
        if (typ == null) throw new Meldung("fehler.material", eingabe);
        return typ;
    }

    /** Liefert null statt einer Ausnahme, damit "2h" als Zeit und nicht als Itemname gilt. */
    private Material itemTyp(String eingabe) {
        Material typ = Material.matchMaterial(eingabe);
        return typ == null || !typ.isItem() || typ.isAir() || typ.isLegacy() ? null : typ;
    }

    private Material hand(CommandSender sender) {
        if (!(sender instanceof Player spieler)) throw new Meldung("fehler.spieler", sender.getName());
        var gehalten = spieler.getInventory().getItemInMainHand();
        Material typ;
        try { typ = originale.lesen(gehalten).orElse(gehalten).getType(); }
        catch (RuntimeException e) { typ = gehalten.getType(); }
        if (typ.isAir()) throw new Meldung("fehler.hand", "");
        return typ;
    }

    private boolean istZeit(String eingabe) {
        try { plugin.zeitParser().lesen(eingabe); return true; }
        catch (RuntimeException e) { return false; }
    }

    public static String ersteller(CommandSender sender) { return sender instanceof Player spieler ? spieler.getName() + " (" + spieler.getUniqueId() + ")" : sender.getName(); }
    private void syntax(CommandSender sender, String syntax) { plugin.texte().senden(sender, "fehler.syntax", unparsed("syntax", syntax)); }
    private void hilfe(CommandSender sender) {
        plugin.texte().senden(sender, "hilfe.anzeigen");
        if (sender.hasPermission("itemlock.manage")) for (String key : List.of("menue", "sperren", "entfernen", "zeit")) plugin.texte().senden(sender, "hilfe." + key, unparsed("zone", plugin.texte().daten().zone().toString()));
        plugin.texte().senden(sender, "hilfe.vorlagen");
        if (sender.hasPermission("itemlock.manage")) plugin.texte().senden(sender, "hilfe.verlaengern");
        if (sender.hasPermission("itemlock.reload") || sender.hasPermission("itemlock.diagnostics")) plugin.texte().senden(sender, "hilfe.betrieb");
    }

    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        var vorschlaege = new ArrayList<String>();
        String sub = args.length == 0 ? "" : unterbefehl(args[0]);
        if (args.length == 1) {
            if (sender.hasPermission("itemlock.view")) vorschlaege.addAll(List.of("help", "list", "info", "version", "preset"));
            if (sender.hasPermission("itemlock.manage")) vorschlaege.addAll(List.of("menu", "lock", "unlock", "extend", "preset"));
            if (sender.hasPermission("itemlock.reload")) vorschlaege.add("reload");
            if (sender.hasPermission("itemlock.diagnostics")) vorschlaege.add("diagnostics");
        } else if (args.length == 2 && sub.equals("preset")) {
            if (sender.hasPermission("itemlock.view")) vorschlaege.addAll(List.of("list", "show"));
            if (sender.hasPermission("itemlock.manage")) vorschlaege.addAll(List.of("apply", "release", "confirm", "cancel"));
        } else if (args.length == 3 && sub.equals("preset") && sender.hasPermission("itemlock.view")) vorschlaege.addAll(plugin.texte().daten().vorlagen().keySet());
        else if (args.length == 2 && List.of("lock", "unlock", "extend", "info").contains(sub)) {
            if (!sender.hasPermission(sub.equals("info") ? "itemlock.view" : "itemlock.manage")) return List.of();
            if (sender instanceof Player) vorschlaege.add("hand");
            if (sub.equals("lock")) {
                vorschlaege.addAll(ZEITBEISPIELE);
                Arrays.stream(Material.values()).filter(t -> !t.isLegacy() && t.isItem() && !t.isAir()).map(t -> t.name().toLowerCase(Locale.ROOT)).forEach(vorschlaege::add);
            } else vorschlaege.addAll(plugin.dienst().aktiveSperren().keySet().stream().map(ItemLockBefehl::ohneNamespace).toList());
        } else if (args.length == 3 && sender.hasPermission("itemlock.manage") && List.of("lock", "extend").contains(sub)) vorschlaege.addAll(ZEITBEISPIELE);
        else if (args.length == 4 && sender.hasPermission("itemlock.manage") && sub.equals("preset") && args[1].equalsIgnoreCase("apply")) vorschlaege.addAll(ZEITBEISPIELE);
        String prefix = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        return vorschlaege.stream().distinct().filter(s -> s.startsWith(prefix)).sorted().toList();
    }

    private static String ohneNamespace(String material) {
        return material.startsWith("minecraft:") ? material.substring("minecraft:".length()) : material;
    }

    private static String unterbefehl(String eingabe) {
        return switch (eingabe.toLowerCase(Locale.ROOT)) {
            case "sperren" -> "lock";
            case "entsperren", "freigeben" -> "unlock";
            case "liste" -> "list";
            case "hilfe" -> "help";
            case "menü", "menue" -> "menu";
            default -> eingabe.toLowerCase(Locale.ROOT);
        };
    }
}
