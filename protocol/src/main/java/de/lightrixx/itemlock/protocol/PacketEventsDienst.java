package de.lightrixx.itemlock.protocol;

import com.github.retrooper.packetevents.PacketEvents;
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.slf4j.Logger;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;

final class PacketEventsDienst implements PaketDienst {
    private Anzeige anzeige;
    private boolean geladen;

    @Override public void laden(JavaPlugin plugin) {
        PacketEvents.setAPI(SpigotPacketEventsBuilder.build(plugin));
        PacketEvents.getAPI().getSettings().checkForUpdates(false).bStats(false).reEncodeByDefault(false);
        PacketEvents.getAPI().load();
        geladen = true;
    }
    @Override public void starten(BiFunction<ItemStack, Boolean, ItemStack> transformation, Set<UUID> bypass, Set<UUID> menues, Logger logger) {
        anzeige = new Anzeige(transformation, bypass, menues, logger);
        PacketEvents.getAPI().getEventManager().registerListener(anzeige);
        PacketEvents.getAPI().init();
    }
    @Override public void anzeigeBeenden() { if (anzeige != null) PacketEvents.getAPI().getEventManager().unregisterListener(anzeige); }
    @Override public void auffrischen(Player spieler) { if (anzeige != null) anzeige.auffrischen(spieler); }
    @Override public void aufraeumen(Set<UUID> online) { if (anzeige != null) anzeige.aufraeumen(online); }
    @Override public void close() { if (geladen) { anzeigeBeenden(); PacketEvents.getAPI().terminate(); geladen = false; } }
}
