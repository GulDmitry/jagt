package technical.maintainability.testability;

import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public final class UnpinnedScenariosFitness implements Fitness {

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    Path repository = Objects.requireNonNull(project.root().getParent());
    return Measurement.of(unpinned(ScenarioIds.known(repository), ScenarioMarkers.in(repository)));
  }

  static List<String> unpinned(Set<String> known, List<ScenarioMarkers> markers) {
    Set<String> named = markers.stream().map(ScenarioMarkers::id).collect(Collectors.toSet());
    return known.stream().filter(id -> !named.contains(id)).sorted().toList();
  }
}
