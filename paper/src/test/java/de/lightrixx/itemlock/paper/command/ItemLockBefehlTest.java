package de.lightrixx.itemlock.paper.command;

import de.lightrixx.itemlock.model.Sperre;
import de.lightrixx.itemlock.paper.ItemLock;
import de.lightrixx.itemlock.paper.config.Konfiguration;
import de.lightrixx.itemlock.paper.config.Texte;
import de.lightrixx.itemlock.paper.protection.Originale;
import de.lightrixx.itemlock.service.SperrDienst;
import de.lightrixx.itemlock.service.ZeitParser;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ItemLockBefehlTest {
    private final ItemLock plugin = mock(ItemLock.class);
    private final CommandSender sender = mock(CommandSender.class);
    private final ItemLockBefehl befehl = new ItemLockBefehl(plugin, new Originale());
    private final Clock uhr = Clock.fixed(Instant.parse("2026-11-21T12:00:00Z"), ZoneOffset.UTC);

    @Test void einzelrechteFunktionierenOhneAnsichtsrecht() {
        when(sender.hasPermission("itemlock.manage")).thenReturn(true);
        assertEquals(List.of("extend", "lock", "menu", "preset", "unlock"), tab(""));
        assertTrue(tab("sperren", "mace", "p").contains("perm"));
        assertTrue(tab("info", "").isEmpty());
    }

    @Test void diagnoseUndReloadBenoetigenKeinAnsichtsrecht() {
        when(sender.hasPermission("itemlock.diagnostics")).thenReturn(true);
        when(sender.hasPermission("itemlock.reload")).thenReturn(true);
        assertEquals(List.of("diagnostics", "reload"), tab(""));
    }

    @Test void freigebenVervollstaendigtNurAktiveSperren() {
        var dienst = mock(SperrDienst.class);
        when(plugin.dienst()).thenReturn(dienst);
        when(sender.hasPermission("itemlock.manage")).thenReturn(true);
        var mace = new Sperre("minecraft:mace", Instant.EPOCH, Optional.empty(), "Test", "");
        when(dienst.aktiveSperren()).thenReturn(Map.of(mace.material(), mace));
        for (String alias : List.of("unlock", "entsperren", "freigeben", "FREIGEBEN")) {
            assertEquals(List.of("mace"), tab(alias, "ma"), alias);
        }
    }

    @Test void ohneRechteGibtEsKeineVorschlaege() {
        assertTrue(tab("").isEmpty());
        assertTrue(tab("lock", "").isEmpty());
        verifyNoInteractions(plugin);
    }

    @Test void lockOhneArgumenteSperrtDasItemInDerHandMitStandarddauer() {
        var admin = spieler();
        var dienst = mock(SperrDienst.class);
        when(plugin.dienst()).thenReturn(dienst);
        var gesetzt = ArgumentCaptor.forClass(Sperre.class);

        assertTrue(befehl.onCommand(admin, null, "il", new String[]{"lock"}));
        verify(plugin).setzen(eq(admin), gesetzt.capture(), eq(Optional.empty()), any());
        assertEquals("minecraft:mace", gesetzt.getValue().material());
        assertEquals(Instant.parse("2026-11-21T14:00:00Z"), gesetzt.getValue().ende().orElseThrow());
        assertEquals("", gesetzt.getValue().grund());

        assertTrue(befehl.onCommand(admin, null, "il", new String[]{"lock", "30m", "Event"}));
        verify(plugin, times(2)).setzen(eq(admin), gesetzt.capture(), any(), any());
        assertEquals(Instant.parse("2026-11-21T12:30:00Z"), gesetzt.getValue().ende().orElseThrow());
        assertEquals("Event", gesetzt.getValue().grund());
    }

    @Test void unlockOhneArgumenteGibtDasItemInDerHandFrei() {
        var admin = spieler();
        var dienst = mock(SperrDienst.class);
        var mace = new Sperre("minecraft:mace", Instant.EPOCH, Optional.empty(), "Test", "Event");
        when(plugin.dienst()).thenReturn(dienst);
        when(dienst.aktiv("minecraft:mace")).thenReturn(Optional.of(mace));

        assertTrue(befehl.onCommand(admin, null, "il", new String[]{"unlock"}));
        verify(plugin).entfernen(eq(admin), eq(mace), any());
    }

    private Player spieler() {
        var admin = mock(Player.class);
        var inventar = mock(PlayerInventory.class);
        var item = mock(ItemStack.class);
        var material = mock(Material.class);
        when(material.getKey()).thenReturn(NamespacedKey.minecraft("mace"));
        when(item.getType()).thenReturn(material);
        when(admin.getInventory()).thenReturn(inventar);
        when(inventar.getItemInMainHand()).thenReturn(item);
        when(admin.getName()).thenReturn("Admin");
        when(admin.getUniqueId()).thenReturn(UUID.randomUUID());
        when(admin.hasPermission("itemlock.manage")).thenReturn(true);
        when(plugin.uhr()).thenReturn(uhr);
        when(plugin.zeitParser()).thenReturn(new ZeitParser(uhr, ZoneOffset.UTC));
        var texte = mock(Texte.class);
        when(texte.daten()).thenReturn(new Konfiguration.Daten(ZoneOffset.UTC, 1000, null, Map.of(), "2h"));
        when(plugin.texte()).thenReturn(texte);
        return admin;
    }

    @Test void eventpaketBrauchtVorschauUndEigeneBestaetigungMitWeiterhinVorhandenemRecht() {
        var admin = spieler(); var dienst = mock(SperrDienst.class);
        when(plugin.dienst()).thenReturn(dienst);
        var material = mock(Material.class);
        when(material.getKey()).thenReturn(NamespacedKey.minecraft("mace"));
        var vorlage = new de.lightrixx.itemlock.paper.config.SperrVorlagen.Vorlage("kampf", "Kampf", "2h", "Event", List.of(material));
        when(plugin.texte().daten()).thenReturn(new Konfiguration.Daten(ZoneOffset.UTC, 1000, null, Map.of(), "2h", Map.of("kampf", vorlage)));
        befehl.onCommand(admin, null, "il", new String[]{"preset", "apply", "kampf"});
        verify(plugin, never()).paket(any(), any(), any(), any(), any());
        var anderer = mock(CommandSender.class);
        when(anderer.hasPermission("itemlock.manage")).thenReturn(true);
        when(anderer.getName()).thenReturn("AndereKonsole");
        befehl.onCommand(anderer, null, "il", new String[]{"preset", "confirm"});
        verify(plugin, never()).paket(any(), any(), any(), any(), any());
        when(admin.hasPermission("itemlock.manage")).thenReturn(false);
        befehl.onCommand(admin, null, "il", new String[]{"preset", "confirm"});
        verify(plugin, never()).paket(any(), any(), any(), any(), any());
        when(admin.hasPermission("itemlock.manage")).thenReturn(true);
        befehl.onCommand(admin, null, "il", new String[]{"preset", "confirm"});
        verify(plugin).paket(eq(admin), argThat(m -> m.size() == 1 && m.containsKey("minecraft:mace")), eq(java.util.Set.of()), eq(Map.of()), any());
    }

    @Test void abgelaufeneOderNachReloadGeaenderteVorschauWirdNichtAngewendet() {
        var admin = spieler(); var dienst = mock(SperrDienst.class);
        when(plugin.dienst()).thenReturn(dienst);
        var material = mock(Material.class); when(material.getKey()).thenReturn(NamespacedKey.minecraft("mace"));
        var v = new de.lightrixx.itemlock.paper.config.SperrVorlagen.Vorlage("kampf", "Kampf", "2h", "Event", List.of(material));
        var daten = new Konfiguration.Daten(ZoneOffset.UTC, 1000, null, Map.of(), "2h", Map.of("kampf", v));
        when(plugin.texte().daten()).thenReturn(daten);
        befehl.onCommand(admin, null, "il", new String[]{"preset", "apply", "kampf"});
        when(plugin.uhr()).thenReturn(Clock.offset(uhr, java.time.Duration.ofSeconds(61)));
        befehl.onCommand(admin, null, "il", new String[]{"preset", "confirm"});
        verify(plugin, never()).paket(any(), any(), any(), any(), any());
        when(plugin.uhr()).thenReturn(uhr);
        befehl.onCommand(admin, null, "il", new String[]{"preset", "apply", "kampf"});
        when(plugin.texte().daten()).thenReturn(new Konfiguration.Daten(ZoneOffset.UTC, 1000, null, Map.of(), "2h"));
        befehl.onCommand(admin, null, "il", new String[]{"preset", "confirm"});
        verify(plugin, never()).paket(any(), any(), any(), any(), any());
    }

    private List<String> tab(String... args) {
        return befehl.onTabComplete(sender, null, "il", args);
    }
}
