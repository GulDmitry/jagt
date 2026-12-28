package technical.maintainability.modularity;

import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;

public final class PackageCyclesFitness implements Fitness {

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    return Measurement.of(CycleGroups.of(SourceTypeGraph.of(project.root()).packages()));
  }
}
