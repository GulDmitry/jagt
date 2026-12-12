package fitness.scan;

import fitness.core.Direction;
import fitness.core.FitnessFunction;
import fitness.core.Threshold;
import java.util.LinkedHashMap;
import java.util.Map;

record TestFitnessFunctionBuilder(Map<String, Object> selectors, long limit, Direction direction) {

  TestFitnessFunctionBuilder() {
    this(Map.of(), 0, Direction.MAX);
  }

  TestFitnessFunctionBuilder select(String key, Object value) {
    Map<String, Object> extended = new LinkedHashMap<>(selectors);
    extended.put(key, value);
    return new TestFitnessFunctionBuilder(extended, limit, direction);
  }

  TestFitnessFunctionBuilder limit(long limit) {
    return new TestFitnessFunctionBuilder(selectors, limit, direction);
  }

  TestFitnessFunctionBuilder floor(long limit) {
    return new TestFitnessFunctionBuilder(selectors, limit, Direction.MIN);
  }

  FitnessFunction build() {
    return new FitnessFunction(
        "r",
        "technical.maintainability.modularity",
        "scan",
        "count",
        new Threshold(direction, limit),
        selectors,
        null,
        Map.of());
  }
}
