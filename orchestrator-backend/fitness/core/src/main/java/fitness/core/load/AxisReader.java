package fitness.core.load;

import fitness.core.FitnessConfigException;
import fitness.core.Reason;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

final class AxisReader {

  private static final Map<String, Set<String>> ALLOWED =
      Map.of(
          "scope", Set.of("atomic", "holistic"),
          "cadence", Set.of("triggered", "continual", "temporal"),
          "result", Set.of("static", "dynamic"),
          "invocation", Set.of("automated", "manual"),
          "proactivity", Set.of("intentional", "emergent"),
          "reach", Set.of("generic", "project"));

  private AxisReader() {}

  static Map<String, String> read(String key, Map<String, Object> map) {
    if (!map.containsKey("axes")) {
      return Map.of();
    }
    Map<String, Object> raw = Types.map(key + ".axes", map.get("axes"));
    return raw.entrySet().stream()
        .collect(
            Collectors.toMap(
                Map.Entry::getKey, entry -> axis(key + ".axes." + entry.getKey(), entry)));
  }

  private static String axis(String path, Map.Entry<String, Object> entry) {
    Set<String> allowed = ALLOWED.get(entry.getKey());
    if (allowed == null) {
      throw new FitnessConfigException(Reason.UNKNOWN_KEY, path);
    }
    String value = Types.string(path, entry.getValue());
    if (!allowed.contains(value)) {
      throw new FitnessConfigException(Reason.UNKNOWN_SELECTOR, path);
    }
    return value;
  }
}
