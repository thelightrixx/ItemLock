package de.lightrixx.itemlock.paper.protection;

import de.lightrixx.itemlock.paper.config.*;
import de.lightrixx.itemlock.paper.gui.VerwaltungsInventar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.*;
import java.time.ZoneOffset;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SchutzListenerTest {
    private final Player spieler = mock(Player.class);
    private final PlayerInventory inventar = mock(PlayerInventory.class);
    private final ItemPruefung pruefung = mock(ItemPruefung.class);
    private final Originale originale = mock(Originale.class);
    private final Inventory top = mock(Inventory.class);
    private final InventoryView view = mock(InventoryView.class);
    private SchutzListener schutz;
    private final ItemStack mace = ItemPruefungTest.item(Material.MACE);
    private final ItemPruefung.Treffer treffer = new ItemPruefung.Treffer(Optional.empty(), false);

    @BeforeEach void vorbereiten() {
        var plugin = mock(JavaPlugin.class);
        var server = mock(Server.class);
        when(plugin.getServer()).thenReturn(server);
        when(server.getScheduler()).thenReturn(mock(BukkitScheduler.class));
        var texte = mock(Texte.class);
        when(texte.daten()).thenReturn(new Konfiguration.Daten(ZoneOffset.UTC, 0, null, Map.of(), "2h"));
        when(texte.text(anyString(), any(TagResolver[].class))).thenReturn(Component.text("Sperre"));
        when(spieler.getUniqueId()).thenReturn(UUID.randomUUID());
        when(spieler.getInventory()).thenReturn(inventar);
        when(view.getTopInventory()).thenReturn(top);
        when(pruefung.pruefen(any(ItemStack[].class))).thenAnswer(a -> Arrays.asList((ItemStack[]) a.getRawArguments()[0]).contains(mace) ? Optional.of(treffer) : Optional.empty());
        when(originale.lesen(any())).thenReturn(Optional.empty());
        schutz = new SchutzListener(plugin, pruefung, originale, texte);
    }
    private InventoryClickEvent klick() {
        var event = mock(InventoryClickEvent.class);
        when(event.getWhoClicked()).thenReturn(spieler);
        when(event.getView()).thenReturn(view);
        when(event.getHotbarButton()).thenReturn(-1);
        return event;
    }
    @Test void klickAufGesperrtesItemUndNummerntastenWerdenBlockiert() {
        var direkt = klick();
        when(direkt.getCurrentItem()).thenReturn(mace);
        schutz.klicken(direkt);
        verify(direkt).setCancelled(true);
        var nummer = klick();
        when(nummer.getHotbarButton()).thenReturn(3);
        when(inventar.getItem(3)).thenReturn(mace);
        schutz.klicken(nummer);
        verify(nummer).setCancelled(true);
    }
    @Test void offhandTauschUndCursorWerdenGeprueft() {
        var offhand = klick();
        when(offhand.getClick()).thenReturn(ClickType.SWAP_OFFHAND);
        when(inventar.getItemInOffHand()).thenReturn(mace);
        schutz.klicken(offhand);
        verify(offhand).setCancelled(true);
        var cursor = klick();
        when(cursor.getCursor()).thenReturn(mace);
        schutz.klicken(cursor);
        verify(cursor).setCancelled(true);
    }
    @Test void normaleItemsUndExpliziterBypassBleibenBenutzbar() {
        var frei = klick();
        schutz.klicken(frei);
        verify(frei, never()).setCancelled(true);
        when(spieler.hasPermission("itemlock.bypass")).thenReturn(true);
        when(frei.getCurrentItem()).thenReturn(mace);
        schutz.klicken(frei);
        verify(frei, never()).setCancelled(true);
    }
    @Test void verwaltungsVorschauWirdVomMenueBehandelt() {
        when(top.getHolder()).thenReturn(mock(VerwaltungsInventar.class));
        var event = klick();
        when(event.getCurrentItem()).thenReturn(mace);
        schutz.klicken(event);
        verify(event, never()).setCancelled(true);
    }
    @Test void ziehenUeberGesperrtenSlotWirdBlockiert() {
        var event = mock(InventoryDragEvent.class);
        when(event.getWhoClicked()).thenReturn(spieler);
        when(event.getView()).thenReturn(view);
        when(event.getRawSlots()).thenReturn(Set.of(1, 2));
        when(view.getItem(2)).thenReturn(mace);
        schutz.ziehen(event);
        verify(event).setCancelled(true);
    }
    @Test void resultatAusBereitsGesperrterZutatKannNichtEntnommenWerden() {
        var event = klick();
        when(event.getSlotType()).thenReturn(InventoryType.SlotType.RESULT);
        when(top.getContents()).thenReturn(new ItemStack[]{mace});
        schutz.klicken(event);
        verify(event).setCancelled(true);
    }
    @Test void transportUndAutomatenHabenKeinenSpielerBypass() {
        var event = mock(InventoryMoveItemEvent.class);
        when(event.getItem()).thenReturn(mace);
        schutz.transport(event);
        verify(event).setCancelled(true);
    }
    @Test void ausgeruesteteItemsWerdenWirkungslosUndSpaeterWiederhergestellt() {
        var traeger = ItemPruefungTest.item(Material.BARRIER);
        when(inventar.getItem(38)).thenReturn(mace);
        when(originale.sichern(mace)).thenReturn(traeger);
        schutz.ausruestung(spieler, false);
        verify(inventar).setItem(38, traeger);
        when(inventar.getItem(38)).thenReturn(traeger);
        when(originale.lesen(traeger)).thenReturn(Optional.of(mace));
        when(pruefung.pruefen(mace)).thenReturn(Optional.empty());
        schutz.ausruestung(spieler, false);
        verify(inventar).setItem(38, mace);
    }
    @Test void fallenlassenUndHandwechselWerdenBlockiert() {
        var itemEntity = mock(org.bukkit.entity.Item.class);
        when(itemEntity.getItemStack()).thenReturn(mace);
        var drop = mock(PlayerDropItemEvent.class);
        when(drop.getPlayer()).thenReturn(spieler);
        when(drop.getItemDrop()).thenReturn(itemEntity);
        schutz.fallenlassen(drop);
        verify(drop).setCancelled(true);
        var swap = mock(PlayerSwapHandItemsEvent.class);
        when(swap.getPlayer()).thenReturn(spieler);
        when(swap.getOffHandItem()).thenReturn(mace);
        schutz.handwechsel(swap);
        verify(swap).setCancelled(true);
    }
    @Test void bereitsBegonneneBenutzungWirdBeendetAberBypassBleibtWirksam() {
        when(spieler.hasActiveItem()).thenReturn(true);
        when(spieler.getActiveItem()).thenReturn(mace);
        schutz.ausruestung(spieler, false);
        verify(spieler).clearActiveItem();
        clearInvocations(spieler);
        when(spieler.hasPermission("itemlock.bypass")).thenReturn(true);
        schutz.ausruestung(spieler, false);
        verify(spieler, never()).clearActiveItem();
    }
    @Test void ruestungsstaenderPrueftEntnahmeUndEinsetzenMitBypass() {
        var entnehmen = mock(PlayerArmorStandManipulateEvent.class);
        when(entnehmen.getPlayer()).thenReturn(spieler);
        when(entnehmen.getArmorStandItem()).thenReturn(mace);
        schutz.ruestungsstaender(entnehmen);
        verify(entnehmen).setCancelled(true);

        var einsetzen = mock(PlayerArmorStandManipulateEvent.class);
        when(einsetzen.getPlayer()).thenReturn(spieler);
        when(einsetzen.getPlayerItem()).thenReturn(mace);
        schutz.ruestungsstaender(einsetzen);
        verify(einsetzen).setCancelled(true);

        when(spieler.hasPermission("itemlock.bypass")).thenReturn(true);
        clearInvocations(einsetzen);
        schutz.ruestungsstaender(einsetzen);
        verify(einsetzen, never()).setCancelled(true);
    }
    @Test void gezielterEntityKlickPrueftGesperrtesItemInDerHand() {
        var event = mock(PlayerInteractAtEntityEvent.class);
        when(event.getPlayer()).thenReturn(spieler);
        when(event.getHand()).thenReturn(EquipmentSlot.HAND);
        when(inventar.getItem(EquipmentSlot.HAND)).thenReturn(mace);
        schutz.entityGezieltBenutzen(event);
        verify(event).setCancelled(true);
    }
}
