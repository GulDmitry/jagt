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
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class MoveOfferedActsTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @Test
  void offersToCloseApprovedTaskThatHasNoRequestToDeploy() {
    Move move = Move.forTask(rules, TaskStatus.APPROVED, Facts.defaults(), RoundState.NONE, false);

    assertThat(move.ask()).isEqualTo("you can close the task");
  }

  @ParameterizedTest
  @CsvSource({
    "CI_POLLING, open the Session tab",
    "CI_FAILED, open the Session tab",
    "REVIEWED, close the task"
  })
  void namesWhatIsLeftWhenTheStatusClaimsReviewRequestThatIsNotThere(
      TaskStatus status, String ask) {
    assertThat(Move.forTask(rules, status, Facts.defaults(), RoundState.NONE, false).ask())
        .isEqualTo(ask);
  }

  @ParameterizedTest
  @CsvSource({"APPROVED, you can deploy it", "REVERTED, you can ship a fix"})
  void offersRatherThanOrdersTheActWhoseCardCanWait(TaskStatus status, String ask) {
    assertThat(
            Move.forTask(
                    rules,
                    status,
                    Facts.defaults()
                        .withDelivery(
                            Facts.Delivery.defaults()
                                .withHasReviewRequest(true)
                                .withChecksGreen(true)),
                    RoundState.NONE,
                    false)
                .ask())
        .isEqualTo(ask);
  }

  @Test
  void asksForAnAnswerWhereverTheSessionStoppedToPutTheQuestion() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.DEPLOYED,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.of(AgentReport.QUESTION, false),
            false);

    assertThat(move.ask()).isEqualTo("answer the session");
  }

  @Test
  void asksForTheSessionToBeCheckedWhenItWentQuietWithoutReporting() {
    Move move =
        Move.forTask(rules, TaskStatus.IN_PROGRESS, Facts.defaults(), RoundState.NONE, true);

    assertThat(move.ask()).isEqualTo("check the stopped session");
  }

  @ParameterizedTest
  @EnumSource(TaskStatus.class)
  void highlightsButtonForTheActItsBadgeNames(TaskStatus status) {
    List<Move> badged =
        Stream.of(
                Move.forTask(
                    rules,
                    status,
                    Facts.defaults()
                        .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
                    RoundState.NONE,
                    false),
                Move.forTask(rules, status, Facts.defaults(), RoundState.NONE, false),
                Move.forTask(
                    rules,
                    status,
                    Facts.defaults()
                        .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
                    RoundState.NONE,
                    true),
                Move.forTask(
                    rules,
                    status,
                    Facts.defaults()
                        .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
                    RoundState.NONE,
                    false,
                    AutoReviewWatch.windowElapsed(24)))
            .filter(move -> move.ask() != null)
            .toList();

    assertThat(badged).allSatisfy(move -> assertThat(move.actions()).contains(move.primary()));
  }

  @Test
  void pointsAtTheSessionRatherThanShipWhenRevertedDeployHasNoRequestToShipOnto() {
    Move move = Move.forTask(rules, TaskStatus.REVERTED, Facts.defaults(), RoundState.NONE, false);

    assertThat(move.primary()).isEqualTo(TaskAction.FOCUS);
    assertThat(move.hint())
        .isEqualTo("the deploy was reverted and no request is open; see the Session tab");
  }

  @Test
  void leadsWithNoVerbWhereTheSessionsOwnVerbIsWithdrawnForWantOfTerminal() {
    Facts noTerminal =
        Facts.defaults().withReach(Facts.Reach.defaults().withHost(new Facts.Host(false, true)));

    Move move = Move.forTask(rules, TaskStatus.IN_PROGRESS, noTerminal, RoundState.NONE, false);

    assertThat(move.actions()).doesNotContain(TaskAction.FOCUS);
    assertThat(move.primary()).isNull();
  }

  @Test
  void pointsAtTheSessionRatherThanSweepWhenFailedRunHasNoRequestToReadItFrom() {
    Move move = Move.forTask(rules, TaskStatus.CI_FAILED, Facts.defaults(), RoundState.NONE, false);

    assertThat(move.primary()).isEqualTo(TaskAction.FOCUS);
    assertThat(move.hint())
        .isEqualTo("no review request to read the failure from; see the Session tab");
  }

  @Test
  void saysNothingAboutRoundWhoseOpenThreadsAreTheReviewersToClose() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.REVIEW_PENDING,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.of(AgentReport.NO_CHANGES, false),
            false);

    assertThat(move.owner()).isEqualTo(Owner.CI);
    assertThat(move.attention()).isEqualTo(Attention.NONE);
  }
}
