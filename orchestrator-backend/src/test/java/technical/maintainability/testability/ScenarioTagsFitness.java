package technical.maintainability.testability;

import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class ScenarioTagsFitness implements Fitness {

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    Path repository = Objects.requireNonNull(project.root().getParent());
    return Measurement.of(
        naming(ScenarioIds.knownWithOpenChanges(repository), ScenarioMarkers.in(repository)));
  }

  static List<String> naming(Set<String> known, List<ScenarioMarkers> markers) {
    return markers.stream()
        .filter(marker -> !known.contains(marker.id()))
        .map(marker -> marker.id() + " in " + marker.file())
        .sorted()
        .toList();
  }
}
