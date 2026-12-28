package dev.jagt.orchestrator.startup.config;

import dev.jagt.orchestrator.config.source.keys.RenamedKeys;
import dev.jagt.orchestrator.config.source.keys.RetiredKeys;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * Names each renamed, retired or unknown key a {@code jagt.yml} writes. A missing file names
 * nothing.
 */
public final class LocalConfigCheck {

  private LocalConfigCheck() {}

  public static void main(String[] args) throws IOException {
    List<String> stale = stale(Path.of(args[0]));
    if (!stale.isEmpty()) {
      throw new IllegalStateException(String.join("\n", stale));
    }
  }

  static List<String> stale(Path file) throws IOException {
    if (!Files.exists(file)) {
      return List.of();
    }
    Object root = new Yaml(new SafeConstructor(new LoaderOptions())).load(Files.readString(file));
    Object section = root instanceof Map<?, ?> keys ? keys.get("orchestrator") : null;
    List<String> stale = new ArrayList<>();
    for (RenamedKeys.Rename rename : RenamedKeys.written(section)) {
      stale.add(rename.oldName() + " is now " + rename.newName());
    }
    RetiredKeys.reasons()
        .forEach((key, reason) -> {
          if (written(section, key.split("\\."))) {
            stale.add("orchestrator." + key + " is retired: " + reason);
          }
        });
    if (section != null) {
      for (UnknownKey unknown : ConfigSchemas.ofClasspath().unknown(RenamedKeys.applied(section))) {
        stale.add(unknown.sentence());
      }
    }
    return stale;
  }

  private static boolean written(@Nullable Object section, String... path) {
    @Nullable Object node = section;
    for (String name : path) {
      if (!(node instanceof Map<?, ?> keys) || !keys.containsKey(name)) {
        return false;
      }
      node = keys.get(name);
    }
    return true;
  }
}
