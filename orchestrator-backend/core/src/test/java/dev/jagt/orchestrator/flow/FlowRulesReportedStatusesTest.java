package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class FlowRulesReportedStatusesTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  private final ReportRules reportRules = new ReportRules(new TaskChart(Composition.builtIn()));

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {
        "NEW",
        "VERIFYING",
        "REVIEWED",
        "APPROVED",
        "DEPLOYED",
        "DEPLOY_CONFLICT",
        "REVERTED",
        "DONE"
      })
  void refusesTheStatusesThatAreJagtsToSetRatherThanTasksToReport(TaskStatus status) {
    assertThat(ReportLandings.reportable(status)).isFalse();
  }

  @ParameterizedTest
  @EnumSource(value = TaskStatus.class, mode = EnumSource.Mode.EXCLUDE, names = "SHIPPING")
  void doesNotProbeTheAgentForStatusWhoseVerdictLivenessCannotChange(TaskStatus status) {
    AtomicBoolean probed = new AtomicBoolean();

    rules.allowed(
        status,
        Facts.defaults()
            .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true))
            .withHold(
                Facts.Hold.defaults()
                    .withAgentLive(() -> {
                      probed.set(true);
                      return true;
                    })));

    assertThat(probed).isFalse();
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"REVIEWED", "APPROVED", "DEPLOYED", "REVERTED"})
  void refusesToSayTaskIsWaitingOnChecksOnceTheReviewHasPassedIt(TaskStatus past) {
    assertThat(reportRules.reportable(past, TaskStatus.CI_POLLING)).isFalse();
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"NEW", "IN_PROGRESS", "SHIPPING", "REVIEW_PENDING", "CI_POLLING", "CI_FAILED"})
  void acceptsTheRequestLinkFromTaskThatCouldStillBeWaitingOnIt(TaskStatus waiting) {
    assertThat(reportRules.reportable(waiting, TaskStatus.CI_POLLING)).isTrue();
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"IN_PROGRESS", "SHIPPING", "REVIEW_PENDING", "CI_FAILED"})
  void letsTaskSayWhatItIsDoingWhereverItGotTo(TaskStatus said) {
    assertThat(reportRules.reportable(TaskStatus.DEPLOYED, said)).isTrue();
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"IN_PROGRESS", "SHIPPING", "REVIEW_PENDING", "CI_FAILED"})
  void keepsRevertedDeployOnTheRecordWhateverItsAgentReports(TaskStatus said) {
    assertThat(reportRules.reportable(TaskStatus.REVERTED, said)).isTrue();
    assertThat(reportRules.reported(TaskStatus.REVERTED, said)).isEqualTo(TaskStatus.REVERTED);
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"IN_PROGRESS", "REVIEW_PENDING", "CI_FAILED"})
  void keepsDeployConflictUntilTheDeployFinishesWhateverItsAgentReports(TaskStatus said) {
    assertThat(reportRules.reported(TaskStatus.DEPLOY_CONFLICT, said))
        .isEqualTo(TaskStatus.DEPLOY_CONFLICT);
  }

  @ParameterizedTest
  @CsvSource({
    "DEPLOYED, REVIEWED",
    "DEPLOYED, APPROVED",
    "DEPLOY_CONFLICT, REVIEWED",
    "DEPLOY_CONFLICT, APPROVED",
    "DONE, REVIEWED",
    "DONE, APPROVED"
  })
  void keepsTaskWhoseCodeWentOutWhereItIsWhateverItsFactsConclude(
      TaskStatus from, TaskStatus verdict) {
    assertThat(ReportLandings.ticks(from, verdict)).isFalse();
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {
        "NEW",
        "IN_PROGRESS",
        "SHIPPING",
        "REVIEW_PENDING",
        "CI_POLLING",
        "CI_FAILED",
        "REVIEWED",
        "APPROVED",
        "DEPLOYED"
      })
  void landsEveryOtherTasksReportOnTheStatusItReported(TaskStatus from) {
    assertThat(reportRules.reported(from, TaskStatus.REVIEW_PENDING))
        .isEqualTo(TaskStatus.REVIEW_PENDING);
  }
}
