package fitness.core;

import java.util.LinkedHashMap;
import java.util.Map;

public record TestFitnessFunctionBuilder(
    String id,
    String engine,
    String governs,
    Direction direction,
    long limit,
    Map<String, Object> selectors) {

  public TestFitnessFunctionBuilder() {
    this("ports", "fake", "count", Direction.MAX, 0, Map.of());
  }

  public TestFitnessFunctionBuilder id(String id) {
    return new TestFitnessFunctionBuilder(id, engine, governs, direction, limit, selectors);
  }

  public TestFitnessFunctionBuilder governs(String governs) {
    return new TestFitnessFunctionBuilder(id, engine, governs, direction, limit, selectors);
  }

  public TestFitnessFunctionBuilder threshold(Direction direction, long limit) {
    return new TestFitnessFunctionBuilder(id, engine, governs, direction, limit, selectors);
  }

  public TestFitnessFunctionBuilder engine(String engine) {
    return new TestFitnessFunctionBuilder(id, engine, governs, direction, limit, selectors);
  }

  public TestFitnessFunctionBuilder selector(String key, Object value) {
    Map<String, Object> extended = new LinkedHashMap<>(selectors);
    extended.put(key, value);
    return new TestFitnessFunctionBuilder(id, engine, governs, direction, limit, extended);
  }

  public TestFitnessFunctionBuilder hint(String hint) {
    return selector("hint", hint);
  }

  public FitnessFunction build() {
    return new FitnessFunction(
        id,
        "technical.maintainability.modularity",
        engine,
        governs,
        new Threshold(direction, limit),
        selectors,
        null,
        Map.of());
  }
}
