package de.lightrixx.itemlock.probe;

import de.lightrixx.itemlock.model.Sperre;
import de.lightrixx.itemlock.paper.ItemLock;
import de.lightrixx.itemlock.paper.display.Platzhalter;
import de.lightrixx.itemlock.paper.protection.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.entity.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.Event;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import net.kyori.adventure.text.Component;
import java.lang.reflect.Proxy;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.function.Consumer;

public final class LaufzeitProbe extends JavaPlugin {
    private ItemLock plugin;
    private int checks;
    private final ItemStack[] slots = new ItemStack[41];
    private final AtomicBoolean bypass = new AtomicBoolean();
    private final AtomicBoolean benutzt = new AtomicBoolean();
    private String artefaktHash;
    private final AtomicReference<Inventory> menue = new AtomicReference<>();
    private Player spieler;

    @Override public void onEnable() {
        getServer().getScheduler().runTask(this, () -> sicher(() -> {
            plugin = (ItemLock) Objects.requireNonNull(getServer().getPluginManager().getPlugin("ItemLock"));
            artefaktHash = HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(Path.of("plugins/ItemLock.jar"))));
            check(plugin.isEnabled(), "Plugin aktiviert");
            if (Files.exists(Path.of("runtime-first.json")) && Files.readString(Path.of("runtime-first.json")).contains(artefaktHash)) { neustart(); return; }
            pruefen();
            getServer().dispatchCommand(getServer().getConsoleSender(), "itemlock lock mace perm Laufzeitprüfung");
            warten(0);
        }));
    }

    private void pruefen() throws Exception {
        var originale = new Originale();
        var pruefung = new ItemPruefung(plugin.dienst(), originale);
        var maske = new Platzhalter(pruefung, originale, plugin.texte());
        var schutz = new SchutzListener(plugin, pruefung, originale, plugin.texte());
        spieler = spieler();
        var mace = new ItemStack(Material.MACE);
        mace.editMeta(m -> { m.displayName(Component.text("Event-Mace ÄÖÜ")); m.setUnbreakable(true); m.getPersistentDataContainer().set(new NamespacedKey("probe", "eigene-daten"), PersistentDataType.STRING, "Daten bleiben erhalten"); });
        mace.addUnsafeEnchantment(Enchantment.UNBREAKING, 3);
        byte[] vorher = mace.serializeAsBytes();
        sperren(Material.MACE, Optional.empty());
        check(pruefung.pruefen(mace).isPresent(), "Umbenannte verzauberte Variante gesperrt");
        check(maske.anzeigen(mace).getType() == Material.GRAY_STAINED_GLASS_PANE, "Graue Anzeige");
        check(Arrays.equals(vorher, mace.serializeAsBytes()), "Anzeige verändert Original nicht");
        check(maske.anzeigen(mace, true).equals(mace), "Bypass sieht Original");
        check(pruefung.pruefen(new ItemStack(Material.DIAMOND)).isEmpty(), "Andere Items bleiben frei");

        var bundle = new ItemStack(Material.BUNDLE);
        bundle.editMeta(m -> ((BundleMeta) m).setItems(List.of(mace)));
        var shulker = new ItemStack(Material.SHULKER_BOX);
        shulker.editMeta(m -> { var blockMeta = (BlockStateMeta) m; var box = (ShulkerBox) blockMeta.getBlockState(); box.getInventory().setItem(0, bundle); blockMeta.setBlockState(box); });
        check(pruefung.pruefen(bundle).orElseThrow().inhalt(), "Bündelinhalt erkannt");
        check(pruefung.pruefen(shulker).orElseThrow().inhalt(), "Shulker mit Bündel erkannt");
        byte[] boxVorher = shulker.serializeAsBytes();
        check(maske.anzeigen(shulker).getType() == Material.GRAY_STAINED_GLASS_PANE, "Verschachtelter Behälter maskiert");
        check(Arrays.equals(boxVorher, shulker.serializeAsBytes()), "Behälterdaten bleiben erhalten");

        var traeger = originale.sichern(mace);
        check(traeger.getType() == Material.BARRIER, "Ausrüstungsträger wirkungslos");
        check(originale.lesen(traeger).orElseThrow().equals(mace), "Vollständige Wiederherstellung");
        check(originale.lesen(ItemStack.deserializeBytes(traeger.serializeAsBytes())).orElseThrow().equals(mace), "Träger übersteht native Serialisierung");
        Files.write(Path.of("original-item.bin"), mace.serializeAsBytes());
        Files.write(Path.of("saved-carrier.bin"), traeger.serializeAsBytes());

        var umwandlung = Class.forName("de.lightrixx.itemlock.libs.io.github.retrooper.packetevents.util.SpigotConversionUtil");
        Object paketItem = umwandlung.getMethod("fromBukkitItemStack", ItemStack.class).invoke(null, mace);
        var zurueck = (ItemStack) umwandlung.getMethod("toBukkitItemStack", paketItem.getClass()).invoke(null, paketItem);
        check(zurueck.equals(mace), "Eingebettete PacketEvents-Konvertierung erhält eigene Daten");
        var grau = de.lightrixx.itemlock.libs.io.github.retrooper.packetevents.util.SpigotConversionUtil.fromBukkitItemStack(maske.anzeigen(mace));
        var paket = new de.lightrixx.itemlock.libs.com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetSlot(0, 1, 0, grau);
        var version = de.lightrixx.itemlock.libs.com.github.retrooper.packetevents.PacketEvents.getAPI().getServerManager().getVersion().toClientVersion();
        io.netty.buffer.ByteBuf puffer = io.netty.buffer.Unpooled.buffer();
        try {
            paket.setClientVersion(version); paket.setBuffer(puffer); paket.write();
            check(puffer.readableBytes() > 5, "Platzhalter wird als Inventarpaket serialisiert");
            var gelesen = new de.lightrixx.itemlock.libs.com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetSlot(0, 0, 0, grau);
            gelesen.setClientVersion(version); gelesen.setBuffer(puffer); gelesen.read();
            check(de.lightrixx.itemlock.libs.io.github.retrooper.packetevents.util.SpigotConversionUtil.toBukkitItemStack(gelesen.getItem()).getType() == Material.GRAY_STAINED_GLASS_PANE, "Inventarpaket erhält grauen Platzhalter");
        } finally { puffer.release(); }

        slots[0] = mace;
        var benutzen = new PlayerInteractEvent(spieler, Action.RIGHT_CLICK_AIR, mace, null, BlockFace.SELF, EquipmentSlot.HAND);
        benutzen.setUseInteractedBlock(Event.Result.DENY);
        getServer().getPluginManager().callEvent(benutzen);
        check(benutzen.useItemInHand() == Event.Result.DENY, "Auch vorab als abgebrochen gemeldete Interaktion gesperrt");
        var wechsel = new PlayerSwapHandItemsEvent(spieler, null, mace);
        getServer().getPluginManager().callEvent(wechsel);
        check(wechsel.isCancelled(), "Nebenhandwechsel gesperrt");
        bypass.set(true);
        var frei = new PlayerSwapHandItemsEvent(spieler, null, mace);
        getServer().getPluginManager().callEvent(frei);
        check(!frei.isCancelled(), "Expliziter Bypass greift");
        bypass.set(false);

        var stand = Bukkit.getWorlds().getFirst().spawn(new Location(Bukkit.getWorlds().getFirst(), 0, 105, 0), ArmorStand.class);
        try {
            var nehmen = new PlayerArmorStandManipulateEvent(spieler, stand, new ItemStack(Material.AIR), mace, EquipmentSlot.HAND, EquipmentSlot.HAND);
            getServer().getPluginManager().callEvent(nehmen);
            check(nehmen.isCancelled(), "Eigenes Rüstungsständer-Ereignis blockiert gesperrte Entnahme");
            var setzen = new PlayerArmorStandManipulateEvent(spieler, stand, mace, new ItemStack(Material.AIR), EquipmentSlot.HAND, EquipmentSlot.HAND);
            getServer().getPluginManager().callEvent(setzen);
            check(setzen.isCancelled(), "Eigenes Rüstungsständer-Ereignis blockiert gesperrtes Einsetzen");
            var gezielt = new PlayerInteractAtEntityEvent(spieler, stand, new Vector(), EquipmentSlot.HAND);
            getServer().getPluginManager().callEvent(gezielt);
            check(gezielt.isCancelled(), "Gezielte Entity-Interaktion hat eigene Schutzprüfung");
            bypass.set(true);
            var erlaubt = new PlayerArmorStandManipulateEvent(spieler, stand, mace, new ItemStack(Material.AIR), EquipmentSlot.HAND, EquipmentSlot.HAND);
            getServer().getPluginManager().callEvent(erlaubt);
            check(!erlaubt.isCancelled(), "Rüstungsständer beachtet ausdrücklich vergebenen Bypass");
        } finally { bypass.set(false); stand.remove(); }

        var quelle = Bukkit.createInventory(null, 9);
        var ziel = Bukkit.createInventory(null, 9);
        quelle.setItem(0, shulker);
        var transport = new InventoryMoveItemEvent(quelle, shulker, ziel, true);
        getServer().getPluginManager().callEvent(transport);
        check(transport.isCancelled(), "Trichtertransport verschachtelter Behälter gesperrt");
        check(quelle.getItem(0).equals(shulker), "Quelle bleibt vollständig erhalten");
        var block = Bukkit.getWorlds().getFirst().getBlockAt(0, 100, 0);
        block.setType(Material.CHEST);
        ((Container) block.getState()).getInventory().setItem(0, mace);
        slots[0] = new ItemStack(Material.DIAMOND);
        var abbauen = new BlockBreakEvent(block, spieler);
        getServer().getPluginManager().callEvent(abbauen);
        check(abbauen.isCancelled(), "Platzierter Behälter kann nicht als Umgehung abgebaut werden");
        var dispenser = new BlockDispenseEvent(block, mace, new Vector());
        getServer().getPluginManager().callEvent(dispenser);
        check(dispenser.isCancelled(), "Automatisches Auswerfen gesperrt");
        var ofen = new org.bukkit.event.inventory.FurnaceSmeltEvent(block, new ItemStack(Material.IRON_ORE), mace);
        getServer().getPluginManager().callEvent(ofen);
        check(ofen.isCancelled(), "Verarbeitungsresultat gesperrt");
        var recipe = new ShapedRecipe(new NamespacedKey(this, "crafter-test"), mace).shape("A").setIngredient('A', Material.DIAMOND);
        var crafter = new CrafterCraftEvent(block, recipe, mace);
        getServer().getPluginManager().callEvent(crafter);
        check(crafter.isCancelled(), "Crafterresultat gesperrt");

        var drop = block.getWorld().dropItem(block.getLocation().add(0, 2, 0), mace);
        var aufnehmen = new EntityPickupItemEvent(spieler, drop, 0);
        getServer().getPluginManager().callEvent(aufnehmen);
        check(!aufnehmen.isCancelled(), "Spieler dürfen gesperrte Bodendrops aufnehmen");
        drop.remove();

        sperren(Material.SHIELD, Optional.empty());
        slots[0] = new ItemStack(Material.SHIELD);
        benutzt.set(true);
        bypass.set(true);
        schutz.ausruestung(spieler, false);
        check(benutzt.get(), "Bypass darf laufende Schildbenutzung fortsetzen");
        bypass.set(false);
        schutz.ausruestung(spieler, false);
        check(!benutzt.get(), "Schon begonnene Schildbenutzung wird bei Sperre beendet");
        plugin.dienst().entfernen("minecraft:shield", plugin.dienst().aktiv("minecraft:shield").orElseThrow());
        slots[0] = new ItemStack(Material.DIAMOND);

        var elytra = new ItemStack(Material.ELYTRA);
        elytra.editMeta(m -> { m.displayName(Component.text("Event-Elytra")); ((org.bukkit.inventory.meta.Damageable) m).setDamage(7); });
        sperren(Material.ELYTRA, Optional.empty());
        slots[38] = elytra;
        schutz.ausruestung(spieler, false);
        check(originale.traeger(slots[38]), "Bereits angelegte Elytra wird wirkungslos");
        var gleiten = new EntityToggleGlideEvent(spieler, true);
        getServer().getPluginManager().callEvent(gleiten);
        check(gleiten.isCancelled(), "Gleiten mit gesperrter Elytra verhindert");
        plugin.dienst().entfernen("minecraft:elytra", plugin.dienst().aktiv("minecraft:elytra").orElseThrow());
        schutz.ausruestung(spieler, false);
        check(slots[38].equals(elytra), "Elytra einschließlich Name und Haltbarkeit wiederhergestellt");

        plugin.menues().haupt(spieler);
        check(menue.get().getItem(11).getType() == Material.CHEST, "Hauptmenü mit realen Itemmetadaten");
        plugin.menues().katalog(spieler, "mace", 0, false);
        check(menue.get().getItem(0).getType() == Material.MACE, "Katalogfilter");
        Object holder = menue.get().getHolder();
        var feld = holder.getClass().getDeclaredField("aktionen"); feld.setAccessible(true);
        @SuppressWarnings("unchecked") var aktionen = (Map<Integer, Consumer<Player>>) feld.get(holder);
        aktionen.get(0).accept(spieler);
        check(menue.get().getItem(32).getType() == Material.LIME_CONCRETE, "Sperreditor erstellt");
        check(menue.get().getItem(28).getType() == Material.CLOCK, "Freie Zeiteingabe vorhanden");
        plugin.dienst().entfernen("minecraft:mace", plugin.dienst().aktiv("minecraft:mace").orElseThrow());
        check(maske.anzeigen(mace).equals(mace), "Freigabe stellt normale Anzeige wieder her");
        plugin.neuLaden(getServer().getConsoleSender());
        check(plugin.texte().daten().zone().equals(ZoneId.of("Europe/Berlin")), "Konfiguration neu geladen");
    }

    private void warten(int ticks) {
        getServer().getScheduler().runTaskLater(this, () -> sicher(() -> {
            var mace = plugin.dienst().aktiv("minecraft:mace");
            if (mace.isEmpty()) { if (ticks > 100) throw new IllegalStateException("I/O-Zeitüberschreitung"); warten(ticks + 1); return; }
            check(mace.get().grund().equals("Laufzeitprüfung"), "Befehl und asynchrone Speicherung");
            check(Files.readString(plugin.getDataFolder().toPath().resolve("sperren.yml")).contains("Laufzeitprüfung"), "Änderung auf Datenträger");
            sperren(Material.ELYTRA, Optional.of(Instant.now().plusSeconds(1)));
            getServer().dispatchCommand(getServer().getConsoleSender(), "itemlock diagnostics");
            erfolg("first");
        }), 1);
    }
    private void neustart() throws Exception {
        check(plugin.dienst().aktiv("minecraft:mace").isPresent(), "Permanente Sperre nach Neustart aktiv");
        check(plugin.dienst().aktiv("minecraft:mace").orElseThrow().grund().equals("Laufzeitprüfung"), "Grund nach Neustart erhalten");
        check(plugin.dienst().aktiv("minecraft:elytra").isEmpty(), "Zeitgebundene Sperre während Ausschaltzeit abgelaufen");
        var traeger = ItemStack.deserializeBytes(Files.readAllBytes(Path.of("saved-carrier.bin")));
        var original = ItemStack.deserializeBytes(Files.readAllBytes(Path.of("original-item.bin")));
        check(new Originale().lesen(traeger).orElseThrow().equals(original), "Ausrüstungsoriginal nach Serverneustart rekonstruierbar");
        erfolg("restart");
    }
    private void sperren(Material typ, Optional<Instant> ende) throws Exception {
        var key = typ.getKey().toString();
        plugin.dienst().setzen(new Sperre(key, Instant.now(), ende, "Laufzeitprobe", "Eventprüfung"), plugin.dienst().aktiv(key));
    }
    private Player spieler() {
        var inv = (PlayerInventory) Proxy.newProxyInstance(PlayerInventory.class.getClassLoader(), new Class[]{PlayerInventory.class}, (proxy, methode, args) -> switch (methode.getName()) {
            case "getItem" -> slots[args[0] instanceof Integer i ? i : switch ((EquipmentSlot) args[0]) { case HAND -> 0; case OFF_HAND -> 40; case FEET -> 36; case LEGS -> 37; case CHEST -> 38; case HEAD -> 39; default -> 0; }];
            case "setItem" -> { slots[(Integer) args[0]] = (ItemStack) args[1]; yield null; }
            case "getChestplate" -> slots[38];
            case "getItemInMainHand" -> slots[0];
            case "getItemInOffHand" -> slots[40];
            case "getSize" -> 41;
            case "getContents" -> slots.clone();
            case "getArmorContents" -> Arrays.copyOfRange(slots, 36, 40);
            case "toString" -> "ProbeInventar";
            default -> throw new UnsupportedOperationException(methode.getName());
        });
        UUID id = UUID.nameUUIDFromBytes("ItemLock-Pruefung".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class[]{Player.class}, (proxy, methode, args) -> switch (methode.getName()) {
            case "getUniqueId" -> id;
            case "getName" -> "ItemLockPruefung";
            case "getInventory" -> inv;
            case "hasPermission" -> args[0].equals("itemlock.bypass") ? bypass.get() : true;
            case "isOnline" -> true;
            case "isGliding" -> false;
            case "hasActiveItem" -> benutzt.get();
            case "getActiveItem" -> slots[0];
            case "clearActiveItem" -> { benutzt.set(false); yield null; }
            case "getWorld" -> Bukkit.getWorlds().getFirst();
            case "getGameMode" -> GameMode.SURVIVAL;
            case "getServer" -> getServer();
            case "sendMessage", "sendActionBar", "updateInventory", "setGliding", "closeInventory" -> null;
            case "openInventory" -> { menue.set((Inventory) args[0]); yield null; }
            case "hashCode" -> id.hashCode();
            case "equals" -> proxy == args[0];
            case "toString" -> "ItemLockPruefung";
            default -> throw new UnsupportedOperationException(methode.getName());
        });
    }
    private void check(boolean bedingung, String name) { if (!bedingung) throw new AssertionError(name); checks++; getSLF4JLogger().info("PROBE_OK {}", name); }
    private void erfolg(String phase) throws Exception {
        Files.writeString(Path.of("runtime-" + phase + ".json"), "{\"version\":\"" + plugin.getPluginMeta().getVersion() + "\",\"paper\":\"" + Bukkit.getMinecraftVersion() + "\",\"sha256\":\"" + artefaktHash + "\",\"checks\":" + checks + "}");
        getSLF4JLogger().info("ITEMLOCK_LAUFZEIT_OK {}: {} Prüfungen", phase, checks);
        Bukkit.shutdown();
    }
    private void sicher(Schritt schritt) { try { schritt.run(); } catch (Throwable e) { getSLF4JLogger().error("ITEMLOCK_LAUFZEIT_FEHLER", e); Bukkit.shutdown(); } }
    @FunctionalInterface private interface Schritt { void run() throws Exception; }
}
