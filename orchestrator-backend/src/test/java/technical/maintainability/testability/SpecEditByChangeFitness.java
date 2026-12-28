package technical.maintainability.testability;

import dev.jagt.orchestrator.SpecEditCommits;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;

public final class SpecEditByChangeFitness implements Fitness {

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    return Measurement.of(SpecEditCommits.defects());
  }
}
