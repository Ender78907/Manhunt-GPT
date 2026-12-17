import io.papermc.paper.plugin.provider.type.PluginFileType;
import java.util.jar.JarFile;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.craftbukkit.util.ApiVersion;
import org.bukkit.event.EventHandler;
import org.bukkit.plugin.java.JavaPlugin;

public class CheckPaper {
  public static void main(String[] args) throws Exception {
    try (JarFile file = new JarFile(args[0])) {
      var type = PluginFileType.guessType(file);
      assert type == PluginFileType.SPIGOT;
      var meta = PluginFileType.SPIGOT.getConfig(file);
      assert ApiVersion.getOrCreateVersion(meta.getAPIVersion()).equals(ApiVersion.CURRENT);
      System.out.println(
          meta.getFullName() + " • " + meta.getAPIVersion() + " • " + meta.getCommands());
      assert meta.getCommands().containsKey("manhunt");
      var main = Class.forName(meta.getMainClass(), false, CheckPaper.class.getClassLoader());
      assert JavaPlugin.class.isAssignableFrom(main);
      int count = 0;
      for (var method : main.getDeclaredMethods())
        if (method.isAnnotationPresent(EventHandler.class)) {
          var event = method.getParameterTypes()[0];
          event.getMethod("getHandlerList");
          count++;
        }
      assert count >= 20;
      var config = new YamlConfiguration();
      config.load(
          new java.io.InputStreamReader(
              file.getInputStream(file.getEntry("config.yml")),
              java.nio.charset.StandardCharsets.UTF_8));
      assert config.getBoolean("confirmacion") && config.getInt("meta") == 2;
      assert config.getBoolean("revivir-dragon") && config.getBoolean("reiniciar-end");
      assert meta.getPermissions().stream()
          .anyMatch(
              p ->
                  p.getName().equals("manhunt.start")
                      && p.getDefault() == org.bukkit.permissions.PermissionDefault.TRUE);
      assert meta.getPermissions().stream()
          .anyMatch(
              p ->
                  p.getName().equals("manhunt.goal")
                      && p.getDefault() == org.bukkit.permissions.PermissionDefault.TRUE);
      System.out.println("Valid handlers: " + count + " • Paper API " + ApiVersion.CURRENT);
    }
  }
}
