package de.lightrixx.itemlock.paper.protection;

import de.lightrixx.itemlock.model.Sperre;
import de.lightrixx.itemlock.service.SperrDienst;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;
import java.util.Optional;

public final class ItemPruefung {
    public record Treffer(Optional<Sperre> sperre, boolean inhalt) { }
    private final SperrDienst dienst;
    private final Originale originale;

    public ItemPruefung(SperrDienst dienst, Originale originale) {
        this.dienst = dienst;
        this.originale = originale;
    }

    public Optional<Treffer> pruefen(ItemStack... items) {
        int[] anzahl = {0};
        for (var item : items) {
            var treffer = pruefen(item, 0, anzahl);
            if (treffer.isPresent()) return treffer;
        }
        return Optional.empty();
    }

    private Optional<Treffer> pruefen(ItemStack item, int tiefe, int[] anzahl) {
        if (item == null || item.getType().isAir()) return Optional.empty();
        if (tiefe > 16 || ++anzahl[0] > 4096) return Optional.of(new Treffer(Optional.empty(), true));
        try { item = originale.lesen(item).orElse(item); }
        catch (RuntimeException e) { return Optional.of(new Treffer(Optional.empty(), true)); }
        var direkt = dienst.aktiv(item.getType().getKey().toString());
        if (direkt.isPresent()) return Optional.of(new Treffer(direkt, tiefe > 0));
        var inhalt = inhalt(item);
        if (inhalt == null) return Optional.empty();
        for (var kind : inhalt) {
            var treffer = pruefen(kind, tiefe + 1, anzahl);
            if (treffer.isPresent()) return treffer;
        }
        return Optional.empty();
    }

    /**
     * Nur Bünde und Shulkerboxen können Items enthalten. Alle anderen Typen sparen die Metakopie, die sonst für
     * jedes Item in jedem Inventarpaket anfiele.
     */
    private Iterable<ItemStack> inhalt(ItemStack item) {
        var typ = item.getType().name();
        if ("BUNDLE".equals(typ)) {
            return item.getItemMeta() instanceof BundleMeta buendel ? buendel.getItems() : null;
        }
        if (!typ.endsWith("SHULKER_BOX")) return null;
        return item.getItemMeta() instanceof BlockStateMeta block && block.getBlockState() instanceof InventoryHolder container
                ? java.util.Arrays.asList(container.getInventory().getContents()) : null;
    }
}
