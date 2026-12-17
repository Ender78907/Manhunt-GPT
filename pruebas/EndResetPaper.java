package ar.santi.manhunt;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.bukkit.*;
import org.bukkit.event.*;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** Disposable Paper 26.4 test plugin. Never install in production. */
public class EndResetPaper extends JavaPlugin implements Listener {
  private boolean blockUnload;

  @EventHandler
  public void unload(WorldUnloadEvent event) {
    if (blockUnload && event.getWorld().getEnvironment() == World.Environment.THE_END)
      event.setCancelled(true);
  }

  @Override
  public void onEnable() {
    Bukkit.getPluginManager().registerEvents(this, this);
    Bukkit.getScheduler()
        .runTaskLater(
            this,
            () -> {
              try {
                if (!Boolean.getBoolean("manhunt.test.disposable"))
                  throw new IllegalStateException("Use only in a disposable test server.");
                World end = Bukkit.getWorld(NamespacedKey.minecraft("the_end"));
                World overworld = Bukkit.getWorld(NamespacedKey.minecraft("overworld"));
                World nether = Bukkit.getWorld(NamespacedKey.minecraft("the_nether"));
                require(end != null && overworld != null && nether != null, "three vanilla worlds");
                UUID old = end.getUID();
                String oldName = end.getName();
                long seed = end.getSeed();
                Path oldPath = end.getWorldPath().toRealPath();
                Path endMarker = oldPath.resolve("probe.txt");
                Path overworldMarker = overworld.getWorldPath().resolve("probe.txt");
                Path netherMarker = nether.getWorldPath().resolve("probe.txt");
                Files.writeString(endMarker, "old End");
                Files.writeString(overworldMarker, "overworld");
                Files.writeString(netherMarker, "nether");
                // Set a block in an explored End chunk and save it in the old dimension.
                end.getBlockAt(0, 100, 0).setType(Material.DIAMOND_BLOCK);
                end.getEnderDragonBattle().setPreviouslyKilled(true);
                end.save();
                var manhunt = Bukkit.getPluginManager().getPlugin("ManhuntGPT");
                var clazz =
                    Class.forName(
                        "ar.santi.manhunt.EndReset", true, manhunt.getClass().getClassLoader());
                var reset =
                    clazz.getDeclaredMethod("reset", World.class, java.util.logging.Logger.class);
                reset.setAccessible(true);
                blockUnload = true;
                try {
                  reset.invoke(null, end, getLogger());
                  throw new AssertionError("a cancelled unload must not reset the dimension");
                } catch (java.lang.reflect.InvocationTargetException expected) {
                  require(
                      expected.getCause() instanceof java.io.IOException, "safe unload rejection");
                } finally {
                  blockUnload = false;
                }
                require(
                    end == Bukkit.getWorld(NamespacedKey.minecraft("the_end"))
                        && Files.exists(endMarker),
                    "cancelled unload preserved world");
                try {
                  reset.invoke(null, overworld, getLogger());
                  throw new AssertionError("must not reset Overworld");
                } catch (java.lang.reflect.InvocationTargetException expected) {
                  require(
                      expected.getCause() instanceof java.io.IOException,
                      "wrong dimension rejected");
                }
                World fresh = (World) reset.invoke(null, end, getLogger());
                require(
                    fresh == Bukkit.getWorld(NamespacedKey.minecraft("the_end")),
                    "same vanilla key");
                require(
                    !old.equals(fresh.getUID()) && fresh.getSeed() == seed,
                    "new UUID and same seed");
                require(oldName.equals(fresh.getName()), "same world name");
                require(
                    !fresh.getEnderDragonBattle().hasBeenPreviouslyKilled(), "new dragon battle");
                require(
                    fresh.getBlockAt(0, 100, 0).getType() != Material.DIAMOND_BLOCK,
                    "regenerated chunk");
                require(!Files.exists(endMarker), "old dimension not reused");
                require(
                    Files.readString(overworldMarker).equals("overworld"), "overworld preserved");
                require(Files.readString(netherMarker).equals("nether"), "nether preserved");
                Path backups =
                    oldPath.getParent().getParent().getParent().resolve("manhunt-end-backups");
                try (var dirs = Files.list(backups)) {
                  require(
                      dirs.anyMatch(p -> Files.exists(p.resolve("probe.txt"))), "old End archived");
                }
                // Confirm a second reset works as well.
                UUID first = fresh.getUID();
                World second = (World) reset.invoke(null, fresh, getLogger());
                require(!first.equals(second.getUID()), "second reset");
                getLogger().info("END RESET PAPER TEST PASSED");
              } catch (Throwable e) {
                getLogger().log(java.util.logging.Level.SEVERE, "END RESET PAPER TEST FAILED", e);
              } finally {
                Bukkit.shutdown();
              }
            },
            20L);
  }

  private static void require(boolean condition, String reason) {
    if (!condition) throw new AssertionError(reason);
  }
}
