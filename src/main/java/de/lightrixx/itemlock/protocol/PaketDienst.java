package de.lightrixx.itemlock.protocol;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.slf4j.Logger;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;

public interface PaketDienst extends AutoCloseable {
    static PaketDienst erstellen() { return new PacketEventsDienst(); }
    void laden(JavaPlugin plugin);
    void starten(BiFunction<ItemStack, Boolean, ItemStack> transformation, Set<UUID> bypass, Set<UUID> menues, Logger logger);
    void anzeigeBeenden();
    void auffrischen(Player spieler);
    void aufraeumen(Set<UUID> online);
    @Override void close();
}
