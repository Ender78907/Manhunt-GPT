package ar.santi.manhunt;

import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CompassMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

final class Tracker {
  private final NamespacedKey key;
  private final Map<UUID, Location> exits = new HashMap<>();

  Tracker(Plugin plugin) {
    key = new NamespacedKey(plugin, "tracker");
  }

  void left(Location from) {
    exits.put(from.getWorld().getUID(), from.clone());
  }

  void reset() {
    exits.clear();
  }

  boolean isTracker(ItemStack item) {
    return item != null
        && item.getType() == Material.COMPASS
        && item.hasItemMeta()
        && item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
  }

  void remove(Player p) {
    var inv = p.getInventory();
    for (int i = 0; i < inv.getSize(); i++) if (isTracker(inv.getItem(i))) inv.setItem(i, null);
    if (isTracker(p.getItemOnCursor())) p.setItemOnCursor(null);
  }

  void update(Player p, Player runner, boolean supply) {
    var inv = p.getInventory();
    int slot = -1;
    for (int i = 0; i < inv.getSize(); i++) {
      if (isTracker(inv.getItem(i))) {
        slot = i;
        break;
      }
    }
    if (slot < 0 && (!supply || isTracker(p.getItemOnCursor()))) return;
    boolean same = p.getWorld().equals(runner.getWorld());
    Location target = same ? runner.getLocation() : exits.get(p.getWorld().getUID());
    String mode = same ? runner.getName() : target == null ? "Sin rastro" : "Última salida";
    String dimension =
        switch (runner.getWorld().getEnvironment()) {
          case NORMAL -> "Overworld";
          case NETHER -> "Nether";
          case THE_END -> "End";
          default -> runner.getWorld().getName();
        };
    Component name =
        Component.text("Tracker • " + mode + " • " + dimension, NamedTextColor.AQUA)
            .decoration(TextDecoration.ITALIC, false);
    if (slot < 0) {
      slot = inv.getItem(8) == null || inv.getItem(8).getType().isAir() ? 8 : inv.firstEmpty();
      if (slot < 0) {
        p.sendMessage("Dejá un espacio libre y escribí /mh brujula.");
        return;
      }
    }
    ItemStack item = inv.getItem(slot);
    if (item == null || item.getType().isAir()) item = new ItemStack(Material.COMPASS);
    CompassMeta meta = (CompassMeta) item.getItemMeta();
    Location block =
        target == null
            ? null
            : new Location(
                target.getWorld(), target.getBlockX(), target.getBlockY(), target.getBlockZ());
    if (isTracker(item)
        && Objects.equals(meta.displayName(), name)
        && Objects.equals(meta.getLodestone(), block)) return;
    meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
    meta.displayName(name);
    if (block == null) meta.clearLodestone();
    else {
      meta.setLodestone(block);
      meta.setLodestoneTracked(false);
    }
    item.setItemMeta(meta);
    inv.setItem(slot, item);
  }
}
