package de.lightrixx.itemlock.paper.gui;

import de.lightrixx.itemlock.paper.ItemLock;
import de.lightrixx.itemlock.paper.config.*;
import de.lightrixx.itemlock.paper.protection.Originale;
import de.lightrixx.itemlock.service.SperrDienst;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.*;
import java.time.ZoneOffset;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MenuesTest {
    private final ItemLock plugin = mock(ItemLock.class);
    private final Player spieler = mock(Player.class);
    private final Server server = mock(Server.class);
    private final InventoryView view = mock(InventoryView.class);
    private final Inventory inventar = mock(Inventory.class);
    private final ArrayDeque<Runnable> ticks = new ArrayDeque<>();
    private final Set<UUID> offen = ConcurrentHashMap.newKeySet();
    private Menues menues;
    private InventoryHolder holder;

    @BeforeEach void vorbereiten() {
        var texte = mock(Texte.class);
        var gui = new Konfiguration.Gui(Material.GRAY_STAINED_GLASS_PANE, 6, 45, 49, 53, Map.of("katalog", 11, "aktiv", 13, "hand", 15),
                Map.of("item", 13, "zeit", 28, "grund", 30, "bestaetigen", 32, "entfernen", 34, "zurueck", 40), List.of());
        when(texte.daten()).thenReturn(new Konfiguration.Daten(ZoneOffset.UTC, 0, gui, Map.of(), "2h"));
        when(texte.text(anyString(), any(TagResolver[].class))).thenReturn(Component.text("Menü"));
        when(plugin.texte()).thenReturn(texte);
        when(plugin.dienst()).thenReturn(mock(SperrDienst.class));
        when(plugin.getServer()).thenReturn(server);
        var scheduler = mock(BukkitScheduler.class);
        when(server.getScheduler()).thenReturn(scheduler);
        when(scheduler.runTask(eq(plugin), any(Runnable.class))).thenAnswer(a -> { ticks.add(a.getArgument(1)); return null; });
        when(server.createInventory(any(InventoryHolder.class), anyInt(), any(Component.class))).thenAnswer(a -> { holder = a.getArgument(0); return inventar; });
        when(inventar.getHolder()).thenAnswer(a -> holder);
        when(view.getTopInventory()).thenReturn(inventar);
        when(spieler.getUniqueId()).thenReturn(UUID.randomUUID());
        when(spieler.isOnline()).thenReturn(true);
        when(spieler.hasPermission("itemlock.manage")).thenReturn(true);
        when(spieler.getOpenInventory()).thenReturn(view);
        menues = new Menues(plugin, new Originale(), offen);
    }
    private InventoryClickEvent klick(int slot) {
        var event = mock(InventoryClickEvent.class);
        when(event.getView()).thenReturn(view);
        when(event.getWhoClicked()).thenReturn(spieler);
        when(event.getRawSlot()).thenReturn(slot);
        when(event.isLeftClick()).thenReturn(true);
        return event;
    }
    @Test void spaeteKlicksPruefenAnsichtUndRechtErneut() {
        try (var items = mockConstruction(ItemStack.class)) {
            menues.haupt(spieler);
            var event = klick(11);
            menues.klicken(event);
            verify(event).setCancelled(true);
            assertEquals(1, ticks.size());
            when(spieler.hasPermission("itemlock.manage")).thenReturn(false);
            ticks.remove().run();
            verify(server, times(1)).createInventory(any(), anyInt(), any(Component.class));
            when(spieler.hasPermission("itemlock.manage")).thenReturn(true);
            menues.klicken(klick(11));
            when(view.getTopInventory()).thenReturn(mock(Inventory.class));
            ticks.remove().run();
            verify(server, times(1)).createInventory(any(), anyInt(), any(Component.class));
        }
    }
    @Test void unteresInventarShiftUndDragStartenKeineAktion() {
        try (var items = mockConstruction(ItemStack.class)) {
            menues.haupt(spieler);
            menues.klicken(klick(40));
            var shift = klick(11);
            when(shift.isShiftClick()).thenReturn(true);
            menues.klicken(shift);
            var drag = mock(InventoryDragEvent.class);
            when(drag.getView()).thenReturn(view);
            menues.ziehen(drag);
            verify(drag).setCancelled(true);
            assertTrue(ticks.isEmpty());
        }
    }
    @Test void fremderSpielerKannKeineAnsichtBedienen() {
        try (var items = mockConstruction(ItemStack.class)) {
            menues.haupt(spieler);
            var fremd = mock(Player.class);
            when(fremd.getUniqueId()).thenReturn(UUID.randomUUID());
            var event = klick(11);
            when(event.getWhoClicked()).thenReturn(fremd);
            menues.klicken(event);
            verify(event).setCancelled(true);
            assertTrue(ticks.isEmpty());
        }
    }
    @Test void neuesMenueBeendetVorherigeChatEingabe() {
        var typ = mock(Material.class);
        when(typ.name()).thenReturn("MACE");
        when(typ.isItem()).thenReturn(true);
        when(typ.getKey()).thenReturn(NamespacedKey.minecraft("mace"));
        try (var items = mockConstruction(ItemStack.class); var materialien = mockStatic(Material.class)) {
            materialien.when(Material::values).thenReturn(new Material[]{typ});
            menues.katalog(spieler, "mace", 0, false);
            menues.klicken(klick(0));
            ticks.remove().run();
            menues.klicken(klick(28));
            ticks.remove().run();
            verify(spieler).closeInventory();
            menues.haupt(spieler);

            var chat = mock(AsyncChatEvent.class);
            when(chat.getPlayer()).thenReturn(spieler);
            menues.chat(chat);
            verify(chat, never()).setCancelled(true);
            assertTrue(ticks.isEmpty());
        }
    }
}
