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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class MoveQuestionAttentionTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @Test
  void asksTheHumanAboutTaskWaitingOnChecksWithNoRequestToRead() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.CI_POLLING,
            Facts.defaults(),
            RoundState.NONE,
            false,
            AutoReviewWatch.watching(60_000));

    assertThat(move.owner()).isEqualTo(Owner.YOU);
    assertThat(move.hint()).contains("no review request");
    assertThat(move.actions()).doesNotContain(TaskAction.SWEEP);
  }

  @Test
  void pointsAtTheAgentWhenTheRoundEndedInQuestionInsteadOfAtTheShipButton() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.REVIEW_PENDING,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.of(AgentReport.QUESTION, false),
            false);

    assertThat(move.primary()).isEqualTo(TaskAction.FOCUS);
    assertThat(move.hint())
        .isEqualTo("read the round and the question it left in the Session tab, then ship");
  }

  @Test
  void leavesQuestionUnshoutedWhilePollIsStillReadingTheRoundItWasAskedOn() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.REVIEW_PENDING,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.of(AgentReport.QUESTION, false),
            false,
            AutoReviewWatch.watching(60_000));

    assertThat(move.owner()).isEqualTo(Owner.YOU);
    assertThat(move.attention()).isEqualTo(Attention.OPTIONAL);
    assertThat(move.ask()).isEqualTo("you can review the round");
  }

  @Test
  void interruptsForTheSameQuestionOnceNothingIsPollingTheRoundAnyMore() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.REVIEW_PENDING,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.of(AgentReport.QUESTION, false),
            false,
            AutoReviewWatch.windowElapsed(24));

    assertThat(move.attention()).isEqualTo(Attention.REQUIRED);
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"IN_PROGRESS", "CI_FAILED", "DEPLOY_CONFLICT", "APPROVED", "DEPLOYED"})
  void interruptsForQuestionNoCommentOnTheRequestCanReachEvenWhileThatRequestIsPolled(
      TaskStatus status) {
    Move move =
        Move.forTask(
            rules,
            status,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.of(AgentReport.QUESTION, false),
            false,
            AutoReviewWatch.watching(60_000));

    assertThat(move.attention()).isEqualTo(Attention.REQUIRED);
  }

  @Test
  void asksForTheRoundToBeReadRatherThanTheSessionAnsweredWhenTheQuestionCameBackWithIt() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.REVIEW_PENDING,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.of(AgentReport.QUESTION, false),
            false);

    assertThat(move.ask()).isEqualTo("review the round");
  }

  @ParameterizedTest
  @CsvSource({"NEW", "IN_PROGRESS", "SHIPPING"})
  void handsAnAgentThatStoppedToAskBackToTheHumanInsteadOfSayingItIsStillWorking(
      TaskStatus status) {
    Move move =
        Move.forTask(
            rules, status, Facts.defaults(), RoundState.of(AgentReport.QUESTION, false), false);

    assertThat(move.owner()).isEqualTo(Owner.YOU);
    assertThat(move.hint()).contains("answer the question");
    assertThat(move.primary()).isEqualTo(TaskAction.FOCUS);
  }

  @ParameterizedTest
  @CsvSource({"NEW", "IN_PROGRESS", "SHIPPING"})
  void handsAnAgentThatWentQuietBackToTheHumanInsteadOfSayingItIsStillWorking(TaskStatus status) {
    Move move = Move.forTask(rules, status, Facts.defaults(), RoundState.NONE, true);

    assertThat(move.owner()).isEqualTo(Owner.YOU);
    assertThat(move.hint()).contains("stopped without reporting");
    assertThat(move.primary()).isEqualTo(TaskAction.FOCUS);
  }

  @Test
  void quotesTheQuestionRatherThanTheSilenceWhenAnAgentAskedBeforeItStopped() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.IN_PROGRESS,
            Facts.defaults(),
            RoundState.of(AgentReport.QUESTION, false),
            true);

    assertThat(move.owner()).isEqualTo(Owner.YOU);
    assertThat(move.hint()).contains("answer the question");
  }
}
