package de.lightrixx.itemlock.paper.protection;

import de.lightrixx.itemlock.model.Sperre;
import de.lightrixx.itemlock.service.SperrDienst;
import de.lightrixx.itemlock.storage.SperrSpeicher;
import org.bukkit.Material;
import org.bukkit.block.ShulkerBox;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.*;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ItemPruefungTest {
    private ItemPruefung pruefung() throws Exception {
        var speicher = mock(SperrSpeicher.class);
        var sperre = new Sperre("minecraft:mace", Instant.EPOCH, Optional.empty(), "Admin", "Event");
        when(speicher.laden()).thenReturn(Map.of(sperre.material(), sperre));
        return new ItemPruefung(new SperrDienst(speicher, Clock.systemUTC()), new Originale());
    }
    static ItemStack item(Material typ) {
        var item = mock(ItemStack.class);
        var material = mock(Material.class);
        when(material.getKey()).thenReturn(new org.bukkit.NamespacedKey("minecraft", typ.name().toLowerCase(java.util.Locale.ROOT)));
        when(material.name()).thenReturn(typ.name());
        when(material.isAir()).thenReturn(typ == Material.AIR);
        when(item.getType()).thenReturn(material);
        return item;
    }
    @Test void alleVariantenEinesMaterialsWerdenErkannt() throws Exception {
        var pruefung = pruefung();
        assertTrue(pruefung.pruefen(item(Material.MACE)).isPresent());
        assertTrue(pruefung.pruefen(item(Material.DIAMOND)).isEmpty());
        assertTrue(pruefung.pruefen((ItemStack) null).isEmpty());
        assertFalse(pruefung.pruefen(item(Material.MACE)).orElseThrow().inhalt());
    }
    @Test void shulkerMitBuendelMitGesperrtemItemWirdErkannt() throws Exception {
        var mace = item(Material.MACE);
        var buendel = item(Material.BUNDLE);
        var bundleMeta = mock(BundleMeta.class);
        when(buendel.getItemMeta()).thenReturn(bundleMeta);
        when(bundleMeta.getItems()).thenReturn(List.of(mace));
        var shulker = item(Material.SHULKER_BOX);
        var blockMeta = mock(BlockStateMeta.class);
        var box = mock(ShulkerBox.class);
        var inventar = mock(Inventory.class);
        when(shulker.getItemMeta()).thenReturn(blockMeta);
        when(blockMeta.getBlockState()).thenReturn(box);
        when(box.getInventory()).thenReturn(inventar);
        when(inventar.getContents()).thenReturn(new ItemStack[]{buendel});
        assertTrue(pruefung().pruefen(shulker).orElseThrow().inhalt());
    }
    @Test void boesartigeVerschachtelungWirdBegrenzt() throws Exception {
        var buendel = item(Material.BUNDLE);
        var meta = mock(BundleMeta.class);
        when(buendel.getItemMeta()).thenReturn(meta);
        when(meta.getItems()).thenReturn(List.of(buendel));
        var treffer = pruefung().pruefen(buendel).orElseThrow();
        assertTrue(treffer.inhalt());
        assertTrue(treffer.sperre().isEmpty());
    }
}
