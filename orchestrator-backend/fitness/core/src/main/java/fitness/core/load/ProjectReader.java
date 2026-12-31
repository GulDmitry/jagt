package fitness.core.load;

import fitness.core.FitnessConfigException;
import fitness.core.Project;
import fitness.core.Project.Context;
import fitness.core.Reason;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class ProjectReader {

  private static final String EXPOSES = "exposes";
  private static final String CONTEXTS_KEY = "project.contexts";
  private static final String KIND = "kind";
  private static final Set<String> KEYS =
      Set.of("basePackage", "root", "sourceSets", "modules", "contexts");
  private static final Set<String> CONTEXT_KEYS = Set.of(KIND, "packages", "capabilities");

  private ProjectReader() {}

  static Project read(Map<String, Object> document, Path directory) {
    Map<String, Object> project =
        document.containsKey("project") ? Types.map("project", document.get("project")) : Map.of();
    for (String key : project.keySet()) {
      if (!KEYS.contains(key)) {
        throw new FitnessConfigException(Reason.UNKNOWN_KEY, "project." + key);
      }
    }
    String root = Types.string("project.root", project.getOrDefault("root", "."));
    String basePackage =
        Types.string("project.basePackage", project.getOrDefault("basePackage", ""));
    return new Project(
        directory.resolve(root).normalize(),
        basePackage,
        sourceSets(project),
        modules(project.get("modules")),
        contexts(project.getOrDefault("contexts", Map.of())));
  }

  private static List<String> sourceSets(Map<String, Object> project) {
    Object value = project.getOrDefault("sourceSets", "all");
    if (value instanceof String text) {
      return List.of(text);
    }
    if (!(value instanceof List<?> list)) {
      throw new FitnessConfigException(Reason.WRONG_TYPE, "project.sourceSets");
    }
    return list.stream().map(item -> Types.string("project.sourceSets", item)).toList();
  }

  private static Map<String, List<String>> modules(Object raw) {
    Map<String, List<String>> modules = new LinkedHashMap<>();
    if (raw == null) {
      return modules;
    }
    Types.map("project.modules", raw)
        .forEach(
            (name, declared) -> modules.put(name, exposes("project.modules." + name, declared)));
    return modules;
  }

  private static Map<String, Context> contexts(Object raw) {
    Map<String, Context> contexts = new LinkedHashMap<>();
    Types.map(CONTEXTS_KEY, raw)
        .forEach(
            (home, declared) -> contexts.put(home, context(CONTEXTS_KEY + "." + home, declared)));
    return contexts;
  }

  private static Context context(String key, Object declared) {
    Map<String, Object> home = Types.map(key, declared);
    for (String entry : home.keySet()) {
      if (!CONTEXT_KEYS.contains(entry)) {
        throw new FitnessConfigException(Reason.UNKNOWN_KEY, key + "." + entry);
      }
    }
    if (!home.containsKey(KIND)) {
      throw new FitnessConfigException(Reason.MISSING_KEY, key + "." + KIND);
    }
    String kind = Types.string(key + "." + KIND, home.get(KIND));
    if (!Context.KINDS.contains(kind)) {
      throw new FitnessConfigException(Reason.WRONG_TYPE, key + "." + KIND);
    }
    return new Context(
        kind,
        patterns(key + ".packages", home.get("packages")),
        patterns(key + ".capabilities", home.get("capabilities")));
  }

  private static List<String> patterns(String key, Object raw) {
    if (raw == null) {
      return List.of();
    }
    if (!(raw instanceof List<?> list)) {
      throw new FitnessConfigException(Reason.WRONG_TYPE, key);
    }
    List<String> patterns = list.stream().map(item -> Types.string(key, item)).toList();
    if (patterns.stream().anyMatch(String::isBlank)) {
      throw new FitnessConfigException(Reason.WRONG_TYPE, key);
    }
    return patterns;
  }

  private static List<String> exposes(String key, Object declared) {
    if (!(declared instanceof Map<?, ?> map) || !map.containsKey(EXPOSES)) {
      throw new FitnessConfigException(Reason.NO_EXPOSES, key);
    }
    for (Object entry : map.keySet()) {
      if (!EXPOSES.equals(entry)) {
        throw new FitnessConfigException(Reason.UNKNOWN_KEY, key + "." + entry);
      }
    }
    if (!(map.get(EXPOSES) instanceof List<?> list)) {
      throw new FitnessConfigException(Reason.WRONG_TYPE, key + "." + EXPOSES);
    }
    return list.stream().map(item -> Types.string(key + "." + EXPOSES, item)).toList();
  }
}
