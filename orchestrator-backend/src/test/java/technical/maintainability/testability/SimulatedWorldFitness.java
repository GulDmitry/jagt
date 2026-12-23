package technical.maintainability.testability;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaModifier;
import dev.jagt.orchestrator.MainClasses;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.util.Set;

public final class SimulatedWorldFitness implements Fitness {

  private static final String JOB = "dev.jagt.orchestrator.job.BackgroundJob";
  private static final String CAPABILITY = "dev.jagt.orchestrator.flow.capability.TaskCapability";

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    Set<String> built = SimulatedWorldSources.imported();
    return Measurement.of(
        MainClasses.CODE.stream()
            .filter(SimulatedWorldFitness::isJobOrCapability)
            .map(JavaClass::getName)
            .filter(name -> !built.contains(name))
            .toList());
  }

  private static boolean isJobOrCapability(JavaClass type) {
    return type.getEnclosingClass().isEmpty() && isConcrete(type) && isServed(type);
  }

  private static boolean isConcrete(JavaClass type) {
    return !type.isInterface() && !type.getModifiers().contains(JavaModifier.ABSTRACT);
  }

  private static boolean isServed(JavaClass type) {
    return type.isAssignableTo(JOB) || type.isAssignableTo(CAPABILITY);
  }
}
