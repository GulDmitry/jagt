package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.deploy.RedCause;
import dev.jagt.orchestrator.task.TaskStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FlowRulesHandBackAndWatchTest {

  private final ReportRules reportRules = new ReportRules(new TaskChart(Composition.builtIn()));

  @ParameterizedTest
  @CsvSource({"RUNNING", "UNKNOWN", "NONE"})
  void leavesCleanRoundWhoseChecksAreNotGreenWhereItIs(Pipeline checks) {
    assertThat(ReportLandings.readReview(false, false, checks, RedCause.CODE, false)).isEmpty();
  }

  @Test
  void handsVerifiedRoundToTheHumanAndFailedOneBackToItsSession() {
    assertThat(reportRules.verified(true)).isEqualTo(TaskStatus.REVIEW_PENDING);
    assertThat(reportRules.verified(false)).isEqualTo(TaskStatus.IN_PROGRESS);
  }

  @Test
  void putsSessionHandedWorkBackAtWorkAndResumedRequestOnItsChecks() {
    assertThat(ReportLandings.relayed()).isEqualTo(TaskStatus.IN_PROGRESS);
    assertThat(ReportLandings.resumedOnRequest()).isEqualTo(TaskStatus.CI_POLLING);
  }

  @ParameterizedTest
  @CsvSource({
    "NEW,true",
    "IN_PROGRESS,true",
    "SHIPPING,true",
    "REVIEW_PENDING,false",
    "CI_POLLING,false"
  })
  void watchesTheAgentOnlyWhereItIsExpectedToAct(TaskStatus status, boolean watched) {
    assertThat(StageStatuses.watched(status)).isEqualTo(watched);
  }

  @ParameterizedTest
  @CsvSource({"REVIEW_PENDING,true", "CI_FAILED,true", "IN_PROGRESS,false", "CI_POLLING,false"})
  void handsBackOnlyWithReviewPendingOrFailedChecks(TaskStatus status, boolean handsBack) {
    assertThat(HandOverStatuses.handsBack(status)).isEqualTo(handsBack);
  }

  @ParameterizedTest
  @CsvSource({
    "VERIFYING,true",
    "PLAN_PENDING,true",
    "REVIEW_PENDING,true",
    "IN_PROGRESS,false",
    "CI_FAILED,false"
  })
  void headsHandBackForTheMasterOnceItIsVerifyingOrWaitingToBeRead(
      TaskStatus status, boolean headed) {
    assertThat(StandInStatuses.headedForTheArbiter(status)).isEqualTo(headed);
  }

  @ParameterizedTest
  @CsvSource({"REVIEWED,true", "APPROVED,true", "CI_POLLING,false", "DEPLOYED,false"})
  void letsTheMasterDeployOnlyRequestWaitingForOne(TaskStatus status, boolean deployed) {
    assertThat(HandOverStatuses.awaitsApproval(status)).isEqualTo(deployed);
  }

  @ParameterizedTest
  @CsvSource({"DEPLOYED,true", "APPROVED,false"})
  void checksWhereItLandedOnlyOnceDeployed(TaskStatus status, boolean checked) {
    assertThat(StageStatuses.checkedWhereItLanded(status)).isEqualTo(checked);
  }
}
