package technical.maintainability.testability;

import com.tngtech.archunit.core.domain.JavaClass;
import dev.jagt.orchestrator.MainClasses;
import dev.jagt.orchestrator.SourceRoots;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.util.Set;

public final class UnfakedPortsFitness implements Fitness {

  private static final String PORTS = "dev.jagt.orchestrator.port";

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    Set<String> answered = SimulatedWorldSources.imported();
    return Measurement.of(
        MainClasses.CODE.stream()
            .filter(UnfakedPortsFitness::isPort)
            .filter(port -> answered.contains(port.getName()))
            .filter(port -> !FakesHaveContractFitness.hasContractHeldFake(SourceRoots.ALL, port))
            .map(JavaClass::getName)
            .toList());
  }

  private static boolean isPort(JavaClass type) {
    return type.isInterface()
        && type.getEnclosingClass().isEmpty()
        && type.getPackageName().startsWith(PORTS);
  }
}
