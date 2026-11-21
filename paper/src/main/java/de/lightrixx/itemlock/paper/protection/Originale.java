package de.lightrixx.itemlock.paper.protection;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import java.util.Optional;

public final class Originale {
    private static final NamespacedKey ORIGINAL = new NamespacedKey("itemlock", "ausruestung-v1");

    public boolean traeger(ItemStack item) {
        return item != null && item.hasItemMeta() && item.getItemMeta().getPersistentDataContainer().has(ORIGINAL);
    }

    public Optional<ItemStack> lesen(ItemStack item) {
        if (!traeger(item)) return Optional.empty();
        byte[] daten = item.getItemMeta().getPersistentDataContainer().get(ORIGINAL, PersistentDataType.BYTE_ARRAY);
        if (daten == null || daten.length == 0 || daten.length > 2 * 1024 * 1024) throw new IllegalArgumentException("Ungültige ItemLock-Ausrüstungssicherung.");
        ItemStack original = ItemStack.deserializeBytes(daten);
        if (original.getType().isAir() || traeger(original)) throw new IllegalArgumentException("Ungültiges Ausrüstungsoriginal.");
        return Optional.of(original);
    }

    public ItemStack sichern(ItemStack original) {
        byte[] daten = original.serializeAsBytes();
        if (daten.length > 2 * 1024 * 1024) throw new IllegalArgumentException("Ausrüstungssicherung ist zu groß.");
        var traeger = new ItemStack(Material.BARRIER, original.getAmount());
        traeger.editMeta(meta -> meta.getPersistentDataContainer().set(ORIGINAL, PersistentDataType.BYTE_ARRAY, daten));
        return traeger;
    }

    public void wiederherstellen(Inventory inventar) {
        for (int i = 0; i < inventar.getSize(); i++) {
            var original = lesen(inventar.getItem(i));
            if (original.isPresent()) inventar.setItem(i, original.get());
        }
    }
}
