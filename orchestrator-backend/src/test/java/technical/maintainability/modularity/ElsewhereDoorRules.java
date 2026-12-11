package technical.maintainability.modularity;

import static com.tngtech.archunit.core.domain.JavaCall.Predicates.target;
import static com.tngtech.archunit.core.domain.properties.HasName.Predicates.name;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.lang.ArchRule;
import dev.jagt.orchestrator.flow.FlowReports;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.job.TaskJob;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

final class ElsewhereDoorRules {

  private static final List<String> SESSION_SIGN =
      List.of(
          "withHalt",
          "withQuietSince",
          "withMovedAt",
          "withWorkStartedAt",
          "withReportedAt",
          "withStampedAsk");

  private ElsewhereDoorRules() {}

  static Stream<ArchRule> all() {
    return Stream.of(
        sessionSign(),
        noTaskJobWatchNamesThePause(),
        statusRestored(),
        tickedByTheReconcileJobAlone());
  }

  private static ArchRule sessionSign() {
    return noClasses()
        .that()
        .resideOutsideOfPackage("dev.jagt.orchestrator.flow..")
        .and()
        .doNotHaveFullyQualifiedName(ReducerDoorRules.STATE)
        .and()
        .doNotHaveFullyQualifiedName("dev.jagt.orchestrator.task.session.Session")
        .should()
        .callMethodWhere(ReducerDoorRules.calling(Set.copyOf(SESSION_SIGN)));
  }

  private static ArchRule noTaskJobWatchNamesThePause() {
    return noClasses()
        .that()
        .implement(TaskJob.class)
        .should()
        .accessField(StopKind.class, "PAUSE")
        .orShould()
        .callMethod(StopKind.class, "values");
  }

  private static ArchRule statusRestored() {
    return noClasses()
        .that()
        .doNotHaveFullyQualifiedName("dev.jagt.orchestrator.flow.StandingClaims")
        .and()
        .doNotHaveFullyQualifiedName(ReducerDoorRules.STATE)
        .should()
        .callMethodWhere(target(name("restoredFrom")));
  }

  private static ArchRule tickedByTheReconcileJobAlone() {
    return noClasses()
        .that()
        .doNotHaveFullyQualifiedName("dev.jagt.orchestrator.job.reconcile.ReconcileJob")
        .should()
        .callMethod(FlowReports.class, "tick", String.class, Duration.class);
  }
}
