package ar.santi.manhunt;

import java.io.IOException;
import java.nio.file.*;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.*;

/** Reset only the vanilla End dimension in the Paper 26.4 world layout. */
final class EndReset {
  static final NamespacedKey KEY = NamespacedKey.minecraft("the_end");
  private static final NamespacedKey OVERWORLD = NamespacedKey.minecraft("overworld");

  private EndReset() {}

  // Fail closed if this is a custom/migrated layout, a symlink, or the wrong dimension.
  static Path dimensionPath(World end) throws IOException {
    World primary = Bukkit.getWorld(OVERWORLD);
    if (end == null
        || primary == null
        || end.getEnvironment() != World.Environment.THE_END
        || !KEY.equals(end.getKey())
        || !OVERWORLD.equals(primary.getKey()))
      throw new IOException("No se encontró el End vanilla de Paper 26.4.");
    Path normal = primary.getWorldPath().toRealPath();
    Path namespace = normal.getParent();
    if (namespace == null
        || !"minecraft".equals(namespace.getFileName().toString())
        || !"overworld".equals(normal.getFileName().toString())
        || namespace.getParent() == null
        || !"dimensions".equals(namespace.getParent().getFileName().toString()))
      throw new IOException("Estructura de mundos no reconocida; se canceló el reinicio.");
    Path expected = namespace.resolve("the_end");
    Path actual = end.getWorldPath().toAbsolutePath().normalize();
    if (Files.isSymbolicLink(actual)
        || !Files.isDirectory(actual)
        || !actual.toRealPath().equals(expected))
      throw new IOException("La ruta del End no es una dimensión aislada: " + actual);
    for (World world : Bukkit.getWorlds()) {
      if (world.equals(end)) continue;
      Path other = world.getWorldPath().toRealPath();
      if (other.startsWith(expected) || expected.startsWith(other))
        throw new IOException("La carpeta del End se solapa con otro mundo: " + world.getName());
    }
    return expected;
  }

  static World reset(World end, Logger logger) throws IOException {
    if (!Bukkit.isPrimaryThread())
      throw new IllegalStateException("Reinicio fuera del hilo principal.");
    Path source = dimensionPath(end);
    if (!end.getPlayers().isEmpty()) throw new IOException("Todavía hay jugadores en el End.");
    Path backupRoot = source.getParent().getParent().getParent().resolve("manhunt-end-backups");
    if (!Files.exists(backupRoot, LinkOption.NOFOLLOW_LINKS)) Files.createDirectory(backupRoot);
    if (Files.isSymbolicLink(backupRoot) || !Files.isDirectory(backupRoot))
      throw new IOException("La carpeta de copias del End no es segura.");
    Path backup = backupRoot.resolve("the_end-" + UUID.randomUUID());
    WorldCreator creator = new WorldCreator(end.getName()).copy(end);
    if (!KEY.equals(creator.key()))
      throw new IOException("El nombre del End no corresponde a su clave vanilla.");
    boolean autosave = end.isAutoSave();
    UUID previous = end.getUID();
    if (!Bukkit.unloadWorld(end, true))
      throw new IOException(
          "Paper u otro plugin impidió descargar el End. No se modificó la carpeta.");

    boolean moved = false;
    try {
      // Rename atomically on the same filesystem. Never delete the old world.
      Files.move(source, backup, StandardCopyOption.ATOMIC_MOVE);
      moved = true;
      World fresh = creator.createWorld();
      if (fresh == null
          || !KEY.equals(fresh.getKey())
          || !creator.name().equals(fresh.getName())
          || fresh.getEnvironment() != World.Environment.THE_END
          || previous.equals(fresh.getUID())
          || !fresh.getWorldPath().toRealPath().equals(source)
          || fresh.getEnderDragonBattle() == null
          || fresh.getEnderDragonBattle().hasBeenPreviouslyKilled())
        throw new IOException("Paper no recreó un End nuevo con una batalla inicial.");
      fresh.setAutoSave(autosave);
      logger.info("End regenerado. Copia anterior: " + backup);
      return fresh;
    } catch (IOException | RuntimeException failure) {
      try {
        World candidate = Bukkit.getWorld(KEY);
        if (candidate != null
            && (!candidate.getPlayers().isEmpty() || !Bukkit.unloadWorld(candidate, false)))
          throw new IOException("No se pudo descargar el End incompleto.");
        if (moved) {
          if (Files.exists(source, LinkOption.NOFOLLOW_LINKS))
            Files.move(
                source,
                backupRoot.resolve("fallido-" + UUID.randomUUID()),
                StandardCopyOption.ATOMIC_MOVE);
          Files.move(backup, source, StandardCopyOption.ATOMIC_MOVE);
        }
        World restored = creator.createWorld();
        if (restored == null || !previous.equals(restored.getUID()))
          throw new IOException("No se pudo volver a cargar el End original.");
        restored.setAutoSave(autosave);
        logger.warning("Se restauró el End original tras un error de regeneración.");
      } catch (IOException | RuntimeException rollback) {
        failure.addSuppressed(rollback);
        logger.severe(
            "Falló la restauración automática del End. Revisá "
                + source
                + " y "
                + backup
                + " con el servidor apagado.");
      }
      throw new IOException("No se pudo reiniciar el End; se canceló la partida.", failure);
    }
  }
}
