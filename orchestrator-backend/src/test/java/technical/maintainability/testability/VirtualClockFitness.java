package technical.maintainability.testability;

import com.tngtech.archunit.core.domain.JavaClass;
import dev.jagt.orchestrator.SourceRoots;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Set;

public final class VirtualClockFitness implements Fitness {

  private static final String VIRTUAL_CLOCK = "FakeClock";
  private static final String MAIN_CLASSES = "/build/classes/java/main/";
  private static final Set<String> OWN_CLOCKS =
      Set.of("fixed", "offset", "tick", "tickMillis", "tickSeconds", "tickMinutes");

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    var testClasses =
        SourceRoots.ALL.stream()
            .filter(type -> !inMain(type))
            .filter(type -> !type.getName().startsWith(VirtualClockShelves.class.getName()))
            .toList();
    return Measurement.of(otherClocks(testClasses));
  }

  static List<String> otherClocks(Collection<JavaClass> classes) {
    return classes.stream()
        .filter(type -> !VIRTUAL_CLOCK.equals(type.getSimpleName()))
        .filter(type -> extendsClock(type) || buildsClock(type))
        .map(JavaClass::getName)
        .sorted()
        .toList();
  }

  private static boolean inMain(JavaClass type) {
    return type.getSource()
        .map(source -> source.getUri().toString().contains(MAIN_CLASSES))
        .orElse(false);
  }

  private static boolean extendsClock(JavaClass type) {
    return type.getRawSuperclass().map(parent -> parent.isEquivalentTo(Clock.class)).orElse(false);
  }

  private static boolean buildsClock(JavaClass type) {
    return type.getMethodCallsFromSelf().stream()
        .anyMatch(call ->
            call.getTargetOwner().isEquivalentTo(Clock.class)
                && OWN_CLOCKS.contains(call.getName()));
  }
}
