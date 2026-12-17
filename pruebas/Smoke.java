package ar.santi.manhunt;

import java.lang.reflect.Proxy;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;
import org.bukkit.*;
import org.bukkit.boss.DragonBattle;
import org.bukkit.boss.DragonBattle.RespawnPhase;
import org.bukkit.entity.EnderDragon;
import org.bukkit.plugin.Plugin;
import org.mockbukkit.mockbukkit.*;
import org.mockbukkit.mockbukkit.entity.EnderDragonMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

public class Smoke {
  static class Flat extends WorldMock {
    @Override
    public CompletableFuture<Chunk> getChunkAtAsync(int x, int z, boolean gen, boolean urgent) {
      return CompletableFuture.completedFuture(getChunkAt(x, z));
    }

    @Override
    public boolean addPluginChunkTicket(int x, int z, Plugin p) {
      return true;
    }

    @Override
    public boolean removePluginChunkTicket(int x, int z, Plugin p) {
      return true;
    }
  }

  static class End extends Flat {
    boolean killed = true, accept = true;
    int attempts;
    EnderDragon dragon;
    RespawnPhase phase = RespawnPhase.NONE;
    final DragonBattle battle =
        (DragonBattle)
            Proxy.newProxyInstance(
                DragonBattle.class.getClassLoader(),
                new Class<?>[] {DragonBattle.class},
                (proxy, method, args) ->
                    switch (method.getName()) {
                      case "hasBeenPreviouslyKilled" -> killed;
                      case "getEnderDragon" -> dragon;
                      case "getRespawnPhase" -> phase;
                      case "initiateRespawn" -> {
                        assert args.length == 1 && ((Collection<?>) args[0]).isEmpty();
                        attempts++;
                        if (accept) phase = RespawnPhase.START;
                        yield accept;
                      }
                      default -> throw new AssertionError(method);
                    });

    @Override
    public DragonBattle getEnderDragonBattle() {
      return battle;
    }

    @Override
    public boolean isChunkLoaded(int x, int z) {
      return true;
    }
  }

  public static void main(String[] args) throws Exception {
    var s =
        MockBukkit.mock(
            new ServerMock() {
              @Override
              public java.util.Iterator<org.bukkit.advancement.Advancement> advancementIterator() {
                return java.util.Collections.emptyIterator();
              }
            });
    try {
      var w = new Flat();
      w.setName("world");
      s.addWorld(w);
      var plugin = MockBukkit.load(Manhunt.class);
      System.out.println(plugin + " / " + plugin.isEnabled());
      // MockBukkit has no real Paper dimension storage. The file-backed reset
      // is tested separately on the actual Paper server.
      assert plugin.getConfig().getBoolean("reiniciar-end");
      plugin.getConfig().set("reiniciar-end", false);
      var p = s.addPlayer("JugadorUno");
      var q = s.addPlayer("JugadorDos");
      p.setOp(false);
      q.setOp(false);
      assert !p.isOp() && !q.isOp();
      assert p.hasPermission("manhunt.start") && p.hasPermission("manhunt.goal");
      assert q.hasPermission("manhunt.start") && q.hasPermission("manhunt.goal");
      assert !p.hasPermission("manhunt.admin");
      var field = Manhunt.class.getDeclaredField("round");
      field.setAccessible(true);
      assert s.getPluginManager().isPluginEnabled(plugin);
      p.getInventory().setItem(1, new org.bukkit.inventory.ItemStack(Material.DIAMOND));
      p.performCommand("mh start");
      p.performCommand("mh listo");
      q.performCommand("mh cancelar");
      assert field.get(plugin) == null;
      assert p.getInventory().getItem(1).getType() == Material.DIAMOND;
      p.performCommand("mh goal 1");
      p.performCommand("mh start");
      var r = (Round) field.get(plugin);
      assert r != null;
      p.performCommand("mh listo");
      q.performCommand("mh listo");
      s.getScheduler().performTicks(80);
      System.out.println(r.phase + " " + r.runner);
      assert r.phase == Round.Phase.RUN;
      assert p.getInventory().getItem(1) == null;
      var runner = p.getUniqueId().equals(r.runner) ? p : q;
      var hunter = p == runner ? q : p;
      assert hunter.getLocation().equals(runner.getLocation());
      assert hunter.getInventory().getItem(8).getType() == Material.COMPASS;
      assert hunter.simulatePlayerMove(hunter.getLocation().add(0, 1, 0)).isCancelled();
      assert !runner.simulatePlayerMove(runner.getLocation().add(4, 0, 0)).isCancelled();
      s.getScheduler().performTicks(r.freeze - 1);
      assert r.freeze == 1;
      s.getScheduler().performTicks(1);
      assert !hunter.simulatePlayerMove(hunter.getLocation().add(1, 0, 0)).isCancelled();
      var meta =
          (org.bukkit.inventory.meta.CompassMeta) hunter.getInventory().getItem(8).getItemMeta();
      assert meta.getLodestone().getBlockX() == runner.getLocation().getBlockX();
      var nether = s.addSimpleWorld("world_nether");
      nether.setEnvironment(World.Environment.NETHER);
      runner.teleport(new Location(nether, 0, 80, 0));
      s.getScheduler().performTicks(2);
      assert field.get(plugin) == null;
      assert hunter.getInventory().getItem(8) == null;
      p.performCommand("mh goal 3");
      p.performCommand("mh start");
      p.performCommand("mh listo");
      q.performCommand("mh listo");
      s.getScheduler().performTicks(500);
      r = (Round) field.get(plugin);
      assert r.phase == Round.Phase.RUN;
      runner = p.getUniqueId().equals(r.runner) ? p : q;
      hunter = p == runner ? q : p;
      var pos = hunter.getLocation();
      hunter.setHealth(0);
      assert field.get(plugin) == r;
      hunter.respawn();
      s.getScheduler().performTicks(3);
      assert hunter.getLocation().distanceSquared(pos) < 1;
      assert hunter.getInventory().getItem(8).getType() == Material.COMPASS;
      runner.setHealth(0);
      assert field.get(plugin) == null;
      runner.respawn();
      var end = new End();
      end.setName("world_the_end");
      end.setEnvironment(World.Environment.THE_END);
      s.addWorld(end);
      assert !Manhunt.reviveDragon(null);
      end.killed = false;
      assert !Manhunt.reviveDragon(end.battle);
      assert end.attempts == 0;
      end.killed = true;
      end.dragon = new EnderDragonMock(s, java.util.UUID.randomUUID());
      assert !Manhunt.reviveDragon(end.battle);
      assert end.attempts == 0;
      end.dragon = null;
      end.accept = false;
      assert !Manhunt.reviveDragon(end.battle);
      assert end.attempts == 1;
      end.accept = true;
      assert Manhunt.reviveDragon(end.battle);
      assert end.attempts == 2;
      assert !Manhunt.reviveDragon(end.battle);
      assert end.attempts == 2;
      end.phase = RespawnPhase.NONE;
      end.attempts = 0;
      for (int g = 2; g <= 3; g++) {
        p.performCommand("mh goal " + g);
        p.performCommand("mh start");
        p.performCommand("mh listo");
        q.performCommand("mh listo");
        s.getScheduler().performTicks(500);
        r = (Round) field.get(plugin);
        assert r.phase == Round.Phase.RUN;
        runner = p.getUniqueId().equals(r.runner) ? p : q;
        hunter = p == runner ? q : p;
        var before = runner.getLocation();
        var destination = new Location(end, 0, 80, 0);
        var exit =
            new org.bukkit.event.player.PlayerPortalEvent(
                runner,
                before,
                destination,
                org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.END_PORTAL);
        s.getPluginManager().callEvent(exit);
        end.phase = RespawnPhase.START;
        runner.teleport(destination);
        s.getScheduler().performTicks(12);
        if (g == 2) {
          assert field.get(plugin) == null;
          s.getScheduler().performTicks(40);
          assert end.attempts == 0;
          continue;
        }
        assert field.get(plugin) == r;
        // An existing ceremony must not be restarted.
        end.phase = RespawnPhase.START;
        s.getScheduler().performTicks(40);
        assert end.attempts == 0;
        end.phase = RespawnPhase.NONE;
        plugin.getConfig().set("revivir-dragon", false);
        s.getScheduler().performTicks(40);
        assert end.attempts == 0;
        plugin.getConfig().set("revivir-dragon", true);
        s.getScheduler().performTicks(40);
        assert end.attempts == 1 && end.phase == RespawnPhase.START;
        s.getScheduler().performTicks(60);
        assert end.attempts == 1;
        meta =
            (org.bukkit.inventory.meta.CompassMeta) hunter.getInventory().getItem(8).getItemMeta();
        assert meta.getLodestone().getBlockX() == before.getBlockX();
        var dragon =
            new org.mockbukkit.mockbukkit.entity.EnderDragonMock(s, java.util.UUID.randomUUID());
        for (var killer : java.util.List.of(hunter, runner)) {
          dragon.setKiller(killer);
          var damage =
              new org.mockbukkit.mockbukkit.damage.DamageSourceMock(
                  org.bukkit.damage.DamageType.PLAYER_ATTACK, killer, killer, destination);
          var event =
              new org.bukkit.event.entity.EntityDeathEvent(
                  dragon, damage, new java.util.ArrayList<>());
          s.getPluginManager().callEvent(event);
          assert (field.get(plugin) == null) == (killer == runner);
        }
        end.phase = RespawnPhase.NONE;
        s.getScheduler().performTicks(40);
        assert end.attempts == 1;
      }
      p.performCommand("mh start");
      p.performCommand("mh listo");
      q.performCommand("mh listo");
      s.getScheduler().performTicks(80);
      r = (Round) field.get(plugin);
      runner = p.getUniqueId().equals(r.runner) ? p : q;
      runner.disconnect();
      assert field.get(plugin) == null;
      System.out.println("Smoke passed");
    } finally {
      MockBukkit.unmock();
    }
  }
}
