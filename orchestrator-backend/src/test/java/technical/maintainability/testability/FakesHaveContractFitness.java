package technical.maintainability.testability;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaModifier;
import dev.jagt.orchestrator.SourceRoots;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.util.Collection;
import java.util.List;

public final class FakesHaveContractFitness implements Fitness {

  private static final String CONTRACT_SUFFIX = "ContractTest";

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    return Measurement.of(uncovered(SourceRoots.ALL));
  }

  static List<String> uncovered(Collection<JavaClass> classes) {
    var contractRuns = classes.stream().filter(FakesHaveContractFitness::runsContract).toList();
    return classes.stream()
        .filter(FakesHaveContractFitness::isFake)
        .filter(fake -> contractRuns.stream().noneMatch(run -> uses(run, fake)))
        .map(JavaClass::getName)
        .sorted()
        .toList();
  }

  private static boolean isFake(JavaClass type) {
    return type.getSimpleName().startsWith("Fake")
        && !type.getSimpleName().endsWith("Test")
        && !type.getAllRawInterfaces().isEmpty();
  }

  private static boolean runsContract(JavaClass type) {
    return !type.getModifiers().contains(JavaModifier.ABSTRACT)
        && type.getAllRawSuperclasses().stream()
            .anyMatch(parent -> parent.getSimpleName().endsWith(CONTRACT_SUFFIX));
  }

  private static boolean uses(JavaClass run, JavaClass fake) {
    return run.getDirectDependenciesFromSelf().stream()
        .anyMatch(dependency -> dependency.getTargetClass().getName().equals(fake.getName()));
  }
}
