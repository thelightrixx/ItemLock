package de.lightrixx.itemlock.paper.config;

import de.lightrixx.itemlock.model.Sperre;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.inventory.ItemStack;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import static net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.*;

public final class Texte {
    private final MiniMessage mini = MiniMessage.miniMessage();
    private volatile Konfiguration.Daten daten;
    public Texte(Konfiguration.Daten daten) { this.daten = daten; }
    public Konfiguration.Daten daten() { return daten; }
    public void ersetzen(Konfiguration.Daten neu) { daten = Objects.requireNonNull(neu); }
    public Component text(String key, TagResolver... werte) {
        return mini.deserialize(Objects.requireNonNull(daten.texte().get(key), "Nachricht fehlt: " + key), werte);
    }
    public void senden(CommandSender sender, String key, TagResolver... werte) { sender.sendMessage(text("prefix").append(text(key, werte))); }
    public TagResolver sperre(Sperre sperre) {
        return TagResolver.resolver(unparsed("ende", sperre.ende().map(e -> DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss z").withZone(daten.zone()).format(e)).orElse(daten.texte().get("permanent"))),
                unparsed("grund", sperre.grund().isBlank() ? daten.texte().get("kein-grund") : sperre.grund()),
                unparsed("ersteller", sperre.ersteller()), unparsed("material", sperre.material()));
    }
    public Component itemname(ItemStack item) {
        var meta = item.getItemMeta();
        return meta != null && meta.hasDisplayName() ? Objects.requireNonNull(meta.displayName()) : itemname(item.getType());
    }
    public Component itemname(Material typ) { return Component.translatable(typ.translationKey()); }
    public TagResolver item(Material typ) { return component("item", itemname(typ)); }
}
