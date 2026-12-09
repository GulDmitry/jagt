package technical.maintainability.modularity;

import static com.tngtech.archunit.core.domain.JavaCall.Predicates.target;
import static com.tngtech.archunit.core.domain.properties.HasName.Predicates.name;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaCall;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchRule;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

final class ReducerDoorRules {

  private static final Set<String> REDUCERS =
      Set.of(
          "dev.jagt.orchestrator.flow.TaskReducer",
          "dev.jagt.orchestrator.flow.Reduction",
          "dev.jagt.orchestrator.flow.Applying",
          "dev.jagt.orchestrator.flow.Resolving",
          "dev.jagt.orchestrator.flow.StandingMoves",
          "dev.jagt.orchestrator.flow.GateMoves",
          "dev.jagt.orchestrator.flow.TurnMoves",
          "dev.jagt.orchestrator.flow.RepoMoves",
          "dev.jagt.orchestrator.flow.HostMoves",
          "dev.jagt.orchestrator.flow.DeployMoves");
  static final String STATE = "dev.jagt.orchestrator.task.TaskState";

  private static final List<List<String>> REDUCER_ONLY =
      List.of(
          List.of("withStatus"),
          List.of("withStop", "lifted"),
          List.of("withPlanGate"),
          List.of("withGitTrust"),
          List.of("withTold"),
          List.of("withRepoRequest", "withRepo", "withoutRepo"),
          List.of(
              "withChecksRead", "withChecksUnread", "withChecksReset", "withApproved", "withHead"),
          List.of("withInfraRetries"),
          List.of("withUnresolvedThreads"),
          List.of("withReport"),
          List.of("withTurn"),
          List.of("withDeployment"),
          List.of("withSession"));

  private ReducerDoorRules() {}

  static Stream<ArchRule> all() {
    return Stream.of(
            REDUCER_ONLY.stream().map(ReducerDoorRules::reducerOnly),
            Stream.of(reviewRequest(), turnOpenedAndClosed(), roleAndMaster()))
        .flatMap(rules -> rules);
  }

  static DescribedPredicate<JavaCall<?>> calling(Set<String> names) {
    return DescribedPredicate.describe(
        "a call to one of " + names, (JavaCall<?> call) -> names.contains(call.getName()));
  }

  private static DescribedPredicate<JavaClass> outsideTheReducer() {
    return DescribedPredicate.describe(
        "outside the reducer's classes", (JavaClass type) -> !REDUCERS.contains(type.getName()));
  }

  private static ArchRule reducerOnly(List<String> names) {
    return noClasses()
        .that(outsideTheReducer())
        .and()
        .doNotHaveFullyQualifiedName(STATE)
        .should()
        .callMethodWhere(calling(Set.copyOf(names)));
  }

  private static ArchRule reviewRequest() {
    return noClasses()
        .that(outsideTheReducer())
        .and()
        .doNotHaveFullyQualifiedName(STATE)
        .and()
        .doNotHaveFullyQualifiedName("dev.jagt.orchestrator.task.TaskState$TaskStateBuilder")
        .and()
        .doNotHaveFullyQualifiedName("dev.jagt.orchestrator.task.TaskStateBuilder")
        .should()
        .callMethodWhere(
            calling(
                Set.of(
                    "withMrUrl",
                    "withMrUrls",
                    "withReviewRound",
                    "withMerged",
                    "withMergedByHost")));
  }

  private static ArchRule turnOpenedAndClosed() {
    return noClasses()
        .that(outsideTheReducer())
        .and()
        .doNotHaveFullyQualifiedName(STATE)
        .should()
        .callMethodWhere(target(name("withTurn")))
        .orShould()
        .callMethod(Turn.class, "relayed", String.class, String.class, String.class, long.class)
        .orShould()
        .callMethod(Turn.class, "closed", long.class);
  }

  private static ArchRule roleAndMaster() {
    return noClasses()
        .that(outsideTheReducer())
        .and()
        .doNotHaveFullyQualifiedName(STATE)
        .should()
        .callMethod(
            dev.jagt.orchestrator.task.TaskState.class,
            "withRole",
            String.class,
            dev.jagt.orchestrator.task.turn.RoleRecord.class)
        .orShould()
        .callMethod(
            dev.jagt.orchestrator.task.TaskState.class,
            "withMaster",
            dev.jagt.orchestrator.task.master.Master.class);
  }
}
