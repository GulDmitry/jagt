package technical.maintainability.modularity;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaField;
import dev.jagt.orchestrator.MainClasses;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class HostPortGatesFitness implements Fitness {

  private static final List<String> PORTS =
      List.of(
          "dev.jagt.orchestrator.port.terminal.TerminalDriver",
          "dev.jagt.orchestrator.port.terminal.EditorDriver",
          "dev.jagt.orchestrator.port.host.Supervisor");
  private static final List<String> OFFERERS =
      List.of(
          "dev.jagt.orchestrator.flow.capability.TaskCapability",
          "dev.jagt.orchestrator.command.GlobalCommand");
  private static final Set<String> GATES = Set.of("offered", "available");

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    return Measurement.of(ungated(MainClasses.CODE));
  }

  static List<String> ungated(JavaClasses classes) {
    return classes.stream()
        .filter(type -> !type.isInterface())
        .filter(type -> OFFERERS.stream().anyMatch(type::isAssignableTo))
        .flatMap(type -> type.getFields().stream().map(field -> unGatedPort(type, field)))
        .flatMap(Optional::stream)
        .sorted()
        .toList();
  }

  private static Optional<String> unGatedPort(JavaClass type, JavaField field) {
    String port = field.getRawType().getName();
    return PORTS.contains(port) && !gates(type, port)
        ? Optional.of(
            type.getName() + " reaches " + port + " without gating its offer on present()")
        : Optional.empty();
  }

  private static boolean gates(JavaClass type, String port) {
    return type.getMethodCallsFromSelf().stream()
        .anyMatch(call ->
            "present".equals(call.getName())
                && call.getTargetOwner().getName().equals(port)
                && GATES.contains(call.getOrigin().getName()));
  }
}
