package fitness.core;

import java.util.List;
import java.util.Map;
import java.util.Set;

public final class StubArchUnitEngine implements Engine {

  @Override
  public String name() {
    return "archunit";
  }

  @Override
  public Map<String, Set<String>> vocabulary() {
    return Map.of("except", Set.of());
  }

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    return Measurement.of(List.of());
  }
}
