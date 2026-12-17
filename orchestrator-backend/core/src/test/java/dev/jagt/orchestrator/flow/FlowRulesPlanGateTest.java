package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.turn.AgentReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class FlowRulesPlanGateTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  private final ReportRules reportRules = new ReportRules(new TaskChart(Composition.builtIn()));

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"SHIPPING", "REVIEW_PENDING", "CI_POLLING"})
  void refusesHandBackAndShipReportWhileThePlanGateIsClosed(TaskStatus reported) {
    assertThat(
            reportRules.refusedReport(
                TaskStatus.IN_PROGRESS, reported, AgentReport.PLAIN, PlanGate.CLOSED))
        .get()
        .asString()
        .contains("plan is not approved");
  }

  @Test
  void acceptsHandBackOnceThePlanGateIsOpen() {
    assertThat(
            reportRules.refusedReport(
                TaskStatus.IN_PROGRESS,
                TaskStatus.REVIEW_PENDING,
                AgentReport.PLAIN,
                PlanGate.OPEN))
        .isEmpty();
  }

  @Test
  void acceptsThePlanReportWhileThePlanGateIsClosed() {
    assertThat(
            reportRules.refusedReport(
                TaskStatus.IN_PROGRESS,
                TaskStatus.PLAN_PENDING,
                AgentReport.PLAIN,
                PlanGate.CLOSED))
        .isEmpty();
  }

  @Test
  void declinesShipWhileThePlanGateIsClosed() {
    Facts closed = Facts.defaults().withHold(Facts.Hold.defaults().withPlanClosed(true));

    assertThat(rules.allows(TaskStatus.IN_PROGRESS, TaskAction.SHIP, closed)).isFalse();
  }

  @Test
  void refusesPlanReportedByTaskThatHasAlreadyWrittenCode() {
    assertThat(reportRules.refusedReport(TaskStatus.REVIEW_PENDING, TaskStatus.PLAN_PENDING))
        .get()
        .asString()
        .contains("comes before the code");
  }

  @Test
  void refusesPlanReportedFromVerifyingAndNamesTheWayBack() {
    assertThat(reportRules.refusedReport(TaskStatus.VERIFYING, TaskStatus.PLAN_PENDING))
        .get()
        .asString()
        .contains("report IN_PROGRESS first, then PLAN_PENDING with the new probes");
  }

  @Test
  void holdsHandBackAtVerifyingWhileTheProjectStillOwesVerificationRun() {
    assertThat(reportRules.reported(TaskStatus.IN_PROGRESS, TaskStatus.REVIEW_PENDING, true))
        .isEqualTo(TaskStatus.VERIFYING);
  }

  @Test
  void letsHandBackReachTheHumanWhereNothingIsLeftToVerify() {
    assertThat(reportRules.reported(TaskStatus.IN_PROGRESS, TaskStatus.REVIEW_PENDING, false))
        .isEqualTo(TaskStatus.REVIEW_PENDING);
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      mode = EnumSource.Mode.EXCLUDE,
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
  void acceptsTheStatusesTasksOwnAgentIsReportingAbout(TaskStatus status) {
    assertThat(ReportLandings.reportable(status)).isTrue();
  }
}
