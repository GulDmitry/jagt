package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.task.TaskStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class FlowRulesShipAndDeployVerbsTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @Test
  void movesAnApprovedPlanBackToWorkOnceTheSessionIsTold() {
    assertThat(rules.next(TaskStatus.PLAN_PENDING, TaskAction.APPROVE_PLAN, Outcome.Kind.RELAYED))
        .contains(TaskStatus.IN_PROGRESS);
  }

  @Test
  void shipsStuckTaskAgainOnlyOnceTheAgentThatWasPushingItIsGone() {
    assertThat(rules.allows(TaskStatus.SHIPPING, TaskAction.SHIP, Facts.defaults())).isTrue();
    assertThat(
            rules.allows(
                TaskStatus.SHIPPING,
                TaskAction.SHIP,
                Facts.defaults()
                    .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true))
                    .withHold(Facts.Hold.defaults().withAgentLive(() -> true))))
        .isFalse();
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"CI_POLLING", "CI_FAILED", "REVIEWED", "DEPLOYED", "REVERTED"})
  void shipsFurtherRoundOnlyOntoRequestThatIsAlreadyOpen(TaskStatus status) {
    assertThat(
            rules.allows(
                status,
                TaskAction.SHIP,
                Facts.defaults()
                    .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true))))
        .isTrue();
    assertThat(rules.allows(status, TaskAction.SHIP, Facts.defaults())).isFalse();
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"NEW", "DONE"})
  void refusesShipForTaskWithNothingOnItsBranchYetOrNothingLeftToSay(TaskStatus status) {
    assertThat(
            rules.allows(
                status,
                TaskAction.SHIP,
                Facts.defaults()
                    .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true))))
        .isFalse();
  }

  @Test
  void deploysStalledDeployAgainWithNoRequestAtAll() {
    assertThat(rules.allows(TaskStatus.DEPLOY_CONFLICT, TaskAction.DEPLOY, Facts.defaults()))
        .isTrue();
  }

  @Test
  void refusesDeployWhileTheConflictIsRevertsAndStillOffersTheRevert() {
    Facts facts =
        Facts.defaults()
            .withDelivery(
                Facts.Delivery.defaults()
                    .withHasReviewRequest(true)
                    .withLiveDeploy(true)
                    .withRevertConflict(true));

    assertThat(rules.allows(TaskStatus.DEPLOY_CONFLICT, TaskAction.DEPLOY, facts)).isFalse();
    assertThat(rules.allows(TaskStatus.DEPLOY_CONFLICT, TaskAction.REVERT, facts)).isTrue();
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"REVIEW_PENDING", "CI_POLLING", "CI_FAILED", "REVIEWED", "APPROVED", "DEPLOYED"})
  void landsAnOpenRequestWhateverTheReviewerSaidAboutIt(TaskStatus status) {
    assertThat(
            rules.allows(
                status,
                TaskAction.DEPLOY,
                Facts.defaults()
                    .withDelivery(
                        Facts.Delivery.defaults()
                            .withHasReviewRequest(true)
                            .withChecksGreen(true))))
        .isTrue();
    assertThat(rules.allows(status, TaskAction.DEPLOY, Facts.defaults())).isFalse();
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"NEW", "IN_PROGRESS", "SHIPPING", "REVERTED", "DONE"})
  void refusesDeployWhereItCouldOnlyRaceTheAgentOrRefuse(TaskStatus status) {
    assertThat(
            rules.allows(
                status,
                TaskAction.DEPLOY,
                Facts.defaults()
                    .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true))))
        .isFalse();
  }

  @Test
  void revertsTaskWhoseDeployActuallyLandedWhateverBecameOfItsRequest() {
    assertThat(
            rules.allows(
                TaskStatus.DEPLOYED,
                TaskAction.REVERT,
                Facts.defaults()
                    .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true))))
        .isTrue();
    assertThat(rules.allows(TaskStatus.DEPLOYED, TaskAction.REVERT, Facts.defaults())).isTrue();
  }
}
