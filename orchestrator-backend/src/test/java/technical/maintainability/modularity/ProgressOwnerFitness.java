package technical.maintainability.modularity;

import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClass;
import dev.jagt.orchestrator.MainClasses;
import dev.jagt.orchestrator.NamedClasses;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

public final class ProgressOwnerFitness implements Fitness {

  private static final Path SOURCE =
      Path.of("src/test/java/technical/maintainability/modularity/ProgressOwnerFitness.java");

  private static final String OWNER = "dev.jagt.orchestrator.job.reconcile.ReconcileJob";
  private static final String EFFECTS = "dev.jagt.orchestrator.job.reconcile.";

  private static final Map<String, Set<String>> DECIDING =
      Map.of(
          "dev.jagt.orchestrator.service.stop.TaskStops", Set.of("stop", "trip"),
          "dev.jagt.orchestrator.service.stop.RoundVerdicts", Set.of(),
          "dev.jagt.orchestrator.flow.Reconciliations", Set.of("reconcile"),
          "dev.jagt.orchestrator.service.SessionNudges", Set.of("resubmitUnsentNudge"),
          "dev.jagt.orchestrator.port.codehost.CodeHost", Set.of("retryFailed"),
          "dev.jagt.orchestrator.service.turn.StepRelay$Delivery", Set.of("UNDER_FRESH"));

  private static final Set<String> HUMAN_PRESSES =
      Set.of(
          "dev.jagt.orchestrator.capability.stop.LiftRerunsRedDeploy",
          "dev.jagt.orchestrator.capability.stop.PauseCapability",
          "dev.jagt.orchestrator.service.plan.PlanApproval");

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    return Measurement.of(Stream.concat(deciders(), namedClassesGone()).toList());
  }

  private static Stream<String> deciders() {
    return MainClasses.CODE.stream()
        .flatMap(owner -> owner.getAccessesFromSelf().stream())
        .filter(ProgressOwnerFitness::decides)
        .map(access -> topLevel(access.getOriginOwner()))
        .filter(owner -> !OWNER.equals(owner) && !owner.startsWith(EFFECTS))
        .filter(owner -> !HUMAN_PRESSES.contains(owner) && !deciding(owner))
        .distinct()
        .sorted()
        .map(owner -> "decides progress outside the reconciler: " + owner);
  }

  private static boolean decides(JavaAccess<?> access) {
    Set<String> members = DECIDING.get(access.getTargetOwner().getName());
    return members != null && members.contains(access.getName());
  }

  private static boolean deciding(String owner) {
    return DECIDING.keySet().stream().anyMatch(member -> topLevel(member).equals(owner));
  }

  private static String topLevel(JavaClass owner) {
    return topLevel(owner.getName());
  }

  private static String topLevel(String name) {
    int nested = name.indexOf('$');
    return nested < 0 ? name : name.substring(0, nested);
  }

  private static Stream<String> namedClassesGone() {
    return NamedClasses.in(SOURCE).stream()
        .filter(name -> !MainClasses.CODE.contain(name))
        .map(name -> "the rule names a class that is gone: " + name);
  }
}
