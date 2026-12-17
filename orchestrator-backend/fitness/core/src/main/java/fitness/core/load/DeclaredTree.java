package fitness.core.load;

import fitness.core.FitnessConfigException;
import fitness.core.Reason;
import fitness.core.Section;
import java.util.Map;
import java.util.Set;

final class DeclaredTree {

  private static final Set<String> HEADER = Set.of("schema", "extends", "project");
  private static final Set<String> FUNCTION_KEYS = Set.of("max", "min", "engine", "fitness");

  private DeclaredTree() {}

  static void check(Map<String, Object> document) {
    for (Map.Entry<String, Object> entry : document.entrySet()) {
      String dimension = entry.getKey();
      if (HEADER.contains(dimension)) {
        continue;
      }
      if (!ReservedTree.dimensions().contains(dimension)) {
        throw misplaced(dimension, entry.getValue());
      }
      checkCharacteristics(dimension, Types.map(dimension, entry.getValue()));
    }
  }

  static Map<String, Object> declared(Map<String, Object> document, Section section) {
    Object dimension = document.get(section.dimension());
    if (dimension == null) {
      return Map.of();
    }
    Object characteristic = Types.map(section.dimension(), dimension).get(section.characteristic());
    if (characteristic == null) {
      return Map.of();
    }
    Object sub =
        Types.map(section.dimension() + "." + section.characteristic(), characteristic)
            .get(section.subcharacteristic());
    return sub == null ? Map.of() : Types.map(section.path(), sub);
  }

  private static void checkCharacteristics(String dimension, Map<String, Object> characteristics) {
    for (Map.Entry<String, Object> entry : characteristics.entrySet()) {
      String path = dimension + "." + entry.getKey();
      if (!ReservedTree.characteristics(dimension).contains(entry.getKey())) {
        throw misplaced(path, entry.getValue());
      }
      for (Map.Entry<String, Object> sub : Types.map(path, entry.getValue()).entrySet()) {
        String subPath = path + "." + sub.getKey();
        if (!ReservedTree.subcharacteristics(dimension, entry.getKey()).contains(sub.getKey())) {
          throw misplaced(subPath, sub.getValue());
        }
        Types.map(subPath, sub.getValue());
      }
    }
  }

  private static FitnessConfigException misplaced(String path, Object value) {
    boolean functionLike =
        value instanceof Map<?, ?> map && map.keySet().stream().anyMatch(FUNCTION_KEYS::contains);
    return new FitnessConfigException(
        functionLike ? Reason.WRONG_SECTION : Reason.UNKNOWN_SECTION, path);
  }
}
