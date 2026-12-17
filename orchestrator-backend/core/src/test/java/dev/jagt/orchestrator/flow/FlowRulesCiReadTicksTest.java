package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Attention;
import dev.jagt.orchestrator.flow.view.Owner;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.task.TaskStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class FlowRulesCiReadTicksTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"CI_POLLING", "REVIEWED", "APPROVED"})
  void ticksTaskWaitingOnTheHostOntoFailedWhenItsRunReadsRed(TaskStatus waiting) {
    assertThat(ReportLandings.ticks(waiting, TaskStatus.CI_FAILED)).isTrue();
  }

  @ParameterizedTest
  @CsvSource({
    "CI_FAILED, REVIEWED",
    "CI_FAILED, APPROVED",
    "IN_PROGRESS, REVIEWED",
    "IN_PROGRESS, APPROVED"
  })
  void ticksFailedOrQuietTaskOnWhenItsPipelineReadsGreen(TaskStatus from, TaskStatus verdict) {
    assertThat(ReportLandings.ticks(from, verdict)).isTrue();
  }

  @ParameterizedTest
  @CsvSource({
    "NEW, REVIEWED",
    "VERIFYING, APPROVED",
    "SHIPPING, REVIEWED",
    "PLAN_PENDING, REVIEWED",
    "REVIEW_PENDING, APPROVED"
  })
  void leavesTaskItsSessionWorksInWhereItIsWhenItsRunReadsGreen(
      TaskStatus busy, TaskStatus verdict) {
    assertThat(ReportLandings.ticks(busy, verdict)).isFalse();
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"IN_PROGRESS", "REVIEW_PENDING", "SHIPPING", "DEPLOYED"})
  void leavesTaskSomeoneIsOnWhereItIsWhenItsRunReadsRed(TaskStatus busy) {
    assertThat(ReportLandings.ticks(busy, TaskStatus.CI_FAILED)).isFalse();
  }

  @ParameterizedTest
  @CsvSource({"PLAN_PENDING,true", "REVIEW_PENDING,true", "VERIFYING,false"})
  void theMasterReadsPlanOrHandBackButNotRoundStillBeingVerified(TaskStatus status, boolean read) {
    assertThat(StandInStatuses.readByTheArbiter(status)).isEqualTo(read);
  }

  @ParameterizedTest
  @CsvSource({"REVIEW_PENDING,SHIP", "APPROVED,DEPLOY", "DEPLOYED,REVERT"})
  void refusesGitWithTheHumansCredentialsOnceWhatItObeysChanged(
      TaskStatus status, TaskAction action) {
    assertThat(
            rules.allows(
                status,
                action,
                Facts.defaults()
                    .withDelivery(
                        Facts.Delivery.defaults().withHasReviewRequest(true).withLiveDeploy(true))
                    .withWorkspace(Facts.Workspace.defaults().withGitStateChanged(true))))
        .isFalse();
  }

  @Test
  void offersTrustOnlyOnceWhatGitObeysChanged() {
    assertThat(
            rules.allows(
                TaskStatus.APPROVED,
                TaskAction.TRUST,
                Facts.defaults()
                    .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true))
                    .withWorkspace(Facts.Workspace.defaults().withGitStateChanged(true))))
        .isTrue();
    assertThat(
            rules.allows(
                TaskStatus.APPROVED,
                TaskAction.TRUST,
                Facts.defaults()
                    .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true))))
        .isFalse();
  }

  @Test
  void parksTaskWhoseGitChangedWithTheHumanAndTrustAsTheMove() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.APPROVED,
            Facts.defaults()
                .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true))
                .withWorkspace(Facts.Workspace.defaults().withGitStateChanged(true)),
            RoundState.NONE,
            false);

    assertThat(move.owner()).isEqualTo(Owner.YOU);
    assertThat(move.attention()).isEqualTo(Attention.REQUIRED);
    assertThat(move.primary()).isEqualTo(TaskAction.TRUST);
  }

  @Test
  void offersLiftOnlyWhileJagtHoldsTheTaskStopped() {
    assertThat(
            rules.allows(
                TaskStatus.CI_POLLING,
                TaskAction.LIFT,
                Facts.defaults()
                    .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true))
                    .withHold(Facts.Hold.defaults().withStopped(true))))
        .isTrue();
    assertThat(
            rules.allows(
                TaskStatus.CI_POLLING,
                TaskAction.LIFT,
                Facts.defaults()
                    .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true))))
        .isFalse();
  }
}
