package de.lightrixx.itemlock.protocol;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.User;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AnzeigeTest {
    @Test void weltwechselVerwirftAlteEntityIdsNurFuerDenBetroffenenSpieler() throws Exception {
        for (var typ : List.of(PacketType.Play.Server.RESPAWN, PacketType.Play.Server.JOIN_GAME)) {
            var anzeige = new Anzeige((item, frei) -> item, Set.of(), Set.of(), mock(Logger.class));
            var id = UUID.randomUUID();
            var anderer = UUID.randomUUID();
            var feld = Anzeige.class.getDeclaredField("weltItems");
            feld.setAccessible(true);
            @SuppressWarnings("unchecked") var cache = (Map<UUID, Map<Integer, List<?>>>) feld.get(anzeige);
            cache.put(id, new ConcurrentHashMap<>(Map.of(42, List.of())));
            cache.put(anderer, new ConcurrentHashMap<>(Map.of(42, List.of())));

            var event = mock(PacketSendEvent.class);
            var user = mock(User.class);
            when(event.getUser()).thenReturn(user);
            when(user.getUUID()).thenReturn(id);
            when(event.getPacketType()).thenReturn(typ);
            anzeige.onPacketSend(event);

            var spieler = mock(Player.class);
            when(spieler.getUniqueId()).thenReturn(id);
            assertDoesNotThrow(() -> anzeige.auffrischen(spieler));
            assertTrue(cache.containsKey(anderer));
            assertFalse(cache.containsKey(id));
            verify(event, never()).markForReEncode(anyBoolean());
        }
    }
}
