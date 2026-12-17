package dev.jagt.orchestrator.config.source;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;

final class EnvOverrides {

  private static final String PREFIX = "JAGT__";
  private static final String SEPARATOR = "__";

  private EnvOverrides() {}

  static Map<String, String> overridesIn(Map<String, String> environment) {
    Map<String, String> overrides = new TreeMap<>();
    environment.forEach((name, value) -> {
      if (name.startsWith(PREFIX) && path(name).stream().noneMatch(String::isEmpty)) {
        overrides.put(name, value);
      }
    });
    return overrides;
  }

  static List<String> path(String name) {
    return Arrays.asList(name.substring(PREFIX.length()).split(SEPARATOR, -1));
  }

  static Object applied(@Nullable Object document, Map<String, String> overrides) {
    Map<Object, Object> root = new LinkedHashMap<>();
    if (document instanceof Map<?, ?> map) {
      root.putAll(map);
    }
    overrides.forEach((name, value) -> set(root, path(name), value));
    return root;
  }

  private static void set(Map<Object, Object> root, List<String> path, String value) {
    Map<Object, Object> at = root;
    for (String segment : path.subList(0, path.size() - 1)) {
      at = descend(at, segment);
    }
    at.put(path.get(path.size() - 1), value);
  }

  private static Map<Object, Object> descend(Map<Object, Object> at, String segment) {
    Map<Object, Object> child = new LinkedHashMap<>();
    if (at.get(segment) instanceof Map<?, ?> existing) {
      child.putAll(existing);
    }
    at.put(segment, child);
    return child;
  }
}
