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
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class MoveOwnerAttentionTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"REVIEW_PENDING", "CI_POLLING", "DEPLOYED", "DONE"})
  void keepsTheOwnerOfStatusThatWasNeverTheAgentsEvenIfSilenceWasStamped(TaskStatus status) {
    assertThat(
            Move.forTask(
                rules,
                status,
                Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
                RoundState.NONE,
                true))
        .isEqualTo(
            Move.forTask(
                rules,
                status,
                Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
                RoundState.NONE,
                false));
  }

  @Test
  void namesTheHumanAsTheOwnerOfExactlyTheStatusesThatWaitForOne() {
    Facts facts =
        Facts.defaults()
            .withDelivery(
                Facts.Delivery.defaults().withHasReviewRequest(true).withChecksGreen(true));
    var waitingOnYou =
        Arrays.stream(TaskStatus.values())
            .filter(status ->
                Move.forTask(rules, status, facts, RoundState.NONE, false).owner() == Owner.YOU)
            .toList();

    assertThat(waitingOnYou)
        .containsExactly(
            TaskStatus.PLAN_PENDING,
            TaskStatus.REVIEW_PENDING,
            TaskStatus.CI_FAILED,
            TaskStatus.APPROVED,
            TaskStatus.DEPLOY_CONFLICT,
            TaskStatus.REVERTED);
  }

  @Test
  void asksForNothingOnceTheChangeIsLiveWhileStillOfferingTheClose() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.DEPLOYED,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.NONE,
            false);

    assertThat(move.owner()).isEqualTo(Owner.NOBODY);
    assertThat(move.primary()).isEqualTo(TaskAction.DONE);
  }

  @Test
  void stillAsksForTheHumanWhenAnAgentQuestionOutlivesTheDeploy() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.DEPLOYED,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.of(AgentReport.QUESTION, false),
            false);

    assertThat(move.owner()).isEqualTo(Owner.YOU);
    assertThat(move.hint()).contains("answer the question");
  }

  @ParameterizedTest
  @EnumSource(TaskStatus.class)
  void saysNothingAboutAttentionUnlessTheMoveIsTheHumansOwn(TaskStatus status) {
    Move move =
        Move.forTask(
            rules,
            status,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.NONE,
            false);

    assertThat(move.attention() == Attention.NONE).isEqualTo(move.owner() != Owner.YOU);
  }

  @ParameterizedTest
  @EnumSource(TaskStatus.class)
  void namesTheActOnEveryCardWhoseMoveIsTheHumansOwn(TaskStatus status) {
    Move working =
        Move.forTask(
            rules,
            status,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.NONE,
            false);
    Move stopped =
        Move.forTask(
            rules,
            status,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.NONE,
            true);
    Move asked =
        Move.forTask(
            rules,
            status,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.of(AgentReport.QUESTION, false),
            false);
    Move unpolled =
        Move.forTask(
            rules,
            status,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.NONE,
            false,
            AutoReviewWatch.windowElapsed(24));
    Move requestless = Move.forTask(rules, status, Facts.defaults(), RoundState.NONE, false);

    assertThat(working.ask() == null).isEqualTo(working.attention() == Attention.NONE);
    assertThat(stopped.ask() == null).isEqualTo(stopped.attention() == Attention.NONE);
    assertThat(asked.ask() == null).isEqualTo(asked.attention() == Attention.NONE);
    assertThat(unpolled.ask() == null).isEqualTo(unpolled.attention() == Attention.NONE);
    assertThat(requestless.ask() == null).isEqualTo(requestless.attention() == Attention.NONE);
  }

  @ParameterizedTest
  @CsvSource({
    "REVIEW_PENDING, review and ship",
    "CI_FAILED, relay the failed checks",
    "DEPLOY_CONFLICT, resolve the conflict"
  })
  void namesTheActItWantsRatherThanHowLoudlyItWantsIt(TaskStatus status, String ask) {
    assertThat(
            Move.forTask(
                    rules,
                    status,
                    Facts.defaults()
                        .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
                    RoundState.NONE,
                    false)
                .ask())
        .isEqualTo(ask);
  }

  @Test
  void namesTheReadWhenTheRoundIsBackWithTheHumanBecauseNothingPollsIt() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.CI_POLLING,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.NONE,
            false,
            AutoReviewWatch.windowElapsed(24));

    assertThat(move.ask()).isEqualTo("read the review");
  }

  @Test
  void asksForTheApprovalRatherThanReadOnRoundThatCameBackWithNothingUnresolved() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.REVIEWED,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.NONE,
            false,
            AutoReviewWatch.windowElapsed(24));

    assertThat(move.ask()).isEqualTo("check for the approval");
  }
}
