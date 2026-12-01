package de.lightrixx.itemlock.protocol;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.wrapper.play.server.*;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import java.util.function.BiFunction;

final class Anzeige extends PacketListenerAbstract {
    private final BiFunction<org.bukkit.inventory.ItemStack, Boolean, org.bukkit.inventory.ItemStack> transformation;
    private final Set<UUID> bypass;
    private final Set<UUID> menues;
    private final Map<UUID, Map<Integer, List<EntityData<?>>>> weltItems = new ConcurrentHashMap<>();
    private final Logger logger;
    private final AtomicLong letzterFehler = new AtomicLong();
    Anzeige(BiFunction<org.bukkit.inventory.ItemStack, Boolean, org.bukkit.inventory.ItemStack> transformation, Set<UUID> bypass, Set<UUID> menues, Logger logger) {
        super(PacketListenerPriority.HIGHEST);
        this.transformation = transformation;
        this.bypass = bypass;
        this.menues = menues;
        this.logger = logger;
    }

    @Override public void onPacketSend(PacketSendEvent event) {
        UUID id = event.getUser().getUUID();
        if (id == null) return;
        var typ = event.getPacketType();
        boolean frei = bypass.contains(id);
        if (typ == PacketType.Play.Server.RESPAWN || typ == PacketType.Play.Server.JOIN_GAME) {
            weltItems.remove(id);
            return;
        }
        if (typ == PacketType.Play.Server.DESTROY_ENTITIES) {
            var bestand = weltItems.get(id);
            if (bestand != null) for (int entity : new WrapperPlayServerDestroyEntities(event).getEntityIds()) bestand.remove(entity);
            return;
        }
        if (typ == PacketType.Play.Server.ENTITY_METADATA) {
            var paket = new WrapperPlayServerEntityMetadata(event);
            List<EntityData<?>> items = paket.getEntityMetadata().stream().filter(d -> d.getValue() instanceof ItemStack).<EntityData<?>>map(d -> itemDaten(d, ((ItemStack) d.getValue()).copy())).toList();
            if (!items.isEmpty()) weltItems.computeIfAbsent(id, ignoriert -> new ConcurrentHashMap<>()).put(paket.getEntityId(), items);
            paket.setEntityMetadata(paket.getEntityMetadata().stream().<EntityData<?>>map(d -> d.getValue() instanceof ItemStack item ? itemDaten(d, maskieren(item, frei)) : d).toList());
            event.markForReEncode(true);
            return;
        }
        if (menues.contains(id) && typ != PacketType.Play.Server.ENTITY_EQUIPMENT) return;
        if (typ == PacketType.Play.Server.WINDOW_ITEMS) {
            var paket = new WrapperPlayServerWindowItems(event);
            paket.setItems(paket.getItems().stream().map(item -> maskieren(item, frei)).toList());
            paket.getCarriedItem().ifPresent(item -> paket.setCarriedItem(maskieren(item, frei)));
        } else if (typ == PacketType.Play.Server.SET_SLOT) {
            var paket = new WrapperPlayServerSetSlot(event);
            paket.setItem(maskieren(paket.getItem(), frei));
        } else if (typ == PacketType.Play.Server.SET_PLAYER_INVENTORY) {
            var paket = new WrapperPlayServerSetPlayerInventory(event);
            paket.setStack(maskieren(paket.getStack(), frei));
        } else if (typ == PacketType.Play.Server.SET_CURSOR_ITEM) {
            var paket = new WrapperPlayServerSetCursorItem(event);
            paket.setStack(maskieren(paket.getStack(), frei));
        } else if (typ == PacketType.Play.Server.ENTITY_EQUIPMENT) {
            var paket = new WrapperPlayServerEntityEquipment(event);
            paket.setEquipment(paket.getEquipment().stream().map(e -> new Equipment(e.getSlot(), maskieren(e.getItem(), frei))).toList());
        } else return;
        event.markForReEncode(true);
    }

    private ItemStack maskieren(ItemStack item, boolean frei) {
        if (item == null || item.isEmpty()) return item;
        try {
            var bukkit = SpigotConversionUtil.toBukkitItemStack(item);
            var anzeige = transformation.apply(bukkit, frei);
            return anzeige == bukkit ? item : SpigotConversionUtil.fromBukkitItemStack(anzeige);
        } catch (RuntimeException e) {
            long jetzt = System.currentTimeMillis(), vorher = letzterFehler.get();
            if (jetzt - vorher > 60000 && letzterFehler.compareAndSet(vorher, jetzt)) logger.error("Graue Itemanzeige fehlgeschlagen; serverseitige Sperren bleiben aktiv. Anzeige vor dem Event prüfen.", e);
            return item;
        }
    }

    private EntityData<?> itemDaten(EntityData<?> daten, ItemStack item) { return new EntityData<>(daten.getIndex(), EntityDataTypes.ITEMSTACK, item); }

    public void auffrischen(org.bukkit.entity.Player spieler) {
        var bestand = weltItems.get(spieler.getUniqueId());
        if (bestand != null) bestand.forEach((id, daten) -> PacketEvents.getAPI().getPlayerManager().sendPacket(spieler, new WrapperPlayServerEntityMetadata(id, daten)));
    }

    public void aufraeumen(Set<UUID> online) { weltItems.keySet().removeIf(id -> !online.contains(id)); }
}
