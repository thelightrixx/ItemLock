package de.lightrixx.itemlock.paper.protection;

import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;
import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import de.lightrixx.itemlock.paper.config.Texte;
import de.lightrixx.itemlock.paper.gui.VerwaltungsInventar;
import io.papermc.paper.event.player.PlayerPurchaseEvent;
import org.bukkit.block.Container;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.enchantment.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.*;

public final class SchutzListener implements Listener {
    private final JavaPlugin plugin;
    private final ItemPruefung pruefung;
    private final Originale originale;
    private final Texte texte;
    private final Map<UUID, Long> hinweise = new HashMap<>();

    public SchutzListener(JavaPlugin plugin, ItemPruefung pruefung, Originale originale, Texte texte) {
        this.plugin = plugin; this.pruefung = pruefung; this.originale = originale; this.texte = texte;
    }

    public static boolean bypass(Player spieler) { return spieler.hasPermission("itemlock.bypass"); }

    public void ausruestung(Player spieler, boolean beenden) {
        var inventar = spieler.getInventory();
        if (beenden || bypass(spieler)) { originale.wiederherstellen(inventar); return; }
        for (int slot = 36; slot <= 39; slot++) {
            var item = inventar.getItem(slot);
            var original = originale.lesen(item);
            if (original.isPresent()) {
                if (pruefung.pruefen(original.get()).isEmpty()) inventar.setItem(slot, original.get());
            } else if (pruefung.pruefen(item).isPresent()) inventar.setItem(slot, originale.sichern(item));
        }
        if (spieler.hasActiveItem() && pruefung.pruefen(spieler.getActiveItem()).isPresent()) spieler.clearActiveItem();
        if (spieler.isGliding() && pruefung.pruefen(inventar.getChestplate()).isPresent()) spieler.setGliding(false);
    }

    private void normalisieren(Inventory inventar, boolean bypass) {
        for (int slot = 0; slot < inventar.getSize(); slot++) {
            final int platz = slot;
            var item = inventar.getItem(slot);
            if (!originale.traeger(item) || !(bypass || pruefung.pruefen(item).isEmpty())) continue;
            // Beschädigte Sicherungen bleiben liegen; Spielerdaten werden nie durch eine Ausnahme verworfen.
            try { originale.lesen(item).ifPresent(original -> inventar.setItem(platz, original)); }
            catch (RuntimeException ignored) { }
        }
    }

    private boolean blockieren(Player spieler, Cancellable event, ItemStack... items) {
        if (bypass(spieler)) return false;
        var treffer = pruefung.pruefen(items);
        if (treffer.isEmpty()) return false;
        event.setCancelled(true);
        hinweis(spieler, treffer.get());
        return true;
    }

    private void hinweis(Player spieler, ItemPruefung.Treffer treffer) {
        long jetzt = System.currentTimeMillis();
        if (jetzt - hinweise.getOrDefault(spieler.getUniqueId(), 0L) < texte.daten().hinweisMillis()) return;
        hinweise.put(spieler.getUniqueId(), jetzt);
        if (treffer.sperre().isEmpty()) spieler.sendActionBar(texte.text("sperre.grenze"));
        else if (treffer.inhalt()) spieler.sendActionBar(texte.text("sperre.verschachtelt", texte.sperre(treffer.sperre().get())));
        else spieler.sendActionBar(texte.text("sperre.blockiert", texte.sperre(treffer.sperre().get())));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void klicken(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player spieler) || event.getView().getTopInventory().getHolder() instanceof VerwaltungsInventar) return;
        normalisieren(event.getView().getTopInventory(), bypass(spieler));
        normalisieren(spieler.getInventory(), bypass(spieler));
        if (event instanceof InventoryCreativeEvent && originale.traeger(event.getCursor())) { event.setCancelled(true); return; }
        ItemStack hotbar = event.getHotbarButton() >= 0 ? spieler.getInventory().getItem(event.getHotbarButton()) : null;
        ItemStack offhand = event.getClick() == ClickType.SWAP_OFFHAND ? spieler.getInventory().getItemInOffHand() : null;
        if (blockieren(spieler, event, event.getCurrentItem(), event.getCursor(), hotbar, offhand)) { synchronisieren(spieler); return; }
        if (event.getSlotType() == InventoryType.SlotType.RESULT && blockieren(spieler, event, event.getView().getTopInventory().getContents())) synchronisieren(spieler);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void ziehen(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player spieler) || event.getView().getTopInventory().getHolder() instanceof VerwaltungsInventar) return;
        if (blockieren(spieler, event, event.getOldCursor())) { synchronisieren(spieler); return; }
        for (int slot : event.getRawSlots()) if (blockieren(spieler, event, event.getView().getItem(slot))) { synchronisieren(spieler); return; }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void oeffnen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player spieler) {
            normalisieren(event.getInventory(), bypass(spieler));
            ausruestung(spieler, false);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void fallenlassen(PlayerDropItemEvent event) {
        if (!blockieren(event.getPlayer(), event, event.getItemDrop().getItemStack())) {
            originale.lesen(event.getItemDrop().getItemStack()).ifPresent(event.getItemDrop()::setItemStack);
        }
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void handwechsel(PlayerSwapHandItemsEvent event) { blockieren(event.getPlayer(), event, event.getMainHandItem(), event.getOffHandItem()); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void auswahl(PlayerItemHeldEvent event) { blockieren(event.getPlayer(), event, event.getPlayer().getInventory().getItem(event.getNewSlot())); }
    @EventHandler(priority = EventPriority.HIGHEST)
    public void benutzen(PlayerInteractEvent event) {
        if (blockieren(event.getPlayer(), event, event.getItem())) return;
        if (event.getClickedBlock() != null) {
            var state = event.getClickedBlock().getState();
            if (state instanceof InventoryHolder holder && !(state instanceof Container)) blockieren(event.getPlayer(), event, holder.getInventory().getContents());
        }
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void platzieren(BlockPlaceEvent event) { blockieren(event.getPlayer(), event, event.getItemInHand()); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void verbrauchen(PlayerItemConsumeEvent event) { blockieren(event.getPlayer(), event, event.getItem()); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void verschleiss(PlayerItemDamageEvent event) { blockieren(event.getPlayer(), event, event.getItem()); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void werfen(PlayerLaunchProjectileEvent event) { blockieren(event.getPlayer(), event, event.getItemStack()); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void bogen(EntityShootBowEvent event) {
        if (event.getEntity() instanceof Player spieler) blockieren(spieler, event, event.getBow(), event.getConsumable());
        else if (pruefung.pruefen(event.getBow(), event.getConsumable()).isPresent()) event.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void gleiten(EntityToggleGlideEvent event) {
        if (event.isGliding() && event.getEntity() instanceof Player spieler) blockieren(spieler, event, spieler.getInventory().getChestplate());
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void totem(EntityResurrectEvent event) {
        if (event.getEntity() instanceof Player spieler && event.getHand() != null) blockieren(spieler, event, spieler.getInventory().getItem(event.getHand()));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void abbauen(BlockBreakEvent event) {
        if (blockieren(event.getPlayer(), event, event.getPlayer().getInventory().getItemInMainHand())) return;
        if (event.getBlock().getType().isItem() && blockieren(event.getPlayer(), event, new ItemStack(event.getBlock().getType()))) return;
        if (event.getBlock().getState() instanceof InventoryHolder container) blockieren(event.getPlayer(), event, container.getInventory().getContents());
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void angriff(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player spieler && blockieren(spieler, event, spieler.getInventory().getItemInMainHand())) return;
        if (event.getEntity() instanceof ItemFrame rahmen && pruefung.pruefen(rahmen.getItem()).isPresent()) {
            if (!(event.getDamager() instanceof Player spieler) || !bypass(spieler)) event.setCancelled(true);
        }
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void entityBenutzen(PlayerInteractEntityEvent event) {
        var spieler = event.getPlayer();
        if (blockieren(spieler, event, spieler.getInventory().getItem(event.getHand()))) return;
        if (event.getRightClicked() instanceof ItemFrame rahmen) blockieren(spieler, event, rahmen.getItem());
        if (event.getRightClicked() instanceof ArmorStand stand) {
            if (blockieren(spieler, event, stand.getEquipment().getArmorContents())) return;
            blockieren(spieler, event, stand.getEquipment().getItemInMainHand(), stand.getEquipment().getItemInOffHand());
        }
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void entityGezieltBenutzen(PlayerInteractAtEntityEvent event) { entityBenutzen(event); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void ruestungsstaender(PlayerArmorStandManipulateEvent event) {
        blockieren(event.getPlayer(), event, event.getPlayerItem(), event.getArmorStandItem());
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void rahmen(HangingBreakEvent event) {
        if (event instanceof HangingBreakByEntityEvent durch && durch.getRemover() instanceof Player spieler && bypass(spieler)) return;
        if (event.getEntity() instanceof ItemFrame rahmen && pruefung.pruefen(rahmen.getItem()).isPresent()) event.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void eimerFuellen(PlayerBucketFillEvent event) { blockieren(event.getPlayer(), event, event.getItemStack(), new ItemStack(event.getBucket())); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void eimerLeeren(PlayerBucketEmptyEvent event) { blockieren(event.getPlayer(), event, event.getItemStack(), new ItemStack(event.getBucket())); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void angeln(PlayerFishEvent event) { blockieren(event.getPlayer(), event, event.getPlayer().getInventory().getItemInMainHand(), event.getPlayer().getInventory().getItemInOffHand()); }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void rezept(PrepareItemCraftEvent event) {
        if (event.getView().getPlayer() instanceof Player spieler && bypass(spieler)) return;
        if (pruefung.pruefen(event.getInventory().getMatrix()).isPresent() || pruefung.pruefen(event.getInventory().getResult()).isPresent()) event.getInventory().setResult(null);
    }
    @EventHandler(priority = EventPriority.HIGHEST)
    public void ergebnis(PrepareInventoryResultEvent event) {
        if (event.getView().getPlayer() instanceof Player spieler && bypass(spieler)) return;
        if (pruefung.pruefen(event.getInventory().getContents()).isPresent() || pruefung.pruefen(event.getResult()).isPresent()) event.setResult(null);
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void handeln(PlayerPurchaseEvent event) {
        if (blockieren(event.getPlayer(), event, event.getTrade().getResult())) return;
        blockieren(event.getPlayer(), event, event.getTrade().getIngredients().toArray(ItemStack[]::new));
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void verzaubern(EnchantItemEvent event) { blockieren(event.getEnchanter(), event, event.getItem()); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void verzauberungVorbereiten(PrepareItemEnchantEvent event) { blockieren(event.getEnchanter(), event, event.getItem()); }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void transport(InventoryMoveItemEvent event) { if (pruefung.pruefen(event.getItem()).isPresent()) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void trichterAufnahme(InventoryPickupItemEvent event) { if (pruefung.pruefen(event.getItem().getItemStack()).isPresent()) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void mobAufnahme(EntityPickupItemEvent event) { if (!(event.getEntity() instanceof Player) && pruefung.pruefen(event.getItem().getItemStack()).isPresent()) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void auswerfen(BlockDispenseEvent event) { if (pruefung.pruefen(event.getItem()).isPresent()) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void crafter(CrafterCraftEvent event) {
        if (pruefung.pruefen(event.getResult()).isPresent() || (event.getBlock().getState() instanceof Container container && pruefung.pruefen(container.getInventory().getContents()).isPresent())) event.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void schmelzen(FurnaceSmeltEvent event) { if (pruefung.pruefen(event.getSource(), event.getResult()).isPresent()) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void kochen(BlockCookEvent event) { if (pruefung.pruefen(event.getSource(), event.getResult()).isPresent()) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void brennen(FurnaceBurnEvent event) { if (pruefung.pruefen(event.getFuel()).isPresent()) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void brauen(BrewEvent event) {
        if (pruefung.pruefen(event.getContents().getContents()).isPresent() || pruefung.pruefen(event.getResults().toArray(ItemStack[]::new)).isPresent()) event.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void brauBrennstoff(BrewingStandFuelEvent event) { if (pruefung.pruefen(event.getFuel()).isPresent()) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void explosion(EntityExplodeEvent event) { event.blockList().removeIf(this::geschuetzterBlock); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void blockExplosion(BlockExplodeEvent event) { event.blockList().removeIf(this::geschuetzterBlock); }
    private boolean geschuetzterBlock(org.bukkit.block.Block block) {
        return (block.getType().isItem() && pruefung.pruefen(new ItemStack(block.getType())).isPresent()) || (block.getState() instanceof InventoryHolder container && pruefung.pruefen(container.getInventory().getContents()).isPresent());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void tod(PlayerDeathEvent event) {
        var drops = event.getDrops();
        for (int i = 0; i < drops.size(); i++) {
            var original = originale.lesen(drops.get(i));
            if (original.isPresent()) drops.set(i, original.get());
        }
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void spawn(ItemSpawnEvent event) { originale.lesen(event.getEntity().getItemStack()).ifPresent(event.getEntity()::setItemStack); }
    @EventHandler(priority = EventPriority.HIGHEST)
    public void beitritt(PlayerJoinEvent event) { ausruestung(event.getPlayer(), false); }
    @EventHandler(priority = EventPriority.HIGHEST)
    public void verlassen(PlayerQuitEvent event) {
        ausruestung(event.getPlayer(), true);
        hinweise.remove(event.getPlayer().getUniqueId());
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void ruestungGeaendert(PlayerArmorChangeEvent event) {
        if (!plugin.isEnabled()) return;
        try { plugin.getServer().getScheduler().runTask(plugin, () -> { if (event.getPlayer().isOnline()) ausruestung(event.getPlayer(), false); }); }
        catch (IllegalPluginAccessException ignored) { }
    }
    private void synchronisieren(Player spieler) { plugin.getServer().getScheduler().runTask(plugin, () -> { if (spieler.isOnline()) spieler.updateInventory(); }); }
}
