package dev.jagt.orchestrator.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.error.YAMLException;

/**
 * A role's settings file as a map; one that cannot be read is named in a warning and read as
 * absent.
 */
@Slf4j
public final class SettingsYaml {

  private SettingsYaml() {}

  public static Optional<Map<?, ?>> read(Path file) {
    try {
      Object tree = new Yaml().load(Files.readString(file));
      return Optional.of(tree instanceof Map<?, ?> found ? found : Map.of());
    } catch (IOException | YAMLException | ClassCastException unread) {
      log.atWarn()
          .setMessage("settings file unreadable")
          .addKeyValue("file", file)
          .addKeyValue("cause", unread.toString())
          .addKeyValue("effect", "its values stay at the default")
          .log();
      return Optional.empty();
    }
  }
}
