package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Owner;
import dev.jagt.orchestrator.flow.view.Phase;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class MovePhaseDistinctPhasesTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"CI_POLLING", "REVIEWED"})
  void handsTheTaskOverForQuestionAskedFromStatusThatWaitsOnTheCodeHost(TaskStatus status) {
    Move move =
        Move.forTask(
            rules,
            status,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.of(AgentReport.QUESTION, false),
            false);

    assertThat(move.owner()).isEqualTo(Owner.YOU);
    assertThat(move.hint()).contains("answer the question");
  }

  @Test
  void leavesClosedTaskAloneWhateverItsLastMessageSaid() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.DONE,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.of(AgentReport.QUESTION, false),
            false);

    assertThat(move.owner()).isEqualTo(Owner.NOBODY);
  }

  @ParameterizedTest
  @CsvSource({
    "REVIEW_PENDING,false,REVIEW",
    "CI_POLLING,true,CHECK",
    "REVIEWED,true,READY",
    "APPROVED,true,READY"
  })
  void collapsesTheFourStatusesThatAllReadAsReviewIntoDistinctPhases(
      TaskStatus status, boolean hasRequest, Phase phase) {
    assertThat(
            Move.forTask(
                    rules,
                    status,
                    Facts.defaults()
                        .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(hasRequest)),
                    RoundState.NONE,
                    false)
                .phase())
        .isEqualTo(phase);
  }

  @Test
  void neverMakesDeployThePrimaryMoveOfTaskThatHasNoRequestToLand() {
    Move move = Move.forTask(rules, TaskStatus.REVIEWED, Facts.defaults(), RoundState.NONE, false);

    assertThat(move.actions()).doesNotContain(TaskAction.DEPLOY);
    assertThat(move.actions()).contains(move.primary());
  }

  @ParameterizedTest
  @CsvSource(
      nullValues = "NOTHING",
      value = {
        "REVIEW_PENDING,false,SHIP",
        "CI_FAILED,true,SWEEP",
        "APPROVED,true,DEPLOY",
        "DEPLOYED,true,DONE",
        "IN_PROGRESS,false,FOCUS",
        "DONE,false,NOTHING"
      })
  void pointsAtTheOneObviousActionForEachStatus(
      TaskStatus status, boolean hasRequest, TaskAction primary) {
    assertThat(
            Move.forTask(
                    rules,
                    status,
                    Facts.defaults()
                        .withDelivery(
                            Facts.Delivery.defaults()
                                .withHasReviewRequest(hasRequest)
                                .withChecksGreen(true)),
                    RoundState.NONE,
                    false)
                .primary())
        .isEqualTo(primary);
  }

  @Test
  void offersShipForTaskStuckAtShippingBecauseTheDeadAgentIsWhatMakesItStuck() {
    assertThat(
            Move.forTask(rules, TaskStatus.SHIPPING, Facts.defaults(), RoundState.NONE, false)
                .actions())
        .contains(TaskAction.SHIP);
  }

  @Test
  void advisesFixOntoTheSameRequestForTaskWhoseDeployWasTakenBackOut() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.REVERTED,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.NONE,
            false);

    assertThat(move.primary()).isEqualTo(TaskAction.SHIP);
    assertThat(move.actions()).contains(TaskAction.SHIP);
  }

  @Test
  void sendsTheHumanToTheAgentWhenReversionHasNoRequestToShipOnto() {
    assertThat(
            Move.forTask(rules, TaskStatus.REVERTED, Facts.defaults(), RoundState.NONE, false)
                .primary())
        .isEqualTo(TaskAction.FOCUS);
  }

  @Test
  void leavesReversionInTheDeployPhaseBecauseThatIsWhereItWentWrong() {
    assertThat(
            Move.forTask(
                    rules,
                    TaskStatus.REVERTED,
                    Facts.defaults()
                        .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
                    RoundState.NONE,
                    false)
                .phase())
        .isEqualTo(Phase.DEPLOY);
  }

  @Test
  void asksTheHumanToCheckTheStoppedSessionWhereTheAgentWentSilent() {
    Move move =
        Move.forTask(rules, TaskStatus.IN_PROGRESS, Facts.defaults(), RoundState.NONE, true);

    assertThat(move.owner()).isEqualTo(Owner.YOU);
    assertThat(move.ask()).isEqualTo("check the stopped session");
  }
}
