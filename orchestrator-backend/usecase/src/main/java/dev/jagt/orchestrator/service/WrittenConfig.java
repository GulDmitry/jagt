package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.config.source.keys.RenamedKeys;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

final class WrittenConfig {

  private static final List<String> LEGACY_ROLE_KEYS = List.of(Arbiter.ID);

  private WrittenConfig() {}

  static ConfigFile withClonePaths(ConfigFile config, Function<String, Path> clone) {
    Map<String, ProjectConfig> placed = new LinkedHashMap<>();
    config
        .projects()
        .forEach((key, project) ->
            placed.put(
                key,
                project.hasUrl() && !isDirectory(project.path())
                    ? project.withPath(clone.apply(key).toString())
                    : project));
    return config.withProjects(placed);
  }

  private static boolean isDirectory(@Nullable String path) {
    return path != null && !path.isBlank() && Files.isDirectory(Path.of(path));
  }

  /**
   * Per role, key by key, {@code roles.<id>} wins over the old top-level key, which fills what it
   * leaves unwritten.
   */
  static Object layered(Object asWritten) {
    Object section = RenamedKeys.applied(asWritten);
    if (!(section instanceof Map<?, ?> keys)) {
      return section;
    }
    Map<Object, Object> layered = new LinkedHashMap<>(keys);
    Map<Object, Object> roles =
        new LinkedHashMap<>(keys.get("roles") instanceof Map<?, ?> written ? written : Map.of());
    for (String id : LEGACY_ROLE_KEYS) {
      Map<Object, Object> merged = merge(keys.get(id), roles.get(id));
      if (!merged.isEmpty()) {
        layered.put(id, merged);
      }
      roles.remove(id);
    }
    if (keys.containsKey("roles")) {
      layered.put("roles", roles);
    }
    return layered;
  }

  private static Map<Object, Object> merge(@Nullable Object... layers) {
    Map<Object, Object> merged = new LinkedHashMap<>();
    Stream.of(layers)
        .filter(Map.class::isInstance)
        .map(layer -> (Map<?, ?>) layer)
        .forEach(layer ->
            layer.forEach((key, value) -> {
              if (value != null) {
                merged.put(key, value);
              }
            }));
    return merged;
  }

  /**
   * Unset, the Master acts where the runtime reads the human's words, else is off; a stopped act
   * judges.
   */
  static ConfigFile arbiterByDefault(ConfigFile config, boolean readsHumanWords, boolean halted) {
    ConfigFile.ArbiterConfig written = config.arbiter();
    ConfigFile.ArbiterConfig master =
        written.mode() != null && !written.mode().isBlank()
            ? written
            : written.withMode((readsHumanWords ? MasterMode.ACT : MasterMode.OFF).id());
    return config.withArbiter(
        master.acts() && halted ? master.withMode(MasterMode.JUDGE.id()) : master);
  }

  static @Nullable Object child(@Nullable Object node, String name) {
    return node instanceof Map<?, ?> keys ? keys.get(name) : null;
  }

  static Set<String> keys(@Nullable Object node) {
    return node instanceof Map<?, ?> keys
        ? keys.keySet().stream().map(String::valueOf).collect(Collectors.toUnmodifiableSet())
        : Set.of();
  }

  static void collectUnread(String path, JsonNode written, JsonNode read, List<String> unread) {
    for (Map.Entry<String, JsonNode> entry : written.properties()) {
      JsonNode value = entry.getValue();
      String key = path + "." + entry.getKey();
      JsonNode kept = read.path(entry.getKey());
      if (value.isNull()) {
        continue;
      }
      if (kept.isMissingNode()) {
        unread.add(key);
      } else if (value.isObject() && kept.isObject()) {
        collectUnread(key, value, kept, unread);
      }
    }
  }
}
