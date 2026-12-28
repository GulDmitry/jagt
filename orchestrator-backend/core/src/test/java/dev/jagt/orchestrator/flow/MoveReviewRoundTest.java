package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Owner;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.AutoReviewWatch;
import dev.jagt.orchestrator.task.turn.AgentReport;
import org.junit.jupiter.api.Test;

class MoveReviewRoundTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @Test
  void leadsWithTheRevertAndSaysSoWhereTheConflictIsRevertsAndNotDeploys() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.DEPLOY_CONFLICT,
            Facts.defaults()
                .withDelivery(
                    Facts.Delivery.defaults()
                        .withHasReviewRequest(true)
                        .withLiveDeploy(true)
                        .withRevertConflict(true)),
            RoundState.NONE,
            false);

    assertThat(move.primary()).isEqualTo(TaskAction.REVERT);
    assertThat(move.hint()).endsWith("git add, then revert");
  }

  @Test
  void doesNotAdviseShipForReviewRoundThatChangedNothing() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.REVIEW_PENDING,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.of(AgentReport.NO_CHANGES, false),
            false,
            AutoReviewWatch.watching(60_000));

    assertThat(move.primary()).isNull();
    assertThat(move.owner()).isEqualTo(Owner.CI);
    assertThat(move.hint()).isEqualTo("nothing to ship; the open threads are the reviewer's move");
    assertThat(move.actions()).contains(TaskAction.SHIP);
  }

  @Test
  void handsReviewRoundBackToTheHumanOncePollingHasStoppedForIt() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.REVIEW_PENDING,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.of(AgentReport.NO_CHANGES, false),
            false,
            AutoReviewWatch.windowElapsed(24));

    assertThat(move.owner()).isEqualTo(Owner.YOU);
    assertThat(move.primary()).isEqualTo(TaskAction.SWEEP);
    assertThat(move.hint())
        .isEqualTo("nothing is polling this round; sweep reads the comments and checks now");
    assertThat(move.ask()).isEqualTo("read the review");
  }

  @Test
  void leavesTaskWithItsAgentWhenThePollingWindowElapsedWhileItWorks() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.IN_PROGRESS,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.NONE,
            false,
            AutoReviewWatch.windowElapsed(24));

    assertThat(move.owner()).isEqualTo(Owner.AGENT);
    assertThat(move.hint()).isEqualTo("agent is working; no action required");
  }

  @Test
  void stillAdvisesShipWhenTheRoundLeftRepliesToPostEvenThoughItChangedNoCode() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.REVIEW_PENDING,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.of(AgentReport.NO_CHANGES, true),
            false);

    assertThat(move.primary()).isEqualTo(TaskAction.SHIP);
    assertThat(move.hint())
        .isEqualTo("no code changed; ship posts the drafted replies and nothing else");
  }

  @Test
  void asksTheHumanToCloseRoundThatChangedNothingAndHasNoRequest() {
    Facts nothingToShip =
        Facts.defaults().withWorkspace(Facts.Workspace.defaults().withNothingToShip(true));

    Move move =
        Move.forTask(
            rules,
            TaskStatus.REVIEW_PENDING,
            nothingToShip,
            RoundState.of(AgentReport.NO_CHANGES, false),
            false);

    assertThat(move.owner()).isEqualTo(Owner.YOU);
    assertThat(move.primary()).isEqualTo(TaskAction.DONE);
    assertThat(move.hint()).contains("done closes the task");
    assertThat(move.ask()).isEqualTo("close the task");
    assertThat(move.actions()).doesNotContain(TaskAction.SHIP);
  }

  @Test
  void offersShipOnRoundWithWorkWhenNothingIsMeasuredToBeMissing() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.REVIEW_PENDING,
            Facts.defaults(),
            RoundState.of(AgentReport.PLAIN, false),
            false);

    assertThat(move.actions()).contains(TaskAction.SHIP);
    assertThat(move.ask()).isEqualTo("review and ship");
  }

  @Test
  void keepsTheRoundWithTheHumanWhenTheDraftedRepliesStillNeedShip() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.REVIEW_PENDING,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.of(AgentReport.NO_CHANGES, true),
            false);

    assertThat(move.owner()).isEqualTo(Owner.YOU);
    assertThat(move.ask()).isEqualTo("post the drafted replies");
  }

  @Test
  void asksTheHumanToSweepRoundThePollHasGivenUpOn() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.CI_POLLING,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.NONE,
            false,
            AutoReviewWatch.windowElapsed(24));

    assertThat(move.owner()).isEqualTo(Owner.YOU);
    assertThat(move.hint()).contains("nothing is polling this round");
  }

  @Test
  void leavesRoundStillBeingPolledWithTheHost() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.CI_POLLING,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.NONE,
            false,
            AutoReviewWatch.watching(60_000));

    assertThat(move.owner()).isEqualTo(Owner.CI);
  }
}
