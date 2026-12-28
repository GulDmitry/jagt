package fitness.core;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

public record FitnessFunction(
    String id,
    String section,
    String engine,
    String governs,
    Threshold threshold,
    Map<String, Object> selectors,
    @Nullable String decision,
    Map<String, String> axes) {

  public static final String FITNESS_ENGINE = "fitness";
  public static final String TOOL_ENGINE = "tool";
  public static final String COUNT = "count";
  public static final String BASELINE = "baseline";

  public boolean ratchets() {
    return COUNT.equals(governs)
        && threshold.direction() == Direction.MAX
        && threshold.limit() > 0
        && !Boolean.FALSE.equals(selectors.get("ratchet"));
  }

  /** The item keys of the row's baseline file, read when the row is loaded. */
  public Optional<Set<String>> baseline() {
    return selectors.get(BASELINE) instanceof Set<?> keys
        ? Optional.of(keys.stream().map(String.class::cast).collect(Collectors.toUnmodifiableSet()))
        : Optional.empty();
  }

  public boolean optional() {
    return Boolean.TRUE.equals(selectors.get("optional"));
  }

  public boolean measuredByTool() {
    return TOOL_ENGINE.equals(engine);
  }
}
