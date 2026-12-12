package fitness.archunit;

import fitness.core.Direction;
import fitness.core.FitnessFunction;
import fitness.core.Threshold;
import java.util.LinkedHashMap;
import java.util.Map;

record TestFitnessFunctionBuilder(Map<String, Object> selectors) {

  TestFitnessFunctionBuilder() {
    this(Map.of("set", "test", "package", "archunit.."));
  }

  TestFitnessFunctionBuilder select(String key, Object value) {
    Map<String, Object> extended = new LinkedHashMap<>(selectors);
    extended.put(key, value);
    return new TestFitnessFunctionBuilder(extended);
  }

  FitnessFunction build() {
    return new FitnessFunction(
        "r",
        "technical.maintainability.testability",
        "archunit",
        "count",
        new Threshold(Direction.MAX, 0),
        selectors,
        null,
        Map.of());
  }
}
