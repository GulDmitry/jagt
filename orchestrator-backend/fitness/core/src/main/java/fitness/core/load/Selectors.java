package fitness.core.load;

import fitness.core.Engine;
import fitness.core.FitnessConfigException;
import fitness.core.FitnessFunction;
import fitness.core.Reason;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class Selectors {

  static final List<String> NAMES =
      List.of(
          "tool",
          "task",
          "set",
          "kind",
          "interface",
          "static",
          "mutable",
          "annotated",
          "assignableTo",
          "calls",
          "without",
          "except",
          "package",
          "glob",
          "requires",
          "regex",
          "machine",
          "per",
          "measure");
  static final String HINT = "hint";
  static final String RATCHET = "ratchet";
  static final String EXCEPTION = "exception";
  static final String OPTIONAL = "optional";
  private static final Set<String> BOOLEANS = Set.of("interface", "static", "mutable");
  private static final Map<String, Set<String>> TOOL_VOCABULARY =
      Map.of(
          "tool", Set.of(),
          "task", Set.of(),
          "set", Set.of(),
          "kind", Set.of(),
          "glob", Set.of(),
          "per", Set.of(),
          "measure", Set.of());

  private final Map<String, Engine> engines;

  Selectors(Map<String, Engine> engines) {
    this.engines = engines;
  }

  Map<String, Object> read(String key, String engine, Map<String, Object> map) {
    Map<String, Set<String>> vocabulary = vocabulary(engine);
    Map<String, Object> selectors = new LinkedHashMap<>();
    for (String name : NAMES) {
      if (map.containsKey(name)) {
        String path = key + "." + name;
        Object value =
            BOOLEANS.contains(name)
                ? Types.bool(path, map.get(name))
                : Types.string(path, map.get(name));
        check(path, vocabulary.get(name), value);
        selectors.put(name, value);
      }
    }
    if (map.containsKey("fitness")) {
      selectors.put("fitness", map.get("fitness"));
    }
    if (map.containsKey(OPTIONAL)) {
      selectors.put(OPTIONAL, Types.bool(key + "." + OPTIONAL, map.get(OPTIONAL)));
    }
    if (map.containsKey(RATCHET)) {
      selectors.put(RATCHET, Types.bool(key + "." + RATCHET, map.get(RATCHET)));
    }
    if (map.containsKey(HINT)) {
      selectors.put(HINT, Types.string(key + "." + HINT, map.get(HINT)));
    }
    if (map.containsKey(EXCEPTION)) {
      selectors.put(EXCEPTION, Types.string(key + "." + EXCEPTION, map.get(EXCEPTION)));
    }
    return selectors;
  }

  private Map<String, Set<String>> vocabulary(String engine) {
    if (FitnessFunction.TOOL_ENGINE.equals(engine)) {
      return TOOL_VOCABULARY;
    }
    return FitnessFunction.FITNESS_ENGINE.equals(engine)
        ? Map.of("except", Set.of())
        : engines.get(engine).vocabulary();
  }

  private static void check(String path, Set<String> allowed, Object value) {
    if (allowed == null || (!allowed.isEmpty() && !allowed.contains(value.toString()))) {
      throw new FitnessConfigException(Reason.UNKNOWN_SELECTOR, path);
    }
  }
}
