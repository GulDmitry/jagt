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
    return Measurement.of(uncovered(SourceRoots.ALL, SourceRoots.PORT_PACKAGE));
  }

  static List<String> uncovered(Collection<JavaClass> classes, String ports) {
    return classes.stream()
        .filter(FakesHaveContractFitness::isFake)
        .filter(fake -> fakesPort(fake, ports))
        .filter(fake -> !isContractHeld(classes, fake))
        .map(JavaClass::getName)
        .sorted()
        .toList();
  }

  public static boolean hasContractHeldFake(Collection<JavaClass> classes, JavaClass port) {
    return classes.stream()
        .filter(FakesHaveContractFitness::isFake)
        .filter(fake -> fake.isAssignableTo(port.getName()))
        .anyMatch(fake -> isContractHeld(classes, fake));
  }

  private static boolean isContractHeld(Collection<JavaClass> classes, JavaClass fake) {
    return classes.stream()
        .filter(FakesHaveContractFitness::runsContract)
        .anyMatch(run -> uses(run, fake));
  }

  private static boolean isFake(JavaClass type) {
    return type.getSimpleName().startsWith("Fake")
        && !type.getSimpleName().endsWith("Test")
        && !type.getAllRawInterfaces().isEmpty();
  }

  private static boolean fakesPort(JavaClass fake, String ports) {
    return fake.getAllRawInterfaces().stream()
        .anyMatch(type -> type.getPackageName().startsWith(ports));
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
