package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.task.TaskStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class FlowRulesRevertAndOutcomesTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @Test
  void revertsWhatDeployStoppedByConflictLeftLive() {
    assertThat(rules.allows(TaskStatus.DEPLOY_CONFLICT, TaskAction.REVERT, Facts.defaults()))
        .isTrue();
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      mode = EnumSource.Mode.EXCLUDE,
      names = {"DEPLOYED", "DEPLOY_CONFLICT"})
  void refusesRevertForTaskWithNothingLiveToTakeBackOut(TaskStatus status) {
    assertThat(
            rules.allows(
                status,
                TaskAction.REVERT,
                Facts.defaults()
                    .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true))))
        .isFalse();
  }

  @ParameterizedTest
  @EnumSource(TaskStatus.class)
  void readsReviewRoundFromAnywhereButOnlyWhereThereIsRequestToRead(TaskStatus status) {
    assertThat(
            rules.allows(
                status,
                TaskAction.SWEEP,
                Facts.defaults()
                    .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true))))
        .isTrue();
    assertThat(rules.allows(status, TaskAction.SWEEP, Facts.defaults())).isFalse();
  }

  @ParameterizedTest
  @EnumSource(TaskStatus.class)
  void letsHumanLookAtCloseOrRestartTaskWhereverItGotTo(TaskStatus status) {
    assertThat(rules.allowed(status, Facts.defaults()))
        .contains(
            TaskAction.FOCUS,
            TaskAction.CODE,
            TaskAction.DIFF,
            TaskAction.RESPAWN,
            TaskAction.DONE);
  }

  @ParameterizedTest
  @CsvSource({
    "SHIP,OK,CI_POLLING",
    "SHIP,RELAYED,SHIPPING",
    "DEPLOY,OK,DEPLOYED",
    "DEPLOY,CONFLICT,DEPLOY_CONFLICT",
    "REVERT,OK,REVERTED",
    "REVERT,PARTIAL,DEPLOYED",
    "REVERT,CONFLICT,DEPLOY_CONFLICT"
  })
  void movesTheTaskWhereTheOutcomeOfTheActionSays(
      TaskAction action, Outcome.Kind outcome, TaskStatus next) {
    assertThat(rules.next(TaskStatus.REVIEWED, action, outcome)).contains(next);
  }

  @ParameterizedTest
  @CsvSource({"FOCUS,OK", "CODE,OK", "SHIP,CONFLICT", "REVERT,RELAYED"})
  void leavesTheTaskWhereItIsForAnOutcomeTheTableMapsNowhere(
      TaskAction action, Outcome.Kind outcome) {
    assertThat(rules.next(TaskStatus.REVIEWED, action, outcome)).isEmpty();
  }

  @ParameterizedTest
  @CsvSource({"DEPLOYED", "DEPLOY_CONFLICT"})
  void letsRevertNameMergeWhereTheDeployIsLive(TaskStatus status) {
    assertThat(rules.next(status, TaskAction.REVERT, Outcome.Kind.RELAYED)).contains(status);
  }

  @ParameterizedTest
  @CsvSource({"IN_PROGRESS", "CI_POLLING", "DEPLOYED", "DEPLOY_CONFLICT", "REVERTED"})
  void keepsTheTaskWhereItIsWhenItsGitCaseIsHandedToTheSession(TaskStatus status) {
    assertThat(rules.next(status, TaskAction.HAND_OFF, Outcome.Kind.RELAYED)).contains(status);
  }

  @Test
  void keepsTheConflictWaitingWhenRevertFromItTookOutOnlySomeOfTheDeploy() {
    assertThat(rules.next(TaskStatus.DEPLOY_CONFLICT, TaskAction.REVERT, Outcome.Kind.PARTIAL))
        .isEmpty();
  }
}
