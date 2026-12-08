package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.deploy.RedCause;
import dev.jagt.orchestrator.flow.view.Attention;
import dev.jagt.orchestrator.flow.view.Owner;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FlowRulesStopAndRoundVerdictsTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @ParameterizedTest
  @CsvSource({
    "NEW,false,false",
    "PLAN_PENDING,false,false",
    "IN_PROGRESS,false,true",
    "REVERTED,false,true",
    "DONE,false,false",
    "IN_PROGRESS,true,false"
  })
  void offersPauseOnlyToStartedTaskNotAlreadyStopped(
      TaskStatus status, boolean stopped, boolean offered) {
    assertThat(
            rules.allows(
                status,
                TaskAction.PAUSE,
                Facts.defaults().withHold(Facts.Hold.defaults().withStopped(stopped))))
        .isEqualTo(offered);
  }

  @Test
  void offersOneLiftVerbOnStop() {
    List<TaskAction> offered =
        rules.allowed(
            TaskStatus.IN_PROGRESS,
            Facts.defaults().withHold(Facts.Hold.defaults().withStopped(true)));

    assertThat(offered)
        .filteredOn(action -> action.label().startsWith("Lift"))
        .containsExactly(TaskAction.LIFT);
  }

  @Test
  void parksStoppedTaskWithTheHumanAndLiftAsTheMove() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.CI_POLLING,
            Facts.defaults()
                .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true))
                .withHold(Facts.Hold.defaults().withStopped(true)),
            RoundState.NONE,
            false);

    assertThat(move.owner()).isEqualTo(Owner.YOU);
    assertThat(move.attention()).isEqualTo(Attention.REQUIRED);
    assertThat(move.primary()).isEqualTo(TaskAction.LIFT);
  }

  @ParameterizedTest
  @CsvSource({"true,false", "false,false", "true,true", "false,true"})
  void stopsTaskWhoseRoundReadsRedWhateverElseItSays(boolean unresolved, boolean approved) {
    assertThat(ReportLandings.readReview(unresolved, approved, Pipeline.RED, RedCause.CODE, false))
        .contains(TaskStatus.CI_FAILED);
  }

  @ParameterizedTest
  @CsvSource({"true,false", "false,false", "true,true", "false,true"})
  void keepsTaskWhereItIsWhileRedRunThatDiedOnInfrastructureHasRetryLeft(
      boolean unresolved, boolean approved) {
    assertThat(
            ReportLandings.readReview(
                unresolved, approved, Pipeline.RED, RedCause.INFRASTRUCTURE, true))
        .isEmpty();
  }

  @Test
  void stopsTaskWhoseRedRunDiedOnInfrastructureOnceNoRetryIsLeft() {
    assertThat(
            ReportLandings.readReview(false, false, Pipeline.RED, RedCause.INFRASTRUCTURE, false))
        .contains(TaskStatus.CI_FAILED);
  }

  @ParameterizedTest
  @CsvSource({"GREEN,false", "GREEN,true", "RUNNING,true", "NONE,false"})
  void leavesTaskWhereItIsWhileThreadIsStillOpen(Pipeline checks, boolean approved) {
    assertThat(ReportLandings.readReview(true, approved, checks, RedCause.CODE, false)).isEmpty();
  }

  @ParameterizedTest
  @CsvSource({"GREEN", "RUNNING", "UNKNOWN", "NONE"})
  void approvesRoundWithNothingOpenWhateverTheChecksSaidShortOfRed(Pipeline checks) {
    assertThat(ReportLandings.readReview(false, true, checks, RedCause.CODE, false))
        .contains(TaskStatus.APPROVED);
  }

  @Test
  void reviewsCleanGreenRoundNobodyApprovedYet() {
    assertThat(ReportLandings.readReview(false, false, Pipeline.GREEN, RedCause.CODE, false))
        .contains(TaskStatus.REVIEWED);
  }
}
