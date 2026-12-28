package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Attention;
import dev.jagt.orchestrator.flow.view.Owner;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class MoveAdviceOrderTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @Test
  void offersTheHumanThePlanApprovalOnceTheMasterHasLeftThePlan() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.PLAN_PENDING,
            Facts.defaults(),
            RoundState.of(AgentReport.PLAIN, false).withArbiterReading(false),
            false);

    assertThat(move.owner()).isEqualTo(Owner.YOU);
    assertThat(move.actions()).contains(TaskAction.APPROVE_PLAN);
  }

  @ParameterizedTest
  @EnumSource(TaskStatus.class)
  void answersForEveryStatusThereIsSoNoTaskCanRenderAsUnknown(TaskStatus status) {
    Move move = Move.forTask(rules, status, Facts.defaults(), RoundState.NONE, false);

    assertThat(move.phase()).isNotNull();
    assertThat(move.owner()).isNotNull();
    assertThat(move.hint()).isNotBlank();
    assertThat(move.actions()).isNotEmpty();
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"IN_PROGRESS", "CI_POLLING", "REVIEW_PENDING"})
  void letsYouLiftYourPauseWithoutItCountingAsNeedingYou(TaskStatus status) {
    Move move =
        Move.forTask(
            rules,
            status,
            Facts.defaults().withHold(Facts.Hold.defaults().withStopped(true).withPaused(true)),
            RoundState.NONE,
            false);

    assertThat(move.attention()).isEqualTo(Attention.OPTIONAL);
    assertThat(move.ask()).isEqualTo("you can lift the pause");
    assertThat(move.primary()).isEqualTo(TaskAction.LIFT);
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"REVIEW_PENDING", "REVERTED"})
  void leadsWithDoneWhereEveryRequestIsMergedAndTheRoundOrRevertWaits(TaskStatus status) {
    TaskAction primary =
        Move.forTask(
                rules,
                status,
                Facts.defaults()
                    .withDelivery(
                        Facts.Delivery.defaults()
                            .withHasReviewRequest(true)
                            .withRequestMerged(true)),
                RoundState.of(AgentReport.NO_CHANGES, true),
                false)
            .primary();

    assertThat(primary).isEqualTo(TaskAction.DONE);
  }

  @ParameterizedTest
  @EnumSource(TaskStatus.class)
  void withholdsShipWhereEveryRequestIsMerged(TaskStatus status) {
    List<TaskAction> actions =
        Move.forTask(
                rules,
                status,
                Facts.defaults()
                    .withDelivery(
                        Facts.Delivery.defaults()
                            .withHasReviewRequest(true)
                            .withRequestMerged(true)),
                RoundState.NONE,
                false)
            .actions();

    assertThat(actions).doesNotContain(TaskAction.SHIP);
  }

  @ParameterizedTest
  @EnumSource(TaskStatus.class)
  void offersWhatMovesTheTaskOnBeforeWhatOnlyLooksAtIt(TaskStatus status) {
    List<TaskAction> actions =
        Move.forTask(
                rules,
                status,
                Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
                RoundState.NONE,
                false)
            .actions();

    assertThat(actions).isSortedAccordingTo(Comparator.comparing(TaskAction::group));
    assertThat(actions)
        .containsSubsequence(
            TaskAction.FOCUS, TaskAction.RESPAWN, TaskAction.CODE, TaskAction.DIFF);
  }

  @ParameterizedTest
  @CsvSource({"NEW, false", "IN_PROGRESS, true", "DEPLOYED, true", "DONE, false"})
  void offersTheRefreshOfLocalFilesOnceTheWorktreesAreCut(TaskStatus status, boolean offered) {
    List<TaskAction> actions =
        Move.forTask(rules, status, Facts.defaults(), RoundState.NONE, false).actions();

    assertThat(actions.contains(TaskAction.REFRESH)).isEqualTo(offered);
  }

  @ParameterizedTest
  @CsvSource({
    "NEW, true",
    "IN_PROGRESS, true",
    "SHIPPING, true",
    "VERIFYING, false",
    "REVIEW_PENDING, false",
    "CI_POLLING, false"
  })
  void callsTurnEndUnreportedOnlyWhileTheMoveIsStillTheAgents(
      TaskStatus status, boolean unreported) {
    assertThat(Move.endsUnreported(status)).isEqualTo(unreported);
  }

  @ParameterizedTest
  @CsvSource({
    "DEPLOYED, true",
    "APPROVED, true",
    "CI_FAILED, true",
    "REVERTED, false",
    "DEPLOY_CONFLICT, false",
    "DONE, false"
  })
  void measuresTurnByTheTreeAtEveryStatusButTheEndedOnes(TaskStatus status, boolean onTheTree) {
    assertThat(Move.endsOnTheTree(status)).isEqualTo(onTheTree);
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"REVIEW_PENDING", "PLAN_PENDING"})
  void leavesWhatTheMasterHasYetToReadOffTheHumansMoves(TaskStatus status) {
    Move move =
        Move.forTask(
            rules,
            status,
            Facts.defaults(),
            RoundState.of(AgentReport.PLAIN, false).withArbiterReading(true),
            false);

    assertThat(move.owner()).isEqualTo(Owner.AGENT);
    assertThat(move.attention()).isEqualTo(Attention.NONE);
    assertThat(move.hint()).isEqualTo("the Master is reading this round; no action required");
  }
}
