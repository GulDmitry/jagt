package dev.jagt.orchestrator.config.source;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * Names each renamed or retired key a {@code jagt.yml} still writes. A missing file names nothing.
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
    if (section instanceof Map<?, ?> keys) {
      RetiredKeys.reasons()
          .forEach((key, reason) -> {
            if (keys.containsKey(key)) {
              stale.add("orchestrator." + key + " is retired: " + reason);
            }
          });
    }
    return stale;
  }
}
