package de.lightrixx.itemlock.paper.command;

import de.lightrixx.itemlock.model.Sperre;
import de.lightrixx.itemlock.paper.ItemLock;
import de.lightrixx.itemlock.paper.protection.Originale;
import de.lightrixx.itemlock.service.SperrDienst;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ItemLockBefehlTest {
    private final ItemLock plugin = mock(ItemLock.class);
    private final CommandSender sender = mock(CommandSender.class);
    private final ItemLockBefehl befehl = new ItemLockBefehl(plugin, new Originale());

    @Test void einzelrechteFunktionierenOhneAnsichtsrecht() {
        when(sender.hasPermission("itemlock.manage")).thenReturn(true);
        assertEquals(List.of("lock", "menu", "unlock"), tab(""));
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

    private List<String> tab(String... args) {
        return befehl.onTabComplete(sender, null, "il", args);
    }
}
