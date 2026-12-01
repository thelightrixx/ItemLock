package de.lightrixx.itemlock.paper.display;

import de.lightrixx.itemlock.paper.config.Texte;
import de.lightrixx.itemlock.paper.protection.ItemPruefung;
import de.lightrixx.itemlock.paper.protection.Originale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.inventory.ItemStack;
import java.util.ArrayList;
import static net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.component;

public final class Platzhalter {
    private final ItemPruefung pruefung;
    private final Originale originale;
    private final Texte texte;
    public Platzhalter(ItemPruefung pruefung, Originale originale, Texte texte) { this.pruefung = pruefung; this.originale = originale; this.texte = texte; }

    public ItemStack anzeigen(ItemStack item) {
        return anzeigen(item, false);
    }

    public ItemStack anzeigen(ItemStack item, boolean bypass) {
        if (bypass) return originale.lesen(item).orElse(item);
        var treffer = pruefung.pruefen(item);
        if (treffer.isEmpty()) return item;
        var ersatz = new ItemStack(texte.daten().gui().platzhalter(), Math.max(1, Math.min(99, item.getAmount())));
        var lore = new ArrayList<Component>();
        lore.add(texte.text("platzhalter.sperre").decoration(TextDecoration.ITALIC, false));
        if (treffer.get().inhalt()) lore.add(texte.text("platzhalter.inhalt").decoration(TextDecoration.ITALIC, false));
        treffer.get().sperre().ifPresent(s -> {
            lore.add(texte.text("platzhalter.ende", texte.sperre(s)).decoration(TextDecoration.ITALIC, false));
            lore.add(texte.text("platzhalter.grund", texte.sperre(s)).decoration(TextDecoration.ITALIC, false));
        });
        ItemStack original;
        try { original = originale.lesen(item).orElse(item); }
        catch (RuntimeException e) { original = item; }
        var name = texte.itemname(original);
        ersatz.editMeta(meta -> {
            meta.displayName(texte.text("platzhalter.name", component("item", name)).decoration(TextDecoration.ITALIC, false));
            meta.lore(lore);
        });
        return ersatz;
    }
}
