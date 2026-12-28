package fitness.core.load;

import fitness.core.Direction;
import fitness.core.Engine;
import fitness.core.Fitness;
import fitness.core.FitnessConfigException;
import fitness.core.FitnessFunction;
import fitness.core.Reason;
import fitness.core.Section;
import fitness.core.Threshold;
import fitness.core.baseline.Baseline;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public final class FitnessFunctionReader {

  private static final String ARCHUNIT = "archunit";
  private static final Set<String> KEYS = keys();

  private final Map<String, Engine> engines;
  private final Map<String, Fitness> fitnesses;
  private final Selectors selectors;

  FitnessFunctionReader(Map<String, Engine> engines, Map<String, Fitness> fitnesses) {
    this.engines = engines;
    this.fitnesses = fitnesses;
    selectors = new Selectors(engines);
  }

  @Nullable Engine engineNamed(String name) {
    return engines.get(name);
  }

  FitnessFunction read(Section section, String id, Object raw, Path directory) {
    String key = section.path() + "." + id;
    Map<String, Object> map = Types.map(key, raw);
    for (String name : map.keySet()) {
      if (!KEYS.contains(name)) {
        throw new FitnessConfigException(Reason.UNKNOWN_KEY, key + "." + name);
      }
    }
    Threshold threshold = threshold(key, map);
    String governs = governs(key, map);
    String engine = engine(section, key, map);
    Map<String, Object> declared = selectors.read(key, engine, map);
    requireException(key, engine, threshold, declared);
    boolean baselinable =
        FitnessFunction.COUNT.equals(governs)
            && threshold.direction() == Direction.MAX
            && !FitnessFunction.TOOL_ENGINE.equals(engine);
    attachBaseline(key, id, baselinable, directory, map, declared);
    String decision =
        map.containsKey("decision") ? Types.string(key + ".decision", map.get("decision")) : null;
    return new FitnessFunction(
        id,
        section.path(),
        engine,
        governs,
        threshold,
        declared,
        decision,
        AxisReader.read(key, map));
  }

  private static void attachBaseline(
      String key,
      String id,
      boolean baselinable,
      Path directory,
      Map<String, Object> map,
      Map<String, Object> declared) {
    String path = key + "." + FitnessFunction.BASELINE;
    if (!map.containsKey(FitnessFunction.BASELINE)
        || !Types.bool(path, map.get(FitnessFunction.BASELINE))) {
      return;
    }
    if (!baselinable) {
      throw new FitnessConfigException(Reason.BAD_BASELINE, path);
    }
    declared.put(FitnessFunction.BASELINE, Baseline.read(directory, id).keys());
  }

  private static void requireException(
      String key, String engine, Threshold threshold, Map<String, Object> declared) {
    boolean namesClass =
        declared.containsKey("except") && !declared.containsKey(Selectors.EXCEPTION);
    boolean maxZero = threshold.direction() == Direction.MAX && threshold.limit() == 0;
    if (ARCHUNIT.equals(engine) && maxZero && namesClass) {
      throw new FitnessConfigException(Reason.MISSING_KEY, key + "." + Selectors.EXCEPTION);
    }
  }

  private static Set<String> keys() {
    Set<String> keys = new HashSet<>(Selectors.NAMES);
    keys.addAll(
        List.of(
            "engine",
            "fitness",
            "governs",
            "max",
            "min",
            "decision",
            "axes",
            FitnessFunction.BASELINE,
            Selectors.OPTIONAL,
            Selectors.HINT,
            Selectors.EXCEPTION,
            Selectors.RATCHET));
    return Set.copyOf(keys);
  }

  private static Threshold threshold(String key, Map<String, Object> map) {
    boolean max = map.containsKey("max");
    boolean min = map.containsKey("min");
    if (max && min) {
      throw new FitnessConfigException(Reason.BOTH_THRESHOLDS, key);
    }
    if (!max && !min) {
      throw new FitnessConfigException(Reason.MISSING_THRESHOLD, key);
    }
    String name = max ? "max" : "min";
    return new Threshold(
        max ? Direction.MAX : Direction.MIN, Types.count(key + "." + name, map.get(name)));
  }

  private static String governs(String key, Map<String, Object> map) {
    if (!map.containsKey("governs")) {
      throw new FitnessConfigException(Reason.MISSING_KEY, key + ".governs");
    }
    String governs = Types.string(key + ".governs", map.get("governs"));
    if (!ReservedTree.governs().contains(governs)) {
      throw new FitnessConfigException(Reason.UNKNOWN_GOVERNS, governs);
    }
    return governs;
  }

  private String engine(Section section, String key, Map<String, Object> map) {
    boolean fitness = map.containsKey("fitness");
    if (fitness == map.containsKey("engine")) {
      throw new FitnessConfigException(Reason.MISSING_KEY, key + ".engine");
    }
    if (fitness) {
      checkFitness(section, Types.string(key + ".fitness", map.get("fitness")));
      return FitnessFunction.FITNESS_ENGINE;
    }
    String engine = Types.string(key + ".engine", map.get("engine"));
    if (!FitnessFunction.TOOL_ENGINE.equals(engine) && !engines.containsKey(engine)) {
      throw new FitnessConfigException(Reason.MISSING_ENGINE, key + " needs " + engine);
    }
    return engine;
  }

  private void checkFitness(Section section, String id) {
    Fitness fitness = fitnesses.get(id);
    if (fitness == null) {
      throw new FitnessConfigException(Reason.UNKNOWN_ID, id);
    }
    if (!fitness.getClass().getPackageName().equals(section.packageName())) {
      throw new FitnessConfigException(Reason.WRONG_PACKAGE, fitness.getClass().getName());
    }
  }
}
