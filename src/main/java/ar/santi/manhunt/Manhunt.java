package ar.santi.manhunt;

import static ar.santi.manhunt.Round.*;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.boss.DragonBattle;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.*;
import org.bukkit.util.Vector;

public class Manhunt extends JavaPlugin implements Listener {
  private Round round;
  private Goal goal;
  private Tracker tracker;
  private World surface;
  private World endToReset;
  private Location origin;
  private Objective goalTrigger, startTrigger;
  private int clock;
  private UUID moving;
  private final Set<UUID> returnToOrigin = new HashSet<>();

  @Override
  public void onEnable() {
    saveDefaultConfig();
    goal = Optional.ofNullable(Goal.parse(getConfig().getString("meta", "2"))).orElse(Goal.END);
    tracker = new Tracker(this);
    getServer().getPluginManager().registerEvents(this, this);
    if (getConfig().getBoolean("triggers", true)) {
      try {
        goalTrigger = trigger("mh_goal");
        startTrigger = trigger("mh_start");
        for (Player p : Bukkit.getOnlinePlayers()) prepareTriggers(p);
      } catch (RuntimeException e) {
        disableTriggers(e);
      }
    }
    for (Player p : Bukkit.getOnlinePlayers()) tracker.remove(p);
    Bukkit.getScheduler().runTaskTimer(this, this::tick, 1, 1);
  }

  @Override
  public void onDisable() {
    if (round != null) finish("Partida detenida al desactivar el plugin.");
  }

  private Objective trigger(String name) {
    Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
    Objective obj = board.getObjective(name);
    if (obj == null)
      return board.registerNewObjective(name, Criteria.TRIGGER, Component.text(name));
    if (!obj.getTrackedCriteria().equals(Criteria.TRIGGER))
      throw new IllegalStateException("El objetivo " + name + " ya existe con otro criterio");
    return obj;
  }

  private void disableTriggers(Exception e) {
    startTrigger = goalTrigger = null;
    getLogger().warning("No se pudieron activar los triggers. Usá /mh. " + e);
  }

  private void prepareTriggers(Player p) {
    if (startTrigger == null) return;
    for (Objective obj : List.of(goalTrigger, startTrigger)) {
      Score score = obj.getScore(p.getName());
      score.setScore(0);
      score.setTriggerable(true);
    }
  }

  private int consume(Objective objective, Player p) {
    Score score = objective.getScore(p.getName());
    int value = score.getScore();
    if (value != 0) score.setScore(0);
    if (!score.isTriggerable()) score.setTriggerable(true);
    return value;
  }

  private void pollTriggers() {
    if (startTrigger == null) return;
    try {
      for (Player p : Bukkit.getOnlinePlayers()) {
        int v = consume(goalTrigger, p);
        if (v != 0) choose(p, Integer.toString(v));
      }
      for (Player p : Bukkit.getOnlinePlayers()) if (consume(startTrigger, p) > 0) propose(p);
    } catch (RuntimeException e) {
      disableTriggers(e);
    }
  }

  private void say(String message) {
    var line =
        Component.text("[Manhunt] ", NamedTextColor.GOLD)
            .append(Component.text(message, NamedTextColor.YELLOW));
    Bukkit.getOnlinePlayers().forEach(p -> p.sendMessage(line));
    getLogger().info(message);
  }

  private int option(String name, int fallback, int min, int max) {
    return Math.clamp(getConfig().getInt(name, fallback), min, max);
  }

  private boolean allowed(CommandSender s, String node) {
    if (s.hasPermission("manhunt." + node)) return true;
    s.sendMessage("Necesitás el permiso manhunt." + node + ".");
    return false;
  }

  private void choose(CommandSender s, String input) {
    if (!allowed(s, "goal")) return;
    if (round != null) {
      s.sendMessage("La meta queda fija hasta terminar o cancelar.");
      return;
    }
    Goal chosen = Goal.parse(input);
    if (chosen == null) {
      s.sendMessage("/mh goal 1 (Nether), 2 (End) o 3 (dragón)");
      return;
    }
    goal = chosen;
    say("Meta elegida por " + s.getName() + " • " + goal.label);
  }

  @Override
  public boolean onCommand(CommandSender s, Command c, String label, String[] args) {
    String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
    switch (sub) {
      case "goal", "meta" -> choose(s, args.length == 2 ? args[1] : "");
      case "start", "iniciar" -> propose(s);
      case "listo", "ready" -> {
        if (s instanceof Player p && round != null && round.confirm(p.getUniqueId())) {
          say(p.getName() + " confirmó (" + round.ready.size() + "/" + round.players.size() + ").");
          if (round.allReady()) search();
        } else s.sendMessage("No tenés una confirmación pendiente.");
      }
      case "cancelar", "cancel" -> {
        if (round != null && round.phase == Phase.WAIT && s instanceof Player p && member(p))
          finish("Solicitud cancelada por " + s.getName() + ".");
        else
          s.sendMessage(
              "Solo se puede cancelar una solicitud pendiente. Para detener usá /mh stop.");
      }
      case "stop", "detener" -> {
        if (allowed(s, "admin")) {
          if (round == null) s.sendMessage("No hay partida.");
          else finish("Partida detenida por " + s.getName() + ".");
        }
      }
      case "brujula", "brújula", "compass" -> {
        if (s instanceof Player p && hunter(p) && runner() != null && !p.isDead())
          tracker.update(p, runner(), true);
        else s.sendMessage("La brújula es para cazadores en partida.");
      }
      case "estado", "status" -> {
        s.sendMessage((round == null ? "Sin partida" : round.phase.label) + " • " + goal.label);
        if (round != null && round.phase == Phase.WAIT)
          s.sendMessage(
              "Faltan "
                  + (round.players.size() - round.ready.size())
                  + " confirmaciones. /mh listo");
        if (runner() != null) s.sendMessage("Speedrunner • " + runner().getName());
      }
      default -> {
        s.sendMessage("Manhunt GPT • " + goal.label);
        s.sendMessage("/mh goal 1|2|3 • /mh start • /mh listo • /mh cancelar");
        s.sendMessage("/mh estado • /mh brujula • /mh stop (admin)");
      }
    }
    return true;
  }

  @Override
  public List<String> onTabComplete(CommandSender s, Command c, String alias, String[] args) {
    var names = new ArrayList<String>();
    if (args.length == 1) {
      names.addAll(List.of("goal", "start", "listo", "cancelar", "estado", "brujula"));
      if (s.hasPermission("manhunt.admin")) names.add("stop");
    } else if (args.length == 2 && Set.of("goal", "meta").contains(args[0]))
      names.addAll(List.of("1", "2", "3"));
    return names.stream()
        .filter(k -> k.startsWith(args[args.length - 1].toLowerCase(Locale.ROOT)))
        .toList();
  }

  private boolean eligible(Player p) {
    return p != null && p.isOnline() && !p.isDead() && p.getGameMode() != GameMode.SPECTATOR;
  }

  private boolean member(Player p) {
    return round != null && round.players.contains(p.getUniqueId());
  }

  private boolean hunter(Player p) {
    return member(p) && round.phase == Phase.RUN && !round.runner.equals(p.getUniqueId());
  }

  private boolean locked(Player p) {
    return round != null && round.locked(p.getUniqueId());
  }

  private Player runner() {
    return round == null || round.runner == null ? null : Bukkit.getPlayer(round.runner);
  }

  private List<Player> online() {
    return round.players.stream().map(Bukkit::getPlayer).filter(Objects::nonNull).toList();
  }

  private void propose(CommandSender s) {
    if (!allowed(s, "start")) return;
    if (round != null) {
      s.sendMessage("Ya hay una partida o solicitud. Usá /mh estado.");
      return;
    }
    if (s instanceof Player p && !eligible(p)) {
      s.sendMessage("No podés iniciar ahora.");
      return;
    }
    var ids =
        Bukkit.getOnlinePlayers().stream().filter(this::eligible).map(Player::getUniqueId).toList();
    if (ids.size() < 2) {
      s.sendMessage("Se necesitan al menos dos jugadores vivos, sin contar espectadores.");
      return;
    }
    String name = getConfig().getString("mundo", "").trim();
    surface =
        name.isEmpty()
            ? Bukkit.getWorlds().stream()
                .filter(w -> w.getEnvironment() == World.Environment.NORMAL)
                .findFirst()
                .orElse(null)
            : Bukkit.getWorld(name);
    if (surface == null || surface.getEnvironment() != World.Environment.NORMAL) {
      s.sendMessage("Revisá el mundo normal en config.yml.");
      return;
    }
    round = new Round(ids, goal, option("segundos-para-confirmar", 60, 10, 600) * 20);
    say(s.getName() + " propone Manhunt • " + goal.label + " • " + ids.size() + " jugadores.");
    List<String> reset = new ArrayList<>();
    if (getConfig().getBoolean("borrar-inventarios", true)) reset.add("inventarios");
    if (getConfig().getBoolean("reiniciar-avances", true)) reset.add("avances");
    if (getConfig().getBoolean("reiniciar-end", true))
      say("¡Atención! Al empezar se regenerará todo el End (terreno, construcciones y dragón).");
    if (!reset.isEmpty())
      say(
          "¡Atención! Al empezar se borran permanentemente los "
              + String.join(" y ", reset)
              + " de los participantes.");
    if (getConfig().getBoolean("confirmacion", true))
      say(
          "Cada participante, incluido quien inició, debe escribir /mh listo. Para rechazar, /mh"
              + " cancelar.");
    else search();
  }

  private void search() {
    round.phase = Phase.SEARCH;
    round.ticks = 20 * 120 + 10;
    say("Buscando un punto de partida seguro…");
  }

  private void tick() {
    if (++clock % 5 == 0) pollTriggers();
    if (round == null) return;
    try {
      switch (round.phase) {
        case WAIT -> {
          if (--round.ticks <= 0) finish("Se acabó el tiempo de confirmación.");
        }
        case SEARCH -> {
          if (--round.ticks <= 0) finish("Se agotó el tiempo para buscar terreno.");
          else if (round.ticks <= 20 * 120 && !round.loading) findOrigin(round);
        }
        case TP -> teleportNext();
        case SETTLE -> {
          if (--round.ticks <= 0) assign();
        }
        case RUN -> running();
      }
    } catch (RuntimeException e) {
      getLogger().log(Level.SEVERE, "Error al procesar la partida", e);
      finish("Partida detenida por un error. Revisá la consola.");
    }
  }

  private void findOrigin(Round request) {
    if (++request.attempts > option("intentos-de-busqueda", 24, 1, 100)) {
      finish("No se encontró terreno seguro. Probá de nuevo o revisá el radio.");
      return;
    }
    var border = surface.getWorldBorder();
    var center = border.getCenter();
    int radius = option("radio", 1000000, 1, 29999980);
    int[] xs = bounds(center.getX(), border.getSize(), radius);
    int[] zs = bounds(center.getZ(), border.getSize(), radius);
    if (xs[0] > xs[1] || zs[0] > zs[1]) {
      finish("El radio no intersecta el borde del mundo.");
      return;
    }
    var rng = ThreadLocalRandom.current();
    int x = rng.nextInt(xs[0], xs[1] + 1), z = rng.nextInt(zs[0], zs[1] + 1);
    request.loading = true;
    surface
        .getChunkAtAsync(x >> 4, z >> 4, true)
        .whenComplete(
            (chunk, error) -> {
              if (!isEnabled()) return;
              Bukkit.getScheduler()
                  .runTask(
                      this,
                      () -> {
                        if (round != request || request.phase != Phase.SEARCH) return;
                        request.loading = false;
                        if (error != null || chunk == null) {
                          getLogger().warning("Falló la carga de un chunk • " + error);
                          return;
                        }
                        try {
                          Location spot = safeColumn(x, z);
                          if (spot == null) return;
                          origin = spot;
                          surface.addPluginChunkTicket(x >> 4, z >> 4, this);
                          prepare();
                        } catch (RuntimeException ex) {
                          getLogger().log(Level.SEVERE, "Error de preparación", ex);
                          finish("No se pudo preparar la partida.");
                        }
                      });
            });
  }

  private Location safeColumn(int x, int z) {
    int y = surface.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
    if (y < surface.getMinHeight() || y + 2 >= surface.getMaxHeight()) return null;
    Block ground = surface.getBlockAt(x, y, z);
    Material type = ground.getType();
    if (!type.isOccluding()
        || ground.isLiquid()
        || type == Material.MAGMA_BLOCK
        || type == Material.CACTUS
        || type == Material.POWDER_SNOW
        || type == Material.CAMPFIRE
        || type == Material.SOUL_CAMPFIRE) return null;
    if (!surface.getBlockAt(x, y + 1, z).getType().isAir()
        || !surface.getBlockAt(x, y + 2, z).getType().isAir()) return null;
    var loc = new Location(surface, x + .5, y + 1, z + .5);
    return surface.getWorldBorder().isInside(loc) ? loc : null;
  }

  private void prepare() {
    var players = online();
    if (players.size() != round.players.size() || !players.stream().allMatch(this::eligible)) {
      finish("Cambió el grupo antes de empezar.");
      return;
    }
    if (getConfig().getBoolean("reiniciar-end", true)) {
      endToReset = Bukkit.getWorld(EndReset.KEY);
      if (endToReset == null && round.goal != Goal.NETHER) {
        finish("El End vanilla no está cargado; revisá la configuración del servidor.");
        return;
      }
      if (endToReset != null) {
        if (endToReset.getPlayers().stream().anyMatch(p -> !member(p))) {
          finish("No se puede reiniciar el End mientras haya espectadores u otros jugadores allí.");
          return;
        }
        try {
          EndReset.dimensionPath(endToReset);
        } catch (IOException e) {
          getLogger().log(Level.WARNING, "No hay una ruta segura para el End", e);
          finish("No se pudo preparar el reinicio del End. Revisá la consola.");
          return;
        }
      }
    }
    round.phase = Phase.TP;
    for (Player p : players) {
      p.closeInventory();
      p.leaveVehicle();
      p.eject();
      p.setVelocity(new Vector());
      p.setFallDistance(0);
    }
    say("Punto encontrado. Teletransportando por turnos…");
  }

  private void completePreparation() {
    if (endToReset != null) {
      say("Reiniciando todo el End…");
      try {
        EndReset.reset(endToReset, getLogger());
      } catch (IOException e) {
        getLogger().log(Level.SEVERE, "No se pudo regenerar el End", e);
        finish("No se pudo reiniciar el End. Se canceló la partida antes de borrar inventarios.");
        return;
      }
      endToReset = null;
      say("End regenerado. El dragón y las estructuras vuelven a su estado inicial.");
    }
    var players = online();
    if (players.size() != round.players.size() || !players.stream().allMatch(this::eligible)) {
      finish("Falta un participante.");
      return;
    }
    for (Player p : players) {
      if (getConfig().getBoolean("borrar-inventarios", true)) {
        p.getInventory().clear();
        p.setItemOnCursor(null);
      }
      if (getConfig().getBoolean("reiniciar-avances", true)) {
        Bukkit.advancementIterator()
            .forEachRemaining(
                a -> {
                  var progress = p.getAdvancementProgress(a);
                  List.copyOf(progress.getAwardedCriteria()).forEach(progress::revokeCriteria);
                });
      }
      clearEffects(p);
      p.setFireTicks(0);
    }
    round.phase = Phase.SETTLE;
    round.ticks = 60;
    say("Todos en posición. Empezamos en 3 segundos.");
  }

  private void clearEffects(Player p) {
    for (var effect : List.copyOf(p.getActivePotionEffects()))
      p.removePotionEffect(effect.getType());
  }

  private void teleportNext() {
    Round active = round;
    Player p = Bukkit.getPlayer(active.players.get(active.next++));
    if (!eligible(p)) {
      finish("Falta un participante.");
      return;
    }
    moving = p.getUniqueId();
    try {
      if (!p.teleport(origin.clone())
          || (round == active
              && (!p.getWorld().equals(surface)
                  || p.getLocation().distanceSquared(origin) > 1.0))) {
        finish("Falló el teletransporte de " + p.getName() + ".");
        return;
      }
    } finally {
      moving = null;
    }
    if (round != active) return;
    p.setFallDistance(0);
    if (active.next == active.players.size()) completePreparation();
  }

  private void assign() {
    var players = online();
    if (players.size() != round.players.size() || !players.stream().allMatch(this::eligible)) {
      finish("Falta un participante.");
      return;
    }
    int seconds = option("segundos-de-ventaja", 20, 0, 600);
    round.start(ThreadLocalRandom.current(), seconds * 20);
    Player r = runner();
    for (Player p : players) {
      p.setHealth(p.getAttribute(Attribute.MAX_HEALTH).getValue());
      p.setFoodLevel(20);
      p.setSaturation(20);
      p.setExhaustion(0);
      p.setFallDistance(0);
      if (hunter(p)) tracker.update(p, r, true);
    }
    say("¡Arrancó! Speedrunner • " + r.getName() + " • " + round.goal.label + ".");
    say("Ventaja del corredor • " + seconds + " segundos.");
  }

  private void running() {
    Player r = runner();
    if (r == null) {
      finish("El speedrunner se desconectó.");
      return;
    }
    if (r.isDead()) {
      finish("¡Ganaron los cazadores! El speedrunner murió.");
      return;
    }
    if (checkDimension(r)) return;
    if (clock % 20 == 0
        && round.goal == Goal.DRAGON
        && getConfig().getBoolean("revivir-dragon", true)) {
      // Let vanilla load and tick the arena when a participant visits the End.
      Set<World> checked = new HashSet<>();
      for (Player p : online()) {
        World world = p.getWorld();
        if (p.isDead()
            || world.getEnvironment() != World.Environment.THE_END
            || !world.isChunkLoaded(0, 0)
            || !checked.add(world)) continue;
        if (reviveDragon(world.getEnderDragonBattle()))
          say("El dragón del End está reviviendo automáticamente.");
      }
    }
    if (round.releaseTick()) say("¡Cazadores liberados!");
    if (clock % 10 != 0) return;
    for (Player p : online())
      if (hunter(p) && !p.isDead()) {
        tracker.update(p, r, false);
        if (round.freeze > 0)
          p.sendActionBar(
              Component.text("Salís en " + ((round.freeze + 19) / 20) + " s", NamedTextColor.GOLD));
      }
  }

  // Paper supports the native respawn sequence without player-supplied crystals.
  // It also checks the actual fight state: a missing/unloaded dragon is not enough.
  static boolean reviveDragon(DragonBattle battle) {
    return battle != null
        && battle.hasBeenPreviouslyKilled()
        && battle.getRespawnPhase() == DragonBattle.RespawnPhase.NONE
        && battle.getEnderDragon() == null
        && battle.initiateRespawn(List.of());
  }

  private boolean checkDimension(Player p) {
    Goal reached =
        switch (p.getWorld().getEnvironment()) {
          case NETHER -> Goal.NETHER;
          case THE_END -> Goal.END;
          default -> null;
        };
    if (round != null && round.wins(p.getUniqueId(), reached)) {
      finish("¡Ganó " + p.getName() + "! • " + reached.label);
      return true;
    }
    return false;
  }

  private void finish(String reason) {
    if (round == null) return;
    var ended = round;
    round = null;
    returnToOrigin.clear();
    tracker.reset();
    if (origin != null)
      surface.removePluginChunkTicket(origin.getBlockX() >> 4, origin.getBlockZ() >> 4, this);
    origin = null;
    surface = null;
    endToReset = null;
    if (ended.phase == Phase.RUN)
      for (UUID id : ended.players) {
        Player p = Bukkit.getPlayer(id);
        if (p != null) {
          tracker.remove(p);
          clearEffects(p);
        }
      }
    say(reason);
  }

  @EventHandler
  public void join(PlayerJoinEvent e) {
    Player p = e.getPlayer();
    tracker.remove(p);
    try {
      prepareTriggers(p);
    } catch (RuntimeException ex) {
      disableTriggers(ex);
    }
    if (hunter(p) && runner() != null && !p.isDead()) tracker.update(p, runner(), true);
    else if (round != null && !member(p))
      p.sendMessage("Hay una partida en curso. Podrás participar en la próxima.");
  }

  @EventHandler
  public void quit(PlayerQuitEvent e) {
    Player p = e.getPlayer();
    if (!member(p)) return;
    if (round.phase != Phase.RUN) finish("Se desconectó un participante antes de empezar.");
    else if (round.runner.equals(p.getUniqueId()))
      finish("El speedrunner se desconectó. Partida cancelada.");
    else tracker.remove(p);
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void removeDrop(PlayerDeathEvent e) {
    if (hunter(e.getEntity())) e.getDrops().removeIf(tracker::isTracker);
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void death(PlayerDeathEvent e) {
    Player p = e.getEntity();
    if (!member(p)) return;
    if (round.dies(p.getUniqueId())) {
      finish("¡Ganaron los cazadores! El speedrunner murió.");
    } else if (hunter(p)) {
      returnToOrigin.add(p.getUniqueId());
    } else finish("Murió un participante antes del inicio.");
  }

  @EventHandler(priority = EventPriority.HIGH)
  public void respawn(PlayerRespawnEvent e) {
    Player p = e.getPlayer();
    if (!hunter(p) || !returnToOrigin.remove(p.getUniqueId())) return;
    Location safe = safeColumn(origin.getBlockX(), origin.getBlockZ());
    if (safe == null) {
      // If the column has been trapped, prefer a nearby safe block within the ticketed chunk.
      int x = origin.getBlockX() & ~15, z = origin.getBlockZ() & ~15;
      for (int i = 0; i < 256 && safe == null; i++) safe = safeColumn(x + i % 16, z + i / 16);
    }
    if (safe != null) e.setRespawnLocation(safe);
    Round active = round;
    Bukkit.getScheduler()
        .runTask(
            this,
            () -> {
              if (round == active && p.isOnline() && runner() != null)
                tracker.update(p, runner(), true);
            });
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void killed(EntityDeathEvent e) {
    if (round == null || !(e.getEntity() instanceof EnderDragon dragon)) return;
    Player killer = dragon.getKiller();
    if (killer != null && round.wins(killer.getUniqueId(), Goal.DRAGON))
      finish("¡Ganó " + killer.getName() + "! Mató al dragón del End.");
  }

  @EventHandler
  public void dimension(PlayerChangedWorldEvent e) {
    if (round != null
        && round.phase == Phase.RUN
        && round.runner.equals(e.getPlayer().getUniqueId())) checkDimension(e.getPlayer());
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void trackExit(PlayerTeleportEvent e) {
    if (round != null
        && round.phase == Phase.RUN
        && round.runner.equals(e.getPlayer().getUniqueId())
        && e.getTo() != null
        && !e.getFrom().getWorld().equals(e.getTo().getWorld())) tracker.left(e.getFrom());
  }

  // Portals have their own handler list on Paper.
  @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
  public void portal(PlayerPortalEvent e) {
    teleport(e);
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void portalExit(PlayerPortalEvent e) {
    trackExit(e);
  }

  @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
  public void teleport(PlayerTeleportEvent e) {
    if (locked(e.getPlayer()) && !e.getPlayer().getUniqueId().equals(moving)) e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
  public void move(PlayerMoveEvent e) {
    if (e instanceof PlayerTeleportEvent || !locked(e.getPlayer()) || !e.hasChangedPosition())
      return;
    e.setCancelled(true);
  }

  @EventHandler(ignoreCancelled = true)
  public void damage(EntityDamageEvent e) {
    if (round == null || (round.phase == Phase.RUN && round.freeze == 0)) return;
    if (e.getEntity() instanceof Player p && locked(p)) e.setCancelled(true);
    if (e.getDamageSource().getCausingEntity() instanceof Player p && locked(p))
      e.setCancelled(true);
  }

  @EventHandler(ignoreCancelled = true)
  public void interact(PlayerInteractEvent e) {
    if (locked(e.getPlayer())) e.setCancelled(true);
  }

  @EventHandler(ignoreCancelled = true)
  public void interactEntity(PlayerInteractEntityEvent e) {
    if (locked(e.getPlayer())) e.setCancelled(true);
  }

  @EventHandler(ignoreCancelled = true)
  public void pickup(EntityPickupItemEvent e) {
    if (e.getEntity() instanceof Player p && locked(p)) e.setCancelled(true);
  }

  @EventHandler(ignoreCancelled = true)
  public void mine(BlockBreakEvent e) {
    if (locked(e.getPlayer())) e.setCancelled(true);
  }

  @EventHandler(ignoreCancelled = true)
  public void place(BlockPlaceEvent e) {
    if (locked(e.getPlayer())) e.setCancelled(true);
  }

  @EventHandler(ignoreCancelled = true)
  public void drop(PlayerDropItemEvent e) {
    if (locked(e.getPlayer()) || tracker.isTracker(e.getItemDrop().getItemStack()))
      e.setCancelled(true);
  }

  @EventHandler(ignoreCancelled = true)
  public void inventory(InventoryClickEvent e) {
    if (!(e.getWhoClicked() instanceof Player p) || !hunter(p)) return;
    boolean swaps =
        e.getHotbarButton() >= 0 && tracker.isTracker(p.getInventory().getItem(e.getHotbarButton()))
            || e.getClick() == ClickType.SWAP_OFFHAND
                && tracker.isTracker(p.getInventory().getItemInOffHand());
    if ((swaps || tracker.isTracker(e.getCurrentItem()) || tracker.isTracker(e.getCursor()))
        && (e.getClickedInventory() != p.getInventory()
            || e.isShiftClick()
            || e.getClick() == ClickType.DROP
            || e.getClick() == ClickType.CONTROL_DROP)) e.setCancelled(true);
  }

  @EventHandler(ignoreCancelled = true)
  public void drag(InventoryDragEvent e) {
    if (tracker.isTracker(e.getOldCursor())
        && e.getRawSlots().stream().anyMatch(i -> i < e.getView().getTopInventory().getSize()))
      e.setCancelled(true);
  }
}
