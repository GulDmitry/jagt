package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Attention;
import dev.jagt.orchestrator.flow.view.Owner;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.AutoReviewWatch;
import dev.jagt.orchestrator.task.turn.AgentReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class MovePhaseInterruptionsTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"APPROVED", "REVERTED"})
  void offersTheNextMoveWithoutInterruptingWhenNothingIsStuck(TaskStatus status) {
    Move move =
        Move.forTask(
            rules,
            status,
            Facts.defaults()
                .withDelivery(
                    Facts.Delivery.defaults().withHasReviewRequest(true).withChecksGreen(true)),
            RoundState.NONE,
            false);

    assertThat(move.owner()).isEqualTo(Owner.YOU);
    assertThat(move.attention()).isEqualTo(Attention.OPTIONAL);
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"REVIEW_PENDING", "CI_FAILED", "DEPLOY_CONFLICT"})
  void interruptsForTaskThatMovesNoFurtherWithoutTheHuman(TaskStatus status) {
    assertThat(
            Move.forTask(
                    rules,
                    status,
                    Facts.defaults()
                        .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
                    RoundState.NONE,
                    false)
                .attention())
        .isEqualTo(Attention.REQUIRED);
  }

  @Test
  void interruptsWhenAnAgentAsksFromStatusThatWouldOtherwiseWait() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.APPROVED,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.of(AgentReport.QUESTION, false),
            false);

    assertThat(move.attention()).isEqualTo(Attention.REQUIRED);
  }

  @Test
  void interruptsForAnAgentThatWentQuietWithoutReportingAnything() {
    Move move =
        Move.forTask(rules, TaskStatus.IN_PROGRESS, Facts.defaults(), RoundState.NONE, true);

    assertThat(move.attention()).isEqualTo(Attention.REQUIRED);
  }

  @Test
  void waitsOnTheChecksWithoutBadgeWhenApprovedBeforeTheyReadGreen() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.APPROVED,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.NONE,
            false);

    assertThat(move.owner()).isEqualTo(Owner.CI);
    assertThat(move.hint()).contains("checks to read green");
  }

  @Test
  void offersToReadTheChecksWhenApprovedBeforeGreenAndNothingPollsTheHost() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.APPROVED,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.NONE,
            false,
            AutoReviewWatch.windowElapsed(24));

    assertThat(move.ask()).isEqualTo("you can read the checks");
    assertThat(move.primary()).isEqualTo(TaskAction.SWEEP);
  }

  @Test
  void waitsOnTheReviewerAfterCleanRoundThatNobodyHasApprovedYet() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.REVIEWED,
            Facts.defaults()
                .withDelivery(
                    Facts.Delivery.defaults().withHasReviewRequest(true).withChecksGreen(true)),
            RoundState.NONE,
            false,
            AutoReviewWatch.watching(60_000));

    assertThat(move.owner()).isEqualTo(Owner.CI);
    assertThat(move.primary()).isNull();
    assertThat(move.actions()).contains(TaskAction.DEPLOY);
    assertThat(move.hint()).contains("waiting for an approval");
  }

  @Test
  void highlightsTheReadWhenNothingIsPollingForTheApprovalAtAll() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.REVIEWED,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.NONE,
            false);

    assertThat(move.owner()).isEqualTo(Owner.CI);
    assertThat(move.primary()).isEqualTo(TaskAction.SWEEP);
    assertThat(move.hint()).contains("nothing is polling for the approval");
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"REVIEW_PENDING", "CI_FAILED", "REVIEWED", "APPROVED", "REVERTED", "DEPLOYED"})
  void highlightsTheAnswerRatherThanVerbThatActsWhileQuestionIsOpen(TaskStatus status) {
    Move move =
        Move.forTask(
            rules,
            status,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.of(AgentReport.QUESTION, false),
            false);

    assertThat(move.primary()).isEqualTo(TaskAction.FOCUS);
  }

  @Test
  void handsCleanRoundBackToTheHumanOnceNothingPollsItForTheApproval() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.REVIEWED,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.NONE,
            false,
            AutoReviewWatch.windowElapsed(24));

    assertThat(move.owner()).isEqualTo(Owner.YOU);
    assertThat(move.primary()).isEqualTo(TaskAction.SWEEP);
    assertThat(move.hint()).contains("nothing is polling for the approval");
  }
}
