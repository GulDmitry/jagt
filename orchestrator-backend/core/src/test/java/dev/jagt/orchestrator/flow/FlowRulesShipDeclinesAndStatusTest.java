package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FlowRulesShipDeclinesAndStatusTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @Test
  void awaitsTheApprovalNotWhileTheAgentStillWorks() {
    assertThat(HandOverStatuses.awaitsApproval(TaskStatus.IN_PROGRESS)).isFalse();
  }

  @Test
  void declinesShipNamingTheFindingsAwaitingAnAnswerWhileNoRequestExists() {
    Facts facts =
        Facts.defaults()
            .withWorkspace(
                Facts.Workspace.defaults()
                    .withFindingsOpen(() -> Optional.of("2 finding(s) await your block")));

    assertThat(
            rules.declined(TaskStatus.REVIEW_PENDING, TaskAction.SHIP, facts, ActionOrigin.BOARD))
        .hasValueSatisfying(
            decline -> assertThat(decline.why()).isEqualTo("2 finding(s) await your block"));
    assertThat(rules.allows(TaskStatus.REVIEW_PENDING, TaskAction.SHIP, facts)).isFalse();
  }

  @Test
  void declinesShipTheMasterPressesBeforeTheReviewReadTheChange() {
    Facts facts =
        Facts.defaults()
            .withWorkspace(
                Facts.Workspace.defaults()
                    .withFindingsOpen(() -> Optional.of("the review has not read this change")));

    assertThat(
            rules.declined(TaskStatus.REVIEW_PENDING, TaskAction.SHIP, facts, ActionOrigin.MASTER))
        .hasValueSatisfying(
            decline -> assertThat(decline.why()).isEqualTo("the review has not read this change"));
  }

  @Test
  void doesNotDeclineShipOnTaskHoldingRequestWhateverTheFindingsSay() {
    Facts facts =
        Facts.defaults()
            .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true))
            .withWorkspace(
                Facts.Workspace.defaults()
                    .withFindingsOpen(() -> Optional.of("2 finding(s) await your block")));

    assertThat(
            rules.declined(TaskStatus.REVIEW_PENDING, TaskAction.SHIP, facts, ActionOrigin.BOARD))
        .isEmpty();
  }

  @ParameterizedTest
  @CsvSource({"DONE,true", "REVIEWED,false", "NEW,false"})
  void finishesTaskOnlyAtDone(TaskStatus status, boolean finished) {
    assertThat(StageStatuses.finished(status)).isEqualTo(finished);
  }

  @ParameterizedTest
  @CsvSource({"REVIEW_PENDING,true", "CI_FAILED,false", "IN_PROGRESS,false"})
  void awaitsReviewOnlyAtReviewPending(TaskStatus status, boolean awaits) {
    assertThat(StageStatuses.awaitsReview(status)).isEqualTo(awaits);
  }

  @ParameterizedTest
  @CsvSource({"IN_PROGRESS,true", "NEW,false", "SHIPPING,false"})
  void isInProgressOnlyAtInProgress(TaskStatus status, boolean working) {
    assertThat(StageStatuses.inProgress(status)).isEqualTo(working);
  }

  @ParameterizedTest
  @CsvSource({"SHIPPING,true", "IN_PROGRESS,false", "REVIEW_PENDING,false"})
  void isShippingOnlyAtShipping(TaskStatus status, boolean shipping) {
    assertThat(StageStatuses.shipping(status)).isEqualTo(shipping);
  }
}
